import MapKit
import SwiftUI
import VvnKit

/// Venue map uses MapKit without an API key. Android uses MapLibre with OpenStreetMap
/// tiles.
struct VenueMapView: View {
    let pin: VenueDetailState.MapPin
    var interactive: Bool = false

    private var coordinate: CLLocationCoordinate2D {
        CLLocationCoordinate2D(latitude: pin.lat, longitude: pin.lng)
    }

    var body: some View {
        Map(
            initialPosition: .region(
                MKCoordinateRegion(
                    center: coordinate,
                    span: MKCoordinateSpan(latitudeDelta: 0.004, longitudeDelta: 0.004),
                ),
            ),
            interactionModes: interactive ? .all : [],
        ) {
            Marker(pin.label, coordinate: coordinate)
                .tint(Brand.greenLight)
        }
        .accessibilityLabel("Mapa con la ubicación de \(pin.label)")
    }
}

/// Directions actions for the venue.
///
/// Use `MKMapItem.openInMaps` to open Apple Maps directly and offer Google Maps in a
/// secondary menu. Android uses its system app chooser.
enum DirectionsLauncher {
    static func openAppleMaps(pin: VenueDetailState.MapPin) {
        let coordinate = CLLocationCoordinate2D(latitude: pin.lat, longitude: pin.lng)
        let item = MKMapItem(placemark: MKPlacemark(coordinate: coordinate))
        item.name = pin.label
        item.openInMaps(launchOptions: [
            MKLaunchOptionsDirectionsModeKey: MKLaunchOptionsDirectionsModeDriving,
        ])
    }

    static func openGoogleMaps(url: String) {
        guard let parsed = URL(string: url) else { return }
        UIApplication.shared.open(parsed)
    }

    static func openWhatsApp(deepLink: String, chatUrl: String) {
        guard let deep = URL(string: deepLink) else { return }
        UIApplication.shared.open(deep) { opened in
            if !opened, let web = URL(string: chatUrl) {
                UIApplication.shared.open(web)
            }
        }
    }
}
