import SwiftUI
@preconcurrency import VvnKit

@main
struct VVNApp: App {
    var body: some Scene {
        WindowGroup {
            RootTabView()
        }
    }
}

/// Las tres pestañas: Descubre · Explorar · Más.
///
/// `TabView` nativo con SF Symbols. El menú lateral de la web (`VvnMenu`) no se
/// porta: es una convención web, y en iOS la navegación de primer nivel son
/// pestañas. Se adopta el lenguaje visual vigente del sistema — barras
/// translúcidas — en vez de pintar encima los hairlines beige de la web.
struct RootTabView: View {
    private enum Tab: String {
        case explorar, hoy, mas
    }

    @State private var selection: Tab = .hoy
    @State private var incomingURL: URL?
    @State private var linkedVenue: VenueRoute?
    @State private var linkError: String?

    var body: some View {
        // `Tab { }` es API de iOS 18 y el objetivo es iOS 17, así que se usa
        // `tabItem`, que es el equivalente soportado desde iOS 13.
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
