import SwiftUI
@preconcurrency import VvnKit

@main
struct VVNApp: App {
    @UIApplicationDelegateAdaptor(PushAppDelegate.self) private var pushDelegate
    @Environment(\.scenePhase) private var scenePhase
    var body: some Scene {
        WindowGroup {
            RootTabView()
                .onChange(of: scenePhase, initial: true) { _, phase in
                    if phase == .active { PushNotifications.shared.sync() }
                }
        }
    }
}

struct RootTabView: View {
    private enum Tab: String {
        case explorar, hoy, mas
    }

    @State private var selection: Tab = .hoy
    @State private var incomingURL: URL?
    @State private var linkedVenue: VenueRoute?
    @State private var linkError: String?

    var body: some View {
        // Use `tabItem` for iOS 17 compatibility. The `Tab { }` API starts at iOS 18.
        TabView(selection: $selection) {
            TodayView()
                .tabItem { Label("Descubre", systemImage: "house") }
                .tag(Tab.hoy)

            ExploreView()
                .tabItem { Label("Explorar", systemImage: "magnifyingglass") }
                .tag(Tab.explorar)

            MoreView()
                .tabItem { Label("Más", systemImage: "ellipsis") }
                .tag(Tab.mas)
        }
        .tint(Brand.green)
        .onOpenURL { incomingURL = $0 }
        .task(id: incomingURL) {
            guard let url = incomingURL else { return }
            let container = AppContainer.shared
            do {
                let result = try await container.repository.resolveVenueLink(url: url.absoluteString, preferences: container.preferences)
                guard !Task.isCancelled else { return }
                if let id = result.valueOrNull() as? String {
                    linkedVenue = VenueRoute(id: id)
                } else {
                    linkError = "El negocio ya no está disponible o no pudimos conectarnos. Vuelve a abrir el enlace para intentarlo otra vez."
                }
            } catch {
                guard !Task.isCancelled else { return }
                linkError = "No pudimos conectarnos. Vuelve a abrir el enlace para intentarlo otra vez."
            }
            incomingURL = nil
        }
        .sheet(item: $linkedVenue) { route in
            NavigationStack {
                VenueDetailView(venueId: route.id)
                    .id(route.id)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Cerrar") { linkedVenue = nil }
                        }
                    }
            }
        }
        .alert("No pudimos abrir el enlace", isPresented: Binding(
            get: { linkError != nil }, set: { if !$0 { linkError = nil } }
        )) {
            Button("Aceptar", role: .cancel) { linkError = nil }
        } message: { Text(linkError ?? "") }
        .onAppear { AppContainer.shared.repository.analytics.appOpened() }
        .onChange(of: selection) { _, tab in
            AppContainer.shared.repository.analytics.tabSelected(tab: tab.rawValue)
        }
    }
}
