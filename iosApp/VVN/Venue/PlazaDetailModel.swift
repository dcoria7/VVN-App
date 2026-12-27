import Observation
import VvnKit

/// Bridges the shared `PlazaDetailViewModel` to SwiftUI.
@MainActor
@Observable
final class PlazaDetailModel {
    private let core: PlazaDetailViewModel
    private let plazaId: String
    private(set) var state = initialPlazaDetailState()

    init(plazaId: String, container: AppContainer = .shared) {
        self.plazaId = plazaId
        core = container.makePlazaDetailViewModel()
    }

    func observe() async {
        core.load(id: plazaId)
        defer { core.onDisappear() }
        for await next in plazaDetailStateFlow(viewModel: core) { state = next }
    }

    func retry() { core.retry() }

    func recordRentTap() { core.recordRentTap() }
}
