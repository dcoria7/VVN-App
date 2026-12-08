import Foundation
import Observation
import VvnKit

/// Bridges the shared `ExploreViewModel` to SwiftUI.
///
/// Filtering, sorting, grouping and pagination come from the shared layer. Consume the
/// `StateFlow` as an `AsyncSequence` and publish with `@Observable` to update the views.
@MainActor
@Observable
final class ExploreModel {
    private let core: ExploreViewModel
    private(set) var state: ExploreState

    init(container: AppContainer = .shared) {
        core = container.makeExploreViewModel()
        state = ExploreState(
            isLoading: true,
            isRefreshing: false,
            error: nil,
            fraccionamiento: nil,
            availableFraccionamientos: [],
            plazas: [],
            parques: [],
            announcements: [],
            venueCount: 0,
            query: "",
            chips: [],
            selectedChip: FilterChip.companion.ALL,
            openVenues: [],
            closedVenues: [],
            openTotal: 0,
            closedTotal: 0,
            suggestions: [],
            visibleParques: [],
        )
    }

    /// SwiftUI cancels the `.task` on exit, stopping the minute ticker.
    func observe() async {
        core.onAppear()
        defer { core.onDisappear() }
        for await next in exploreStateFlow(viewModel: core) {
            state = next
        }
    }

    var query: String {
        get { state.query }
        set { core.onQueryChange(query: newValue) }
    }

    func selectChip(_ value: String) { core.onChipSelect(value: value) }
    func refresh() { core.refresh() }
    func retry() { core.retry() }
    func clearQuery() { core.clearQuery() }
    func loadMoreOpen() { core.loadMoreOpen() }
    func loadMoreClosed() { core.loadMoreClosed() }
    func selectFraccionamiento(_ slug: String) { core.selectFraccionamiento(slug: slug) }
}
