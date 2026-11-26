import SwiftUI
import VvnKit

/// Pantalla Explorar.
///
/// Patrones nativos de iOS, distintos de la web y de Android a propósito:
///  - `NavigationStack` con rutas tipadas y `navigationDestination`, para que el
///    edge-swipe del sistema siga funcionando. Nada de un "atrás" propio.
///  - `.searchable()`, no un campo con lupa dibujada.
///  - `.refreshable`, no un botón "actualizar".
///  - `.task { for await … }` sobre el `Flow` del núcleo: SwiftUI cancela la
///    suscripción al salir, y con ella el recálculo del estado cada minuto.
struct ExploreView: View {
    @State private var model = ExploreModel()
    @State private var path: [VenueRoute] = []

    private let columns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible(), spacing: 12),
    ]

    var body: some View {
        @Bindable var bindable = model

        NavigationStack(path: $path) {
            Group {
                if let error = model.state.error,
                   model.state.openTotal == 0, model.state.closedTotal == 0 {
                    ErrorStateView(error: error) { model.retry() }
                } else if model.state.isLoading,
                          model.state.openTotal == 0, model.state.closedTotal == 0 {
                    ScrollView { ExploreSkeleton() }
                } else {
                    content
                }
            }
            .background(Brand.background)
            .navigationTitle(model.state.fraccionamiento?.name ?? "Explorar")
            .navigationBarTitleDisplayMode(.large)
            .toolbar { fraccionamientoMenu }
            .searchable(
                text: $bindable.query,
                placement: .navigationBarDrawer(displayMode: .always),
                prompt: "Buscar negocio, plaza o giro",
            )
            .refreshable { model.refresh() }
            .navigationDestination(for: VenueRoute.self) { route in
                VenueDetailView(venueId: route.id)
            }
        }
        .task { await model.observe() }
    }

    @ToolbarContentBuilder
    private var fraccionamientoMenu: some ToolbarContent {
        ToolbarItem(placement: .topBarTrailing) {
            // El selector de fraccionamiento de la web navega; aquí es una
            // preferencia que persiste, cambiable desde la barra.
            Menu {
                ForEach(model.state.availableFraccionamientos, id: \.id) { fracc in
                    Button {
                        model.selectFraccionamiento(fracc.slug)
                    } label: {
                        if fracc.slug == model.state.fraccionamiento?.slug {
                            Label(fracc.name, systemImage: "checkmark")
                        } else {
                            Text(fracc.name)
                        }
                    }
                }
            } label: {
                Image(systemName: "mappin.and.ellipse")
                    .accessibilityLabel("Cambiar de fraccionamiento")
            }
        }
    }

    private var content: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 16, pinnedViews: []) {
                Text(model.state.subtitle)
                    .font(.footnote)
                    .foregroundStyle(Brand.secondaryText)
                    .padding(.horizontal, 16)

                chipRow

                if model.state.showingParques {
                    parquesGrid
                } else if model.state.openTotal == 0 && model.state.closedTotal == 0 {
                    emptyState
                } else {
                    if !model.state.openVenues.isEmpty {
                        group(
                            title: "Abiertos ahora",
                            total: Int(model.state.openTotal),
                            cards: model.state.openVenues,
                            hasMore: model.state.hasMoreOpen,
                            onMore: { model.loadMoreOpen() },
                        )
                    }
                    if !model.state.closedVenues.isEmpty {
                        group(
                            title: "Cerrados ahora",
                            total: Int(model.state.closedTotal),
                            cards: model.state.closedVenues,
                            hasMore: model.state.hasMoreClosed,
                            onMore: { model.loadMoreClosed() },
                        )
                    }
                }
            }
            .padding(.vertical, 8)
        }
    }

    private var chipRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(model.state.chips, id: \.value) { chip in
                    Button {
                        model.selectChip(chip.value)
                    } label: {
                        Text(chip.label)
                            .font(.subheadline)
                            .fontWeight(chip.isSelected ? .semibold : .regular)
                            .foregroundStyle(chip.isSelected ? Brand.green : Brand.secondaryText)
                            .padding(.horizontal, 14)
                            .frame(minHeight: minTouchTarget)
                            .background(
                                chip.isSelected ? Brand.greenWash : Brand.surface,
                                in: .capsule,
                            )
                            .overlay(
                                Capsule().stroke(
                                    chip.isSelected ? Brand.green.opacity(0.4) : Brand.hairlineStrong,
                                    lineWidth: 1.5,
                                ),
                            )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
        }
    }

    @ViewBuilder
    private func group(
        title: String,
        total: Int,
        cards: [VenueCard],
        hasMore: Bool,
        onMore: @escaping () -> Void,
    ) -> some View {
        HStack(spacing: 6) {
            Text(title).font(.title3).fontWeight(.bold)
            Text("\(total)")
                .font(.footnote)
                .fontWeight(.semibold)
                .foregroundStyle(Brand.secondaryText)
        }
        .padding(.horizontal, 16)
        .padding(.top, 4)

        LazyVGrid(columns: columns, spacing: 12) {
            ForEach(cards, id: \.id) { card in
                NavigationLink(value: VenueRoute(id: card.id)) {
                    VenueCardView(card: card)
                }
                .buttonStyle(.plain)
                .onAppear {
                    // Scroll infinito. El botón de abajo hace lo mismo: ningún
                    // gesto es el único camino.
                    if hasMore, card.id == cards.last?.id { onMore() }
                }
            }
        }
        .padding(.horizontal, 16)

        if hasMore {
            Button("Ver \(total - cards.count) más", action: onMore)
                .buttonStyle(.bordered)
                .tint(Brand.green)
                .frame(maxWidth: .infinity)
                .frame(minHeight: minTouchTarget)
                .padding(.horizontal, 16)
        }
    }

    @ViewBuilder
    private var parquesGrid: some View {
        if model.state.parques.isEmpty {
            Text("Este fraccionamiento no tiene parques registrados.")
                .font(.callout)
                .foregroundStyle(Brand.secondaryText)
                .frame(maxWidth: .infinity)
                .padding(32)
        } else {
            LazyVGrid(columns: columns, spacing: 12) {
                ForEach(model.state.parques, id: \.id) { parque in
                    ParqueCardView(name: parque.name, imageUrl: parque.coverUrl)
                }
            }
            .padding(.horizontal, 16)
        }
    }

    @ViewBuilder
    private var emptyState: some View {
        if model.state.query.isEmpty {
            Text("Todavía no hay negocios en este filtro.")
                .font(.callout)
                .foregroundStyle(Brand.secondaryText)
                .frame(maxWidth: .infinity)
                .padding(32)
        } else {
            NoResultsView(query: model.state.query) {
                model.clearQuery()
            } suggestions: {
                if !model.state.suggestions.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            ForEach(model.state.suggestions, id: \.id) { card in
                                NavigationLink(value: VenueRoute(id: card.id)) {
                                    VenueCardView(card: card).frame(width: 140)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.horizontal, 16)
                    }
                }
            }
        }
    }
}

/// Ruta tipada de la ficha. Un `struct` `Hashable` en vez de un `String` suelto
/// para que un destino mal escrito sea error de compilación.
struct VenueRoute: Hashable {
    let id: String
}
