@preconcurrency import FirebaseCore
@preconcurrency import FirebaseMessaging
import Observation
import SwiftUI
import UIKit
@preconcurrency import UserNotifications
@preconcurrency import VvnKit

@MainActor
@Observable
final class PushNotifications {
    static let shared = PushNotifications()

    private let defaults = UserDefaults.standard
    private let openStore = PushOpenStore()
    @ObservationIgnored private lazy var openBuffer = PushOpenBuffer(
        environment: Bundle.main.object(forInfoDictionaryKey: "VVNEnvironment") as? String ?? "",
        serialized: measurementEnabled ? openStore.read() : "[]", nowMillis: PushNotifications.nowMillis
    )
    @ObservationIgnored private var flushingOpens = false
    private(set) var measurementEnabled = UserDefaults.standard.bool(forKey: "push.measureOpens")
    private static var nowMillis: Int64 { Int64(Date().timeIntervalSince1970 * 1_000) }

    func setMeasurement(_ enabled: Bool) {
        let enabled = enabled && optedIn
        defaults.set(enabled, forKey: "push.measureOpens")
        measurementEnabled = enabled
        if !enabled { openBuffer.clear(); openStore.clear() }
    }

    func recordOpen(campaignId: String, receipt: String, payloadEnvironment: String) async {
        guard measurementEnabled, optedIn else { return }
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        guard settings.authorizationStatus == .authorized, measurementEnabled, optedIn else { return }
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "unknown"
        if openBuffer.recordTap(measurementEnabled: measurementEnabled, notificationsEnabled: optedIn,
                                payloadEnvironment: payloadEnvironment, campaignId: campaignId,
                                receipt: receipt, appVersion: version, nowMillis: Self.nowMillis) {
            openStore.save(openBuffer.snapshot())
            flushOpens()
        }
    }

    private func flushOpens() {
        guard measurementEnabled, optedIn, !flushingOpens, let api = AppContainer.shared.api else { return }
        flushingOpens = true
        Task {
            defer { flushingOpens = false }
            while measurementEnabled && optedIn, let event = openBuffer.next(nowMillis: Self.nowMillis) {
                guard (try? await api.submitPushOpen(event: event)) == true else { break }
                openBuffer.remove(receipt: event.receipt)
                if measurementEnabled && optedIn { openStore.save(openBuffer.snapshot()) }
            }
            if measurementEnabled && optedIn { openStore.save(openBuffer.snapshot()) }
        }
    }

    private var apnsReady = false
    private var firebaseInstallationID: String?
    private var lastSyncedInstallationID: String?
    private var lastSyncedPassport: String?
    private var lastSync: ContinuousClock.Instant?
    private var needsSync = false
    private var activationRequestedInSettings = false
    private var measurementRequestedInSettings = false
    private(set) var available = false
    private(set) var busy = false
    private(set) var permissionDenied = false
    private(set) var message: String?
    private(set) var optedIn = UserDefaults.standard.bool(forKey: "push.optedIn")

    private init() {}

    func configure() {
        guard AppContainer.shared.api != nil,
              let path = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
              let options = FirebaseOptions(contentsOfFile: path),
              options.bundleID == Bundle.main.bundleIdentifier else { return }
        if !measurementEnabled { openStore.clear() }
        FirebaseApp.configure(options: options)
        available = true
    }

    func setPreference(_ enabled: Bool, measureOpens: Bool = false) async {
        guard available, !busy, optedIn != enabled else { return }
        message = nil
        if !enabled {
            activationRequestedInSettings = false
            measurementRequestedInSettings = false
            setConsent(false)
            UNUserNotificationCenter.current().removeAllDeliveredNotifications()
            sync()
            return
        }

        busy = true
        do {
            let allowed = try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
            setConsent(allowed)
            setMeasurement(allowed && measureOpens)
        } catch {
            busy = false
            message = "No pudimos solicitar el permiso de notificaciones."
            return
        }
        busy = false
        sync()
    }

    // Shared by step three and the home fallback (after "Omitir"). Never re-prompt a
    // refusal. Accepting in either place also turns on open measurement (decision of
    // 8 Dec 2026); the user can turn it off in Más → Privacidad y datos.
    private var onboardingRequestInFlight = false
    func requestOnboardingPermission() async {
        guard available, !onboardingRequestInFlight,
              !defaults.bool(forKey: "onboarding.notificationsAsked.v1") else { return }
        onboardingRequestInFlight = true
        defer { onboardingRequestInFlight = false }
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        guard settings.authorizationStatus == .notDetermined else { return }
        defaults.set(true, forKey: "onboarding.notificationsAsked.v1")
        do {
            // Foreground sync may already be busy; permission must not be dropped.
            let allowed = try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
            setConsent(allowed)
            setMeasurement(allowed)
            sync()
        } catch {
            defaults.removeObject(forKey: "onboarding.notificationsAsked.v1")
            message = "No pudimos solicitar el permiso de notificaciones."
        }
    }

    func activate(measureOpens: Bool) async {
        guard available, !busy, !optedIn else { return }
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        if settings.authorizationStatus == .denied {
            await openNotificationSettings(measureOpens: measureOpens)
        } else {
            await setPreference(true, measureOpens: measureOpens)
        }
    }

    func openNotificationSettings(measureOpens: Bool = false) async {
        guard let url = URL(string: UIApplication.openNotificationSettingsURLString) else { return }
        activationRequestedInSettings = !optedIn
        measurementRequestedInSettings = activationRequestedInSettings && measureOpens
        if !(await UIApplication.shared.open(url)) {
            activationRequestedInSettings = false
            measurementRequestedInSettings = false
        }
    }

    private func setConsent(_ value: Bool) {
        defaults.set(value, forKey: "push.optedIn")
        optedIn = value
        if !value { setMeasurement(false) }
    }

    func receiveAPNsToken(_ token: Data) {
        guard available else { return }
        Messaging.messaging().apnsToken = token
        apnsReady = true
        firebaseInstallationID = nil
        sync()
    }

    func receiveFirebaseRegistration(_ installationID: String) {
        guard optedIn, firebaseInstallationID != installationID else { return }
        firebaseInstallationID = installationID
        sync()
    }

    func apnsRegistrationFailed() {
        if optedIn { message = "No pudimos registrar este iPhone para notificaciones." }
    }

    func sync() {
        guard available else { return }
        needsSync = true
        guard !busy else { return }
        busy = true
        Task {
            while needsSync {
                needsSync = false
                await syncPreference()
            }
            busy = false
        }
    }

    private func syncPreference() async {
        guard let api = AppContainer.shared.api else { return }
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        let allowed = settings.authorizationStatus == .authorized
        if !allowed { setMeasurement(false) }
        else { flushOpens() }
        permissionDenied = settings.authorizationStatus == .denied
        if activationRequestedInSettings {
            activationRequestedInSettings = false
            if allowed {
                setConsent(true)
                setMeasurement(measurementRequestedInSettings)
            }
            measurementRequestedInSettings = false
        }
        let existingKey = defaults.string(forKey: "push.installationKey")
        do {
            if optedIn && allowed {
                if !apnsReady {
                    UIApplication.shared.registerForRemoteNotifications()
                    return
                }
                guard let firebaseInstallationID else {
                    try await Messaging.messaging().register()
                    return
                }
                let key = existingKey ?? UUID().uuidString.lowercased()
                defaults.set(key, forKey: "push.installationKey")
                let passport = PassportMemberAccess.existingCredential()
                let now = ContinuousClock.now
                if lastSyncedInstallationID != firebaseInstallationID || lastSyncedPassport != passport ||
                    lastSync.map({ $0.duration(to: now) >= .seconds(900) }) != false {
                    // The API's existing token field accepts a Firebase installation ID.
                    try await api.setPushSubscription(installationKey: key, token: firebaseInstallationID, passportCredential: passport)
                    lastSyncedInstallationID = firebaseInstallationID
                    lastSyncedPassport = passport
                    lastSync = now
                }
                message = nil
            } else {
                firebaseInstallationID = nil
                lastSyncedInstallationID = nil
                if let existingKey {
                    try await api.setPushSubscription(installationKey: existingKey, token: nil, passportCredential: nil)
                    defaults.removeObject(forKey: "push.installationKey")
                    try? await Messaging.messaging().unregister()
                }
                message = nil
            }
        } catch {
            if !optedIn && existingKey != nil {
                try? await Messaging.messaging().unregister()
            }
            message = "No pudimos sincronizar tu preferencia."
        }
    }
}

final class PushAppDelegate: NSObject, UIApplicationDelegate, MessagingDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        let push = PushNotifications.shared
        push.configure()
        if push.available {
            UNUserNotificationCenter.current().delegate = self
            Messaging.messaging().delegate = self
        }
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        PushNotifications.shared.receiveAPNsToken(deviceToken)
    }

    func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: any Error) {
        PushNotifications.shared.apnsRegistrationFailed()
    }

    nonisolated func messaging(_ messaging: Messaging, didReceiveRegistration installationID: String?) {
        guard let installationID else { return }
        Task { @MainActor in
            PushNotifications.shared.receiveFirebaseRegistration(installationID)
        }
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        guard response.actionIdentifier == UNNotificationDefaultActionIdentifier else { return }
        let info = response.notification.request.content.userInfo
        guard let campaign = info["vvn_campaign_id"] as? String,
              let receipt = info["vvn_open_receipt"] as? String,
              let environment = info["vvn_environment"] as? String else { return }
        await PushNotifications.shared.recordOpen(campaignId: campaign, receipt: receipt, payloadEnvironment: environment)
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        await MainActor.run { PushNotifications.shared.optedIn ? [.banner, .list, .sound] : [] }
    }
}

struct NotificationPreference: View {
    @State private var push = PushNotifications.shared
    @State private var activationPresented = false

    var body: some View {
        if push.available {
            Section {
                Toggle("Novedades de la zona", isOn: Binding(
                    get: { push.optedIn },
                    set: { enabled in
                        if enabled { activationPresented = true }
                        else { Task { await push.setPreference(false) } }
                    }
                ))
                .toggleStyle(.switch)
                .disabled(push.busy || (push.permissionDenied && !push.optedIn))

                if push.permissionDenied {
                    Button("Permitir en Ajustes") {
                        if push.optedIn { Task { await push.openNotificationSettings() } }
                        else { activationPresented = true }
                    }
                }
            } header: {
                Text("Notificaciones")
            } footer: {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Recibe notificaciones y ofertas de los negocios de Vive Valle Norte.")
                    if push.permissionDenied {
                        Text("Las notificaciones de VVN están bloqueadas en iOS.")
                    } else if let message = push.message {
                        Text(message)
                    }
                }
            }
            .confirmationDialog("Activar notificaciones", isPresented: $activationPresented, titleVisibility: .visible) {
                Button("Activar notificaciones y medir aperturas") {
                    Task { await push.activate(measureOpens: true) }
                }
                Button("Solo recibir notificaciones") {
                    Task { await push.activate(measureOpens: false) }
                }
                Button("Cancelar", role: .cancel) { }
            } message: {
                Text("Puedes compartir qué notificaciones abres, una referencia de instalación, iOS y la versión de VVN, sin tu nombre ni ubicación. Es opcional y puedes cambiarlo en Privacidad y datos.")
            }
        }
    }
}
