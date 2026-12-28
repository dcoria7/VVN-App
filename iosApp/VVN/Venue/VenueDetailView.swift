import SwiftUI
import VvnKit

/// Venue detail.
///
/// `VenueDetailState` owns section order, visibility, Pro gating and opening status.
/// Sharing these rules keeps both platforms consistent and avoids the divergence seen in
/// the web implementation.
///
/// Preserve system edge-swipe while the navigation bar is hidden over the cover. Use
/// `ShareLink` for sharing, `.sheet` with `.presentationDetents` for the larger map, and
/// `SFSafariViewController` for links and PDFs.
struct VenueDetailView: View {
    @Environment(\.openURL) private var openURL
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let venueId: String

    @State private var model: VenueDetailModel
    @State private var showMapSheet = false
    @State private var safariLink: SafariLink?
    @State private var showDeliveryPicker = false
    @State private var deliveryLinkFailed = false
    @State private var selectedPhoto: VenuePhotoSelection?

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
        .fullScreenCover(item: $selectedPhoto) { selection in
            VenuePhotoPreview(urls: state.photos.map(\.url), venueName: state.name, initialIndex: selection.index)
        }
        .alert("No pudimos abrir el enlace", isPresented: $deliveryLinkFailed) { Button("Aceptar", role: .cancel) {} }
        .task { await model.observe() }
    }

    // ── Content ──────────────────────────────────────────────────────────────

    private var content: some View {
        ScrollView {
            // Keep section heights stable to prevent repeated layout in the lazy stack as
            // the gallery and promotions load.
            VStack(alignment: .leading, spacing: 0) {
                cover
                    .overlay(alignment: .bottom) {
                        UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28)
                            .fill(Brand.surface).frame(height: 24).accessibilityHidden(true)
                    }
                identity
                PassportBusinessLink(venueID: venueId).padding(.horizontal, 16)

                if state.description_ != nil || !state.tags.isEmpty || state.instagramUrl != nil {
                    about
                }

                if state.showRating { rating }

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
            .background(Brand.surface)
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
                .padding(.bottom, 24)
            }
        }
        .frame(height: 260)
    }

    private var identity: some View {
        SectionCard(topPadding: 0, bottomPadding: 10) {
            if let category = state.categoryLabel {
                CategoryPill(label: category)
            }
            Text(state.name).font(.title2).fontWeight(.bold)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 10) { detailStatus; updatedTime }
                VStack(alignment: .leading, spacing: 8) { detailStatus; updatedTime }
            }

        }
    }

    private var detailStatus: some View {
        HStack(spacing: 8) {
            Capsule().fill(state.status == .open ? Brand.green : Color(hex: 0xD1D5DB))
                .frame(width: 38, height: 22)
                .overlay(alignment: state.status == .open ? .trailing : .leading) {
                    Circle().fill(.white).frame(width: 16, height: 16).padding(3)
                }
            Text(state.status == .open ? "Abierto" : "Cerrado")
                .font(.caption.weight(.semibold))
                .foregroundStyle(state.status == .open ? Brand.green : Brand.secondaryText)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(state.status == .open ? "Abierto" : "Cerrado")
    }

    @ViewBuilder private var updatedTime: some View {
        if let label = state.updatedLabel {
            Text(label).font(.caption).foregroundStyle(Brand.secondaryText)
                .accessibilityIdentifier("venue-updated-label")
        }
    }

    private var rating: some View {
        SectionCard(topPadding: 12) {
            Text("Calificación").font(.headline).accessibilityAddTraits(.isHeader)
            if let average = state.ratingAvgLabel {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(average).font(.title.bold())
                    Text("de 5 · \(state.ratingCount) calificaciones").font(.subheadline).foregroundStyle(Brand.secondaryText)
                }
            } else {
                Text(state.ratingCount == 0 ? "Aún no tiene calificaciones. Sé el primero." : "\(state.ratingCount) personas ya calificaron este negocio. El promedio se muestra a partir de 3.")
                    .font(.subheadline).foregroundStyle(Brand.secondaryText)
            }
            VenueRatingControls(state: state.voting, onOpen: model.openRating, onSubmit: model.submitRating)
            if state.googleReviewUrl != nil {
                GoogleReviewButton(action: openGoogleReview).padding(.top, 4)
            }
        }
    }

    private var about: some View {
        SectionCard(topPadding: 10, bottomPadding: 10) {
            if let text = state.description_ {
                Text(text).font(.callout).foregroundStyle(Brand.secondaryText)
            }
            if !state.tags.isEmpty {
                VenueKeywordLayout(spacing: 8) {
                    ForEach(state.tags, id: \.self) { tag in
                        Text(tag)
                            .font(.subheadline)
                            .foregroundStyle(Brand.secondaryText)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(Brand.surfaceMuted, in: .capsule)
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
                VStack(spacing: 8) {
                    Button {
                        DirectionsLauncher.openAppleMaps(pin: pin)
                    } label: {
                        Label("Cómo llegar", systemImage: "arrow.triangle.turn.up.right.diamond")
                            .frame(maxWidth: .infinity, minHeight: 48)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(Brand.green)

                    Button {
                        DirectionsLauncher.openGoogleMaps(url: directions.googleMaps)
                    } label: {
                        Label("Abrir en Google Maps", systemImage: "arrow.up.right.square")
                            .frame(maxWidth: .infinity, minHeight: 48)
                    }
                    .buttonStyle(.bordered)
                    .tint(Brand.green)
                }
            }
        }
    }

    private var photos: some View {
        SectionCard {
            Text("Fotos").font(.headline)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                ForEach(Array(state.photos.enumerated()), id: \.element.id) { index, photo in
                    Button { selectedPhoto = VenuePhotoSelection(index: index) } label: {
                        RemoteImage(url: photo.url) { Brand.surfaceMuted }
                        .aspectRatio(1, contentMode: .fit)
                        .clipShape(.rect(cornerRadius: 12))
                    }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Foto \(index + 1) de \(state.photos.count) de \(state.name)")
                        .accessibilityHint("Abrir vista previa")
                        .accessibilityIdentifier("venue-photo-\(index)")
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
            PromotionTicket(promo: promo, venueName: state.name, venueLogoUrl: state.venue?.media.logoUrl) {
                AppContainer.shared.repository.analytics.promotionCopied(id: promo.id)
            }
        }
    }

    private func dailyUpdate(_ update: DailyUpdate) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Actualización del día")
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
        .padding(.vertical, 20)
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

    /// Group by category while preserving the order supplied by the shared layer.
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
            BusinessWhatsAppButton(venueName: state.name) { Text("Reclamar este negocio") }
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

    // ── Primary action within thumb reach ────────────────────────────────────

    /// Resolve the primary action to a Swift type.
    ///
    /// Resolve the sealed class outside the `@ViewBuilder`. Otherwise `safeAreaInset`
    /// retained an `EmptyView` when the state changed from `None` to `WhatsApp`.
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
        if primaryActionUI != nil || !state.deliveryLinks.isEmpty {
            Group {
                if dynamicTypeSize.isAccessibilitySize {
                    VStack(spacing: 8) { contactActions }
                } else {
                    HStack(spacing: 8) { contactActions }
                }
            }
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("accion-principal")
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(.bar)
        }
    }

    @ViewBuilder private var contactActions: some View {
        if let action = primaryActionUI {
            switch action {
            case .whatsApp(let chat, let deep):
                Button {
                    model.recordPrimaryAction()
                    DirectionsLauncher.openWhatsApp(deepLink: deep, chatUrl: chat)
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "message").font(.system(size: 20)).accessibilityHidden(true)
                        Text(state.deliveryLinks.isEmpty ? "Contactar por WhatsApp" : "WhatsApp").font(.callout.weight(.semibold))
                    }
                }
                .buttonStyle(VenueContactButtonStyle())
            case .website(let url):
                Button {
                    model.recordPrimaryAction()
                    safariLink = SafariLink(url)
                } label: {
                    Text(state.deliveryLinks.isEmpty ? "Visitar página web" : "Página web").font(.callout.weight(.semibold))
                }
                .buttonStyle(VenueContactButtonStyle(color: Brand.green))
            }
        }
        if !state.deliveryLinks.isEmpty {
            Button {
                if let only = state.deliveryLinks.first, state.deliveryLinks.count == 1 { openDelivery(only.platform) }
                else { showDeliveryPicker = true }
            } label: {
                Text(state.deliveryLinks.count == 1 ? "Pedir en \(state.deliveryLinks[0].label)" : "Pedir a domicilio")
                    .font(.callout.weight(.semibold))
            }
            .buttonStyle(VenueContactButtonStyle(color: Color(hex: 0x2D3130)))
            .accessibilityIdentifier("venue-delivery-cta")
            // Attach the dialog to the button that opens it. Since iOS 26 an action sheet
            // presents as a popover anchored to the view that owns the modifier; on the
            // whole screen it pointed at the cover image, far from this button (HIG:
            // action sheets originate from the control that triggered them).
            .confirmationDialog("Pedir a domicilio", isPresented: $showDeliveryPicker, titleVisibility: .visible) {
                ForEach(state.deliveryLinks, id: \.platform) { link in
                    Button("Pedir en \(link.label)") { openDelivery(link.platform) }
                }
                Button("Cancelar", role: .cancel) {}
            } message: { Text("Elige una plataforma para \(state.name)") }
        }
    }

    private func openDelivery(_ platform: String) {
        guard let destination = model.deliveryOpened(platform), let url = URL(string: destination) else { return }
        openURL(url) { accepted in if !accepted { deliveryLinkFailed = true } }
    }

    /// Leaves the app so the visitor uses the Google account already signed in on the device.
    private func openGoogleReview() {
        guard let destination = model.googleReviewOpened(), let url = URL(string: destination) else { return }
        openURL(url) { accepted in if !accepted { deliveryLinkFailed = true } }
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

/// Match the web's 48-point base height without adding native button padding twice.
private struct VenueContactButtonStyle: ButtonStyle {
    var color: Color = Brand.whatsApp
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(.white)
            .padding(.horizontal, 12)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(color, in: .rect(cornerRadius: 16))
            .opacity(configuration.isPressed ? 0.8 : 1)
    }
}
