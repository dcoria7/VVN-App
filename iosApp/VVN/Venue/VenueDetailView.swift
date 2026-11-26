import SwiftUI
import VvnKit

/// Ficha de negocio.
///
/// El orden y la visibilidad de cada sección los decidió el núcleo
/// (`VenueDetailState`): aquí no se evalúa el gate Pro ni se recalcula el
/// estado. Esa separación es la que evita que iOS y Android terminen capando
/// cosas distintas, que es justo lo que pasó en la web entre `VenueDetail.tsx`
/// y `isFichaLocked`.
///
/// Patrones nativos de iOS:
///  - **Sin botón "atrás" propio** sobre la portada: rompería el edge-swipe del
///    sistema. La barra de navegación se oculta sobre la foto y reaparece al
///    bajar, pero el gesto sigue vivo.
///  - `ShareLink` para compartir, no un `UIActivityViewController` a mano.
///  - `.sheet` + `.presentationDetents` para el mapa grande.
///  - `SFSafariViewController` para enlaces y PDF.
struct VenueDetailView: View {
    let venueId: String

    @State private var model: VenueDetailModel
    @State private var showMapSheet = false
    @State private var safariLink: SafariLink?

    init(venueId: String) {
        self.venueId = venueId
        _model = State(initialValue: VenueDetailModel(venueId: venueId))
    }

    private var state: VenueDetailState { model.state }

    var body: some View {
        Group {
            if let error = state.error {
                ErrorStateView(error: error) { model.retry() }
            } else if state.isLoading {
                ScrollView { DetailSkeleton() }
            } else {
                content
            }
        }
        .background(Brand.background)
        .navigationTitle(state.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if !state.shareUrl.isEmpty, let url = URL(string: AppContainer.shared.shareUrl(state.shareUrl)) {
                ToolbarItem(placement: .topBarTrailing) {
                    ShareLink(item: url) {
                        Image(systemName: "square.and.arrow.up")
                    }
                    .accessibilityLabel("Compartir negocio")
                }
            }
        }
        .sheet(item: $safariLink) { link in
            SafariView(url: link.url).ignoresSafeArea()
        }
        .sheet(isPresented: $showMapSheet) { mapSheet }
        .task { await model.observe() }
    }

    // ── Contenido ────────────────────────────────────────────────────────────

    private var content: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                cover
                identity

                if state.description_ != nil || !state.tags.isEmpty || state.instagramUrl != nil {
                    about
                }

                if let plaza = state.plaza {
                    PlazaBanner(name: plaza.name, coverUrl: plaza.coverUrl)
                }

                if state.showHours {
                    HoursTable(rows: state.hours, todayLabel: state.todayHoursLabel)
                }

                location

                if state.showLockedBlock {
                    LockedFeaturesBlock(features: state.lockedFeatures)
                }

                if !state.photos.isEmpty { photos }
                if !state.promotions.isEmpty { promotions }
                if let update = state.dailyUpdate { dailyUpdate(update) }
                if let catalog = state.catalogUrl { catalogSection(catalog) }
                if !state.menuItems.isEmpty { menuSection }
                if !state.services.isEmpty { servicesSection }
                if state.showClaimBanner { claimBanner }
                if let report = state.reportWhatsAppUrl { reportLink(report) }
            }
            .padding(.bottom, 24)
        }
        .safeAreaInset(edge: .bottom) { primaryActionBar }
    }

    private var cover: some View {
        ZStack {
            RemoteImage(url: state.coverUrl) {
                LinearGradient(
                    colors: [Brand.greenLight, Color(hex: 0x145C14)],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing,
                )
                .overlay(
                    Text(state.name.prefix(1))
                        .font(.system(size: 56, weight: .bold))
                        .foregroundStyle(.white.opacity(0.8)),
                )
            }
            .frame(height: 260)
            .clipped()

            VStack {
                Spacer()
                HStack {
                    Spacer()
                    VvnLogo(size: 13)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(Brand.surface, in: .rect(cornerRadius: 14))
                }
                .padding(12)
            }
        }
        .frame(height: 260)
    }

    private var identity: some View {
        SectionCard {
            if let category = state.categoryLabel {
                CategoryPill(label: category)
            }
            Text(state.name).font(.title2).fontWeight(.bold)
            HStack(spacing: 8) {
                StatusPill(status: state.status)
                if state.showRating {
                    RatingBadge(
                        avgLabel: state.ratingAvgLabel,
                        count: Int(state.ratingCount),
                        onSurface: true,
                    )
                    if state.ratingAvgLabel == nil {
                        Text(
                            state.ratingCount == 0
                                ? "Sin calificaciones"
                                : "\(state.ratingCount) de 3 votos para mostrar promedio",
                        )
                        .font(.caption)
                        .foregroundStyle(Brand.secondaryText)
                    }
                }
            }
            VenueRatingControls(
                state: state.voting,
                onOpen: model.openRating,
                onSubmit: model.submitRating
            )
        }
    }

    private var about: some View {
        SectionCard {
            if let text = state.description_ {
                Text(text).font(.callout).foregroundStyle(Brand.secondaryText)
            }
            if !state.tags.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(state.tags, id: \.self) { tag in
                            Text(tag)
                                .font(.caption)
                                .foregroundStyle(Brand.secondaryText)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(Brand.surfaceMuted, in: .capsule)
                        }
                    }
                }
            }
            if let instagram = state.instagramUrl {
                Button("Ver Instagram") { safariLink = SafariLink(instagram) }
                    .buttonStyle(.bordered)
                    .tint(Brand.green)
                    .frame(minHeight: minTouchTarget)
            }
        }
    }

    private var location: some View {
        SectionCard {
            Text("Ubicación").font(.headline)
            HStack(alignment: .top, spacing: 8) {
                Image(systemName: "mappin.circle")
                    .foregroundStyle(Brand.secondaryText)
                VStack(alignment: .leading, spacing: 2) {
                    Text(state.locationLine ?? "Ubicación no publicada")
                        .font(.callout)
                        .foregroundStyle(Brand.secondaryText)
                    if state.isAmbulatory {
                        Text("· Ambulante")
                            .font(.caption)
                            .fontWeight(.medium)
                            .foregroundStyle(Brand.amberText)
                    }
                }
            }

            if let pin = state.mapPin {
                Button { showMapSheet = true } label: {
                    VenueMapView(pin: pin)
                        .frame(height: 140)
                        .clipShape(.rect(cornerRadius: 14))
                        .overlay(alignment: .bottom) {
                            Text("Toca para ampliar")
                                .font(.caption)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 4)
                                .background(Brand.surface.opacity(0.92), in: .capsule)
                                .padding(8)
                        }
                }
                .buttonStyle(.plain)
            }

            if let directions = state.directions, let pin = state.mapPin {
                HStack(spacing: 8) {
                    Button {
                        DirectionsLauncher.openAppleMaps(pin: pin)
                    } label: {
                        Label("Cómo llegar", systemImage: "arrow.triangle.turn.up.right.diamond")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(Brand.green)
                    .frame(minHeight: minTouchTarget)

                    // Google Maps en secundario: en iOS lo esperado es que el
                    // botón principal abra Apple Maps sin preguntar.
                    Menu {
                        Button("Abrir en Google Maps") {
                            DirectionsLauncher.openGoogleMaps(url: directions.googleMaps)
                        }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                            .frame(width: minTouchTarget, height: minTouchTarget)
                    }
                    .accessibilityLabel("Más opciones de navegación")
                }
            }
        }
    }

    private var photos: some View {
        SectionCard {
            Text("Fotos").font(.headline)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(state.photos, id: \.id) { photo in
                        RemoteImage(url: photo.url) { Brand.surfaceMuted }
                            .frame(width: 110, height: 110)
                            .clipShape(.rect(cornerRadius: 12))
                    }
                }
            }
            .accessibilityLabel("Galería de fotos de \(state.name)")
        }
    }

    @ViewBuilder
    private var promotions: some View {
        Text("Ofertas del negocio")
            .font(.title3)
            .fontWeight(.bold)
            .padding(.horizontal, 16)
            .padding(.top, 4)
        ForEach(state.promotions, id: \.id) { promo in
            PromotionTicket(promo: promo, venueName: state.name, shareUrl: state.shareUrl) {
                AppContainer.shared.repository.analytics.promotionCopied(id: promo.id)
            }
        }
    }

    private func dailyUpdate(_ update: DailyUpdate) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Label("Actualización del día", systemImage: "megaphone")
                .font(.caption)
                .fontWeight(.semibold)
                .foregroundStyle(Brand.green)
            if let text = update.text {
                Text(text).font(.callout)
            }
            if let image = update.imageUrl {
                RemoteImage(url: image) { Brand.surfaceMuted }
                    .frame(height: 180)
                    .frame(maxWidth: .infinity)
                    .clipShape(.rect(cornerRadius: 12))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(Brand.greenWash, in: .rect(cornerRadius: 20))
        .padding(.horizontal, 12)
    }

    private func catalogSection(_ url: String) -> some View {
        SectionCard {
            Text("Catálogo").font(.headline)
            if let updated = state.catalogUpdatedLabel {
                Text("Actualizado: \(updated)")
                    .font(.caption)
                    .foregroundStyle(Brand.secondaryText)
            }
            Button { safariLink = SafariLink(url) } label: {
                Label("Abrir catálogo completo", systemImage: "doc.text")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .tint(Brand.green)
            .frame(minHeight: minTouchTarget)
        }
    }

    private var menuSection: some View {
        SectionCard {
            Text(state.menuTitle).font(.headline)
            ForEach(groupedMenu, id: \.0) { category, items in
                if !category.isEmpty {
                    Text(category.uppercased())
                        .font(.caption2)
                        .kerning(1.2)
                        .foregroundStyle(Brand.secondaryText)
                        .padding(.top, 8)
                    Divider().overlay(Brand.hairline)
                }
                ForEach(items, id: \.id) { item in
                    PriceRow(
                        name: item.name,
                        itemDescription: item.description_,
                        price: item.price?.doubleValue,
                        meta: nil,
                    )
                }
            }
        }
    }

    /// Agrupa por categoría **conservando el orden** en que vienen del núcleo.
    private var groupedMenu: [(String, [MenuItem])] {
        var order: [String] = []
        var buckets: [String: [MenuItem]] = [:]
        for item in state.menuItems {
            if buckets[item.category] == nil { order.append(item.category) }
            buckets[item.category, default: []].append(item)
        }
        return order.map { ($0, buckets[$0] ?? []) }
    }

    private var servicesSection: some View {
        SectionCard {
            Text("Servicios").font(.headline)
            ForEach(state.services, id: \.id) { service in
                PriceRow(
                    name: service.name,
                    itemDescription: service.description_,
                    price: service.price?.doubleValue,
                    meta: service.duration.map { "\($0) min" },
                )
            }
        }
    }

    private var claimBanner: some View {
        SectionCard {
            Text("¿Eres el dueño de este negocio? Reclámalo para gestionar tu ficha, horarios y ofertas.")
                .font(.callout)
                .foregroundStyle(Brand.secondaryText)
            Button("Reclamar este negocio") {
                safariLink = SafariLink("https://vivevallenorte.com/planes?marca=vvn")
            }
            .buttonStyle(.bordered)
            .tint(Brand.green)
            .frame(maxWidth: .infinity)
            .frame(minHeight: minTouchTarget)
        }
    }

    private func reportLink(_ url: String) -> some View {
        Button("¿Información incorrecta? Repórtala") {
            safariLink = SafariLink(url)
        }
        .font(.caption)
        .foregroundStyle(Brand.secondaryText)
        .frame(maxWidth: .infinity)
        .frame(minHeight: minTouchTarget)
        .padding(.top, 8)
    }

    // ── Acción principal, en la zona del pulgar ──────────────────────────────

    /// La acción principal, ya resuelta a un tipo de Swift.
    ///
    /// El `switch` sobre la sealed class vive aquí y **no** dentro de un
    /// `@ViewBuilder`: mezclarlos hacía que `safeAreaInset` recibiera un
    /// `EmptyView` y no volviera a evaluarse cuando el estado cambiaba de
    /// `None` a `WhatsApp`, así que el botón no aparecía nunca.
    private enum PrimaryActionUI {
        case whatsApp(chat: String, deep: String)
        case website(url: String)
    }

    private var primaryActionUI: PrimaryActionUI? {
        switch onEnum(of: state.primaryAction) {
        case .whatsApp(let action):
            return .whatsApp(chat: action.chatUrl, deep: action.deepLink)
        case .website(let action):
            return .website(url: action.url)
        case .none:
            return nil
        }
    }

    @ViewBuilder
    private var primaryActionBar: some View {
        if let action = primaryActionUI {
            VStack(spacing: 0) {
                switch action {
                case .whatsApp(let chat, let deep):
                    Button {
                        model.recordPrimaryAction()
                        DirectionsLauncher.openWhatsApp(deepLink: deep, chatUrl: chat)
                    } label: {
                        Label("Contactar por WhatsApp", systemImage: "message.fill")
                            .frame(maxWidth: .infinity)
                            .frame(minHeight: 50)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(Brand.whatsApp)

                case .website(let url):
                    Button {
                        model.recordPrimaryAction()
                        safariLink = SafariLink(url)
                    } label: {
                        Label("Visitar página web", systemImage: "globe")
                            .frame(maxWidth: .infinity)
                            .frame(minHeight: 50)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(Brand.green)
                }
            }
            .accessibilityIdentifier("accion-principal")
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(.bar)
        }
    }

    private var mapSheet: some View {
        NavigationStack {
            Group {
                if let pin = state.mapPin {
                    VenueMapView(pin: pin, interactive: true).ignoresSafeArea(edges: .bottom)
                }
            }
            .navigationTitle(state.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Listo") { showMapSheet = false }
                }
                ToolbarItem(placement: .bottomBar) {
                    if let pin = state.mapPin {
                        Button {
                            DirectionsLauncher.openAppleMaps(pin: pin)
                        } label: {
                            Label("Cómo llegar", systemImage: "arrow.triangle.turn.up.right.diamond")
                        }
                    }
                }
            }
        }
        .presentationDetents([.large])
    }
}
