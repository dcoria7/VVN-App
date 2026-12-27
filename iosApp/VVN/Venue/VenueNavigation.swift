import SwiftUI

/// Typed venue route. A `Hashable` struct catches destination typos at compile time.
struct VenueRoute: Hashable, Identifiable {
    let id: String
    /// Shopping center screen that pushed this venue. Its banner then goes back to that
    /// screen instead of stacking another copy.
    var fromPlazaId: String?
}

struct PlazaRoute: Hashable {
    let id: String
}

extension View {
    /// Destinations reachable from venue detail. Apply once at the root of every
    /// `NavigationStack` that can show a venue: venue, plaza and passport link to each
    /// other, and a value without a registered destination does nothing when tapped.
    func venueDestinations() -> some View {
        navigationDestination(for: VenueRoute.self) { route in
            VenueDetailView(venueId: route.id, fromPlazaId: route.fromPlazaId)
        }
        .navigationDestination(for: PlazaRoute.self) { PlazaDetailView(plazaId: $0.id) }
        .navigationDestination(for: PassportDestination.self) { PassportView(destination: $0) }
    }
}
