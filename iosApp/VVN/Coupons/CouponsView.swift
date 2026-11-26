import Observation
import SwiftUI
import VvnKit

@MainActor
@Observable
private final class CouponsModel {
    let core: CouponsViewModel
    private(set) var state = CouponsState(
        isLoading: true, isRefreshing: false, isLoadingMore: false,
        hasMore: false, error: nil, venues: []
    )

    init(container: AppContainer = .shared) {
        core = makeCouponsViewModel(repository: container.repository, preferences: container.preferences)
    }

    func observe() async {
        core.onAppear()
        defer { core.onDisappear() }
        for await update in couponsStateFlow(viewModel: core) {
            state = update
        }
    }

    func refresh() async {
        core.reload()
        for await update in couponsStateFlow(viewModel: core) {
            if !update.isLoading && !update.isRefreshing { return }
        }
    }
}

struct CouponsView: View {
    @State private var model = CouponsModel()

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 16) {
                    ForEach(model.state.venues, id: \.id) { venue in
                        NavigationLink(value: VenueRoute(id: venue.id)) {
                            HStack {
                                Text(venue.name).font(.headline)
                                Spacer()
                                Image(systemName: "chevron.right").font(.footnote)
                            }
                            .frame(minHeight: minTouchTarget)
                            .padding(.horizontal, 16)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)

                        ForEach(venue.promotions, id: \.id) { promo in
                            PromotionTicket(promo: promo, venueName: venue.name, shareUrl: venue.shareUrl) {
                                AppContainer.shared.repository.analytics.promotionCopied(id: promo.id)
                            }
                        }
                    }

                    if let error = model.state.error {
                        ErrorStateView(error: error) { model.core.retry() }
                    } else if model.state.isLoading || model.state.isLoadingMore {
                        ProgressView()
                            .frame(maxWidth: .infinity)
                            .padding()
                            .accessibilityLabel("Cargando cupones")
                    } else if model.state.hasMore {
                        Button("Cargar más") { model.core.loadMore() }
                            .buttonStyle(.bordered)
                            .frame(maxWidth: .infinity, minHeight: minTouchTarget)
                    } else if model.state.venues.isEmpty && !model.state.isRefreshing {
                        ContentUnavailableView(
                            "Sin cupones vigentes",
                            systemImage: "ticket",
                            description: Text("Las ofertas y cupones de tu zona aparecerán aquí.")
                        )
                    }
                }
                .padding(.vertical, 12)
            }
            .background(Brand.background)
            .navigationTitle("Cupones de la zona")
            .navigationDestination(for: VenueRoute.self) { route in
                VenueDetailView(venueId: route.id)
            }
            .refreshable { await model.refresh() }
            .task { await model.observe() }
        }
    }
}
