import SwiftUI
@preconcurrency import VvnKit

@main
struct VVNApp: App {
    @UIApplicationDelegateAdaptor(PushAppDelegate.self) private var pushDelegate
    @Environment(\.scenePhase) private var scenePhase

    init() {
        // ImageStore and AsyncImage load through URLSession.shared, which uses URLCache.shared.
        // The default capacity is small, so remote photos (offers, stories, venues) would
        // download again after each launch. Set it once at launch, before any request.
        URLCache.shared = URLCache(memoryCapacity: 32 * 1024 * 1024, diskCapacity: 200 * 1024 * 1024, directory: nil)
    }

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

    @AppStorage("onboarding.completed.v1") private var onboardingCompleted = false
    @State private var selection: Tab = .hoy
    @State private var incomingURL: URL?
    @State private var linkedVenue: VenueRoute?
    @State private var linkError: String?

    var body: some View {
        // Use `tabItem` for iOS 17 compatibility. The `Tab { }` API starts at iOS 18.
        Group {
            if onboardingCompleted { mainTabs }
            else { OnboardingView { onboardingCompleted = true } }
        }
        .task(id: onboardingCompleted) {
            if onboardingCompleted { await PushNotifications.shared.requestOnboardingPermission() }
        }
        .onOpenURL { url in
            // app.vivevallenorte.com/app solo abre la app desde la hoja «Descarga la app»
            // de la web; no es una ficha, así que no se resuelve ni muestra error.
            guard url.host?.lowercased() != "app.vivevallenorte.com" else { return }
            incomingURL = url
        }
        .task(id: onboardingCompleted ? incomingURL : nil) {
            guard onboardingCompleted, let url = incomingURL else { return }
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
                    .venueDestinations()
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

    private var mainTabs: some View {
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
    }

}


/// Local content keeps the introduction available before the first API response.
struct OnboardingView: View {
    let onFinish: () -> Void
    @State private var page = 0
    @State private var push = PushNotifications.shared
    private let titles = ["Encuentra lo que necesitas", "Descubre algo nuevo", "Entérate a tiempo", "Tus compras suman"]
    private let descriptions = [
        "Explora negocios de tu zona, consulta horarios y contáctalos fácilmente.",
        "Mira historias, encuentra promociones y conoce a los emprendedores de tu zona.",
        "Recibe avisos sobre novedades y promociones de tu zona. Si los activas, también contaremos qué avisos abres, sin tu nombre ni ubicación. Puedes cambiarlo en Más.",
        "Conoce los retos de Pasaporte VVN y reúne sellos con tus compras en negocios participantes."
    ]

    var body: some View {
        VStack(spacing: 12) {
            HStack {
                VvnLogo(size: 21)
                Spacer()
                Button("Omitir", action: onFinish)
                    .frame(minWidth: 44, minHeight: 44)
                    .accessibilityIdentifier("onboarding-skip")
            }.padding(.horizontal, 24)
            TabView(selection: $page) {
                ForEach(0..<4) { index in
                    ScrollView {
                        VStack(spacing: 24) {
                            illustration(index).padding(.top, 16)
                            Text(titles[index]).font(.largeTitle.bold()).multilineTextAlignment(.center)
                                .accessibilityAddTraits(.isHeader)
                            Text(descriptions[index]).font(.body).multilineTextAlignment(.center)
                                .foregroundStyle(Brand.secondaryText)
                            if index == 2, let message = push.message {
                                Text(message).font(.footnote).foregroundStyle(Brand.secondaryText)
                            }
                        }.padding(.horizontal, 24).padding(.bottom, 16)
                    }.tag(index)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            .onChange(of: page, initial: true) { _, index in
                if index == 2 { Task { await push.requestOnboardingPermission() } }
            }
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 12) {
                HStack(spacing: 8) {
                    ForEach(0..<4) { index in
                        Circle().fill(index == page ? Brand.green : Brand.hairlineStrong).frame(width: 8, height: 8)
                    }
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Paso \(page + 1) de 4")
                Button {
                    if page == 3 { onFinish() } else { page += 1 }
                } label: {
                    Text(page == 3 ? "Empezar" : "Siguiente").foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 24)
                }
                .buttonStyle(.borderedProminent).tint(Brand.greenLight)
                .controlSize(.large).frame(maxWidth: .infinity)
                .accessibilityIdentifier("onboarding-next")
                if page == 2 {
                    Button("Ahora no") { page = 3 }.frame(minHeight: 44)
                }
            }.padding(.horizontal, 24).padding(.vertical, 12).background(Brand.background)
        }
        .background(Brand.background).foregroundStyle(Brand.charcoal).tint(Brand.green)
    }

    @ViewBuilder private func illustration(_ index: Int) -> some View {
        switch index {
        case 0:
            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                venue("OnboardingImperial", plaza: "Plaza Altures", name: "Imperial Fitness")
                venue("OnboardingDany", plaza: "Plaza Punto Capital Norte", name: "Dany Pizza")
                venue("OnboardingBubbles", plaza: "Carrara Living", name: "Bubbles Pets")
                venue("OnboardingSeven", plaza: nil, name: "7-Eleven")
            }
        case 1:
            VStack(spacing: 18) {
                HStack(spacing: 12) {
                    ForEach(["OnboardingDany", "OnboardingBubbles", "OnboardingImperial"], id: \.self) { asset in
                        Image(asset).resizable().scaledToFill().frame(width: 68, height: 68).clipShape(Circle())
                            .padding(4).overlay(Circle().strokeBorder(Brand.green, lineWidth: 2))
                    }
                }
                previewCard("Promociones", detail: "Consulta las ofertas vigentes")
                previewCard("Zona emprendedores", detail: "Conoce lo que se hace cerca de ti")
            }.accessibilityElement(children: .ignore).accessibilityLabel("Historias, promociones y zona emprendedores")
        case 2:
            VStack(spacing: 16) {
                previewCard("Vive Valle Norte", detail: "Novedades cerca de ti")
                previewCard("Vive Valle Norte", detail: "Promociones de tu zona")
            }.padding(.vertical, 36).accessibilityElement(children: .ignore)
                .accessibilityLabel("Ejemplos de notificaciones de Vive Valle Norte")
        default: PassportOnboardingIllustration().padding(.vertical, 32)
        }
    }

    private func venue(_ asset: String, plaza: String?, name: String) -> some View {
        Image(asset).resizable().scaledToFill()
            .frame(height: 136).frame(maxWidth: .infinity).clipped()
            .overlay(alignment: .bottomLeading) {
                if let plaza, asset == "OnboardingDany" || asset == "OnboardingBubbles" {
                    Text(plaza).font(.caption2.bold()).foregroundStyle(Brand.green)
                        .padding(6).background(Brand.surface, in: Capsule()).padding(6)
                }
            }.clipShape(RoundedRectangle(cornerRadius: 18))
            .accessibilityLabel(name)
    }

    private func previewCard(_ title: String, detail: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(.headline)
            Text(detail).font(.subheadline).foregroundStyle(Brand.secondaryText)
        }.frame(maxWidth: .infinity, alignment: .leading).padding(20)
            .background(Brand.surface, in: RoundedRectangle(cornerRadius: 18))
    }
}
