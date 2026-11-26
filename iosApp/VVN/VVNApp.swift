import SwiftUI

@main
struct VVNApp: App {
    var body: some Scene {
        WindowGroup {
            RootTabView()
        }
    }
}

/// Las cuatro pestañas: Explorar · Cupones · Hoy · Más.
///
/// `TabView` nativo con SF Symbols. El menú lateral de la web (`VvnMenu`) no se
/// porta: es una convención web, y en iOS la navegación de primer nivel son
/// pestañas. Se adopta el lenguaje visual vigente del sistema — barras
/// translúcidas — en vez de pintar encima los hairlines beige de la web.
struct RootTabView: View {
    private enum Tab: String {
        case explorar, cupones, hoy, mas
    }

    @State private var selection: Tab = .explorar

    var body: some View {
        // `Tab { }` es API de iOS 18 y el objetivo es iOS 17, así que se usa
        // `tabItem`, que es el equivalente soportado desde iOS 13.
        TabView(selection: $selection) {
            ExploreView()
                .tabItem { Label("Explorar", systemImage: "magnifyingglass") }
                .tag(Tab.explorar)

            CouponsView()
                .tabItem { Label("Cupones", systemImage: "ticket") }
                .tag(Tab.cupones)

            TodayView()
                .tabItem { Label("Hoy", systemImage: "calendar") }
                .tag(Tab.hoy)

            MoreView()
                .tabItem { Label("Más", systemImage: "ellipsis") }
                .tag(Tab.mas)
        }
        .tint(Brand.green)
        .onAppear { AppContainer.shared.repository.analytics.appOpened() }
        .onChange(of: selection) { _, tab in
            AppContainer.shared.repository.analytics.tabSelected(tab: tab.rawValue)
        }
    }
}
