import Observation
import SwiftUI
import VvnKit

@MainActor
@Observable
private final class TodayModel {
    let core: TodayViewModel
    private(set) var state = TodayState(
        isLoading: true, isRefreshing: false, isLoadingMore: false,
        hasMore: false, error: nil, announcements: [], updates: []
    )

    init(container: AppContainer = .shared) {
        core = makeTodayViewModel(repository: container.repository)
    }

    func observe() async {
        core.onAppear()
        defer { core.onDisappear() }
        for await update in todayStateFlow(viewModel: core) {
            state = update
        }
    }

    func refresh() async {
        core.reload()
        for await update in todayStateFlow(viewModel: core) {
            if !update.isLoading && !update.isRefreshing { return }
        }
    }
}

struct TodayView: View {
    @State private var model = TodayModel()

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    ForEach(model.state.announcements, id: \.id) { notice in
                        SectionCard {
                            Label(notice.title, systemImage: "megaphone")
                                .font(.headline)
                                .foregroundStyle(Brand.green)
                            Text(notice.text)
                        }
                    }

                    ForEach(model.state.updates, id: \.venueId) { update in
                        NavigationLink(value: VenueRoute(id: update.venueId)) {
                            SectionCard {
                                HStack {
                                    Text(update.venueName).font(.headline)
                                    Spacer()
                                    Image(systemName: "chevron.right").font(.footnote)
                                }
                                if let text = update.text {
                                    Text(text).font(.callout)
                                }
                                if let image = update.imageUrl {
                                    RemoteImage(url: image) { Brand.surfaceMuted }
                                        .aspectRatio(16.0 / 10.0, contentMode: .fit)
                                        .clipShape(.rect(cornerRadius: 12))
                                        .accessibilityLabel("Imagen de la novedad")
                                }
                            }
                        }
                        .buttonStyle(.plain)
                    }

                    footer
                }
                .padding(.vertical, 12)
            }
            .background(Brand.background)
            .navigationTitle("Hoy en Valle Norte")
            .navigationDestination(for: VenueRoute.self) { route in
                VenueDetailView(venueId: route.id)
            }
            .refreshable { await model.refresh() }
            .task { await model.observe() }
        }
    }

    @ViewBuilder
    private var footer: some View {
        if let error = model.state.error {
            ErrorStateView(error: error) { model.core.retry() }
        } else if model.state.isLoading || model.state.isLoadingMore {
            ProgressView()
                .frame(maxWidth: .infinity)
                .padding()
                .accessibilityLabel("Cargando novedades")
        } else if model.state.hasMore && !model.state.isRefreshing {
            Button("Cargar más") { model.core.loadMore() }
                .buttonStyle(.bordered)
                .frame(maxWidth: .infinity, minHeight: minTouchTarget)
        } else if model.state.announcements.isEmpty && model.state.updates.isEmpty && !model.state.isRefreshing {
            ContentUnavailableView(
                "Sin novedades por ahora",
                systemImage: "calendar",
                description: Text("Aquí aparecerán las actualizaciones de los negocios y los avisos de la zona.")
            )
        }
    }
}
