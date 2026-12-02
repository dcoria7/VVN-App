import SafariServices
import SwiftUI

/// Opens links inside the app with `SFSafariViewController`.
///
/// Embedded Safari gives users a direct return from a PDF catalog or Instagram and
/// preserves their place in the app.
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

/// Link that can be presented in a sheet. `URL` does not conform to `Identifiable` by
/// default.
struct SafariLink: Identifiable {
    let url: URL
    var id: String { url.absoluteString }

    init?(_ raw: String?) {
        guard let raw, let url = URL(string: raw) else { return nil }
        self.url = url
    }
}
