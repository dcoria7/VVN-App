import Foundation
import Observation
import VvnKit

/// Puente entre el `ExploreViewModel` del núcleo y SwiftUI.
///
/// No tiene lógica: el filtrado, el orden, la agrupación y la paginación ya
/// vienen resueltos. Lo único que hace es consumir el `StateFlow` como
/// `AsyncSequence` y publicar el estado con `@Observable`, para que las vistas
/// se recompongan solas.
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
        )
    }

    /// Se llama desde `.task`, así que SwiftUI la cancela al salir de la
    /// pantalla y el ticker del minuto se apaga solo.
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
