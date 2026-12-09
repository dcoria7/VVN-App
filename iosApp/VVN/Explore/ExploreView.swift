import SwiftUI
import VvnKit

/// Explore screen.
///
/// Use a `NavigationStack` with typed routes and `navigationDestination` to preserve system
/// edge-swipe, plus `.searchable()` and `.refreshable`. Observe the shared flow with `.task
/// { for await … }` so leaving the screen cancels the subscription and the minute ticker.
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
            VStack(spacing: 0) {
                FraccionamientoSegment(
                    zones: model.state.availableFraccionamientos,
                    selectedSlug: model.state.fraccionamiento?.slug,
                    onSelect: model.selectFraccionamiento
                )
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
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
                // Al desplazar los resultados se oculta el teclado de la búsqueda (patrón de Apple).
                .scrollDismissesKeyboard(.immediately)
            }
            .background(Brand.background)
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { VvnLogoToolbar() }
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
        Text(title).font(.title3).fontWeight(.bold)
        .padding(.horizontal, 16)
        .padding(.top, 4)

        LazyVGrid(columns: columns, spacing: 12) {
            ForEach(cards, id: \.id) { card in
                NavigationLink(value: VenueRoute(id: card.id)) {
                    VenueCardView(card: card)
                }
                .buttonStyle(.plain)
                .onAppear {
                    // Infinite scroll and the load-more button offer the same action.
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
        if model.state.visibleParques.isEmpty {
            if model.state.query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Text("Este fraccionamiento no tiene parques registrados.")
                    .font(.callout)
                    .foregroundStyle(Brand.secondaryText)
                    .frame(maxWidth: .infinity)
                    .padding(32)
            } else {
                emptyState
            }
        } else {
            LazyVGrid(columns: columns, spacing: 12) {
                ForEach(model.state.visibleParques, id: \.id) { parque in
                    ParqueCardView(name: parque.name, imageUrl: parque.coverUrl)
                }
            }
            .padding(.horizontal, 16)
        }
    }

    @ViewBuilder
    private var emptyState: some View {
        if model.state.query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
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

/// Typed venue route. A `Hashable` struct catches destination typos at compile time.
struct VenueRoute: Hashable, Identifiable {
    let id: String
}
