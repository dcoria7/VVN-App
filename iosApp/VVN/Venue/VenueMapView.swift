import MapKit
import SwiftUI
import VvnKit

/// Mapa de la ficha, con **MapKit**: es lo nativo en iOS y no necesita llave.
/// En Android el equivalente es MapLibre con tiles de OpenStreetMap.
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

/// Acciones de navegación hacia el negocio.
///
/// En iOS se abre **Apple Maps directo** con `MKMapItem.openInMaps`, y Google
/// Maps queda en un menú secundario. Preguntar primero no es nativo aquí: el
/// diálogo de la web no se porta. En Android es al revés — allá el selector del
/// sistema **sí** es lo nativo.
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
