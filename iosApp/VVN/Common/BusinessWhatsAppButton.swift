import SwiftUI
@preconcurrency import VvnKit

/// Resolves the brand contact from the API, then opens WhatsApp outside the app.
struct BusinessWhatsAppButton<Label: View>: View {
    var venueName: String? = nil
    /// Replaces the default text when the contact is about something else.
    var message: String? = nil
    var onTap: (() -> Void)? = nil
    @ViewBuilder let label: Label
    @State private var busy = false
    @State private var failed = false

    var body: some View {
        Button {
            guard !busy else { return }
            onTap?()
            busy = true
            Task { @MainActor in
                defer { busy = false }
                do {
                    let config = try await AppContainer.shared.repository.config().valueOrNull()
                    // Official VVN contact confirmed by the owner; API configuration may be absent.
                    guard let phone = WhatsAppPhone.shared.normalize(raw: config?.contact.whatsapp)
                        ?? WhatsAppPhone.shared.normalize(raw: "3314050169") else {
                        failed = true
                        return
                    }
                    let message = self.message ?? venueName.map { "Hola, quiero reclamar mi negocio \"\($0)\" en Vive Valle Norte." }
                        ?? "Hola, quiero información para impulsar la presencia de mi negocio en Vive Valle Norte."
                    var chat = URLComponents(string: "https://wa.me/\(phone)")!
                    chat.queryItems = [URLQueryItem(name: "text", value: message)]
                    var deep = URLComponents(string: "whatsapp://send")!
                    deep.queryItems = [URLQueryItem(name: "phone", value: phone), URLQueryItem(name: "text", value: message)]
                    guard let chatUrl = chat.url, let deepUrl = deep.url else { failed = true; return }
                    DirectionsLauncher.openWhatsApp(deepLink: deepUrl.absoluteString, chatUrl: chatUrl.absoluteString)
                } catch {
                    failed = true
                }
            }
        } label: { label }
        .disabled(busy)
        .alert("No pudimos abrir WhatsApp", isPresented: $failed) {
            Button("Aceptar", role: .cancel) { }
        } message: {
            Text("No pudimos obtener el contacto de VVN. Revisa tu conexión y vuelve a intentarlo.")
        }
    }
}
