import Foundation
import Observation
import VvnKit

/// Bridges the shared `VenueDetailViewModel` to SwiftUI.
///
/// The shared layer provides Pro gating, opening status and promotion validity, and
/// recalculates them every minute while the screen is active.
@MainActor
@Observable
final class VenueDetailModel {
    private let core: VenueDetailViewModel
    private(set) var state: VenueDetailState
    private let venueId: String

    init(venueId: String, container: AppContainer = .shared) {
        self.venueId = venueId
        core = container.makeVenueDetailViewModel()
        state = VenueDetailState(
            isLoading: true,
            error: nil,
            venue: nil,
            plaza: nil,
            coverUrl: nil,
            name: "",
            categoryLabel: nil,
            status: .closed,
            updatedLabel: nil,
            description: nil,
            ratingAvgLabel: nil,
            ratingCount: 0,
            showRating: false,
            voting: VenueVotingState(
                isAvailable: false, isOpen: false, isLoading: false,
                hasLoaded: false, isSaving: false, myStars: 0, error: nil
            ),
            hours: [],
            todayHoursLabel: nil,
            locationLine: nil,
            isAmbulatory: false,
            mapPin: nil,
            directions: nil,
            shareUrl: "",
            showClaimBanner: false,
            reportWhatsAppUrl: nil,
            isPro: false,
            tags: [],
            instagramUrl: nil,
            photos: [],
            promotions: [],
            dailyUpdate: nil,
            catalogUrl: nil,
            catalogUpdatedLabel: nil,
            menuItems: [],
            menuTitle: "Menú",
            services: [],
            primaryAction: PrimaryAction.None(),
            lockedFeatures: [],
        )
    }

    func observe() async {
        core.load(id: venueId)
        defer { core.onDisappear() }
        for await next in venueDetailStateFlow(viewModel: core) {
            state = next
        }
    }

    func retry() { core.retry() }

    func deliveryOpened(_ platform: String) -> String? { core.deliveryOpened(platform: platform) }

    func googleReviewOpened() -> String? { core.googleReviewOpened() }

    func recordPrimaryAction() { core.recordPrimaryAction() }

    func openRating() { core.openRating() }

    func submitRating(_ stars: Int) { core.submitRating(stars: Int32(stars)) }
}
