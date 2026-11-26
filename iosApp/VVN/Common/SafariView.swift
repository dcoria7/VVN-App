import SafariServices
import SwiftUI

/// Abre un enlace **dentro** de la app con `SFSafariViewController`.
///
/// No se usa `openURL`: sacar al vecino a Safari para ver un catálogo en PDF o
/// un Instagram y obligarlo a volver con el conmutador de apps es perder la
/// sesión. Safari embebido regresa con un botón y conserva el contexto.
struct SafariView: UIViewControllerRepresentable {
    let url: URL
    var tintColor: UIColor = UIColor(Brand.greenLight)

    func makeUIViewController(context: Context) -> SFSafariViewController {
        let configuration = SFSafariViewController.Configuration()
        configuration.entersReaderIfAvailable = false
        let controller = SFSafariViewController(url: url, configuration: configuration)
        controller.preferredControlTintColor = tintColor
        controller.dismissButtonStyle = .close
        return controller
    }

    func updateUIViewController(_ controller: SFSafariViewController, context: Context) {}
}

/// Enlace que se puede presentar en hoja. `URL` no es `Identifiable` de fábrica.
struct SafariLink: Identifiable {
    let url: URL
    var id: String { url.absoluteString }

    init?(_ raw: String?) {
        guard let raw, let url = URL(string: raw) else { return nil }
        self.url = url
    }
}
