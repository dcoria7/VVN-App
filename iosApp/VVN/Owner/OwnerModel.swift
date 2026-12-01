import Foundation
import Observation
@preconcurrency import VvnKit

@MainActor @Observable
final class OwnerModel {
    private let api = AppContainer.shared.api
    private let store = OwnerSessionStore()
    private var credentials: OwnerCredentials?
    private var payload = ""
    var document: OwnerDocument?
    var preview: OwnerPreview?
    var busy = false
    var error: String?
    var message: String?
    init() { credentials = store.read() }

    func perform(_ action: @escaping @MainActor () async throws -> Void) async {
        guard !busy else { return }
        busy = true; error = nil
        defer { busy = false }
        do {
            guard api != nil else { throw NSError(domain: "VVN", code: 0, userInfo: [NSLocalizedDescriptionKey: "El acceso no está disponible en esta versión de prueba."]) }
            try await action()
        } catch is CancellationError {
            self.error = "La operación se interrumpió. Tus cambios siguen en el formulario; intenta de nuevo."
        }
        catch {
            let apiError = (error as NSError).userInfo["KotlinException"] as? VvnApiException
            if let apiError, ["unauthorized", "pro_required"].contains(apiError.code) || (credentials?.pendingPayload.isEmpty == false && ["invitation_unavailable", "device_linked", "already_linked"].contains(apiError.code)) {
                store.clear(); credentials = nil; document = nil; preview = nil
            }
            self.error = apiError?.detail ?? apiError.map { OwnerForms.shared.errorMessage(code: $0.code) } ?? error.localizedDescription
        }
    }
    func load() async {
        guard credentials != nil else { return }
        await perform {
            guard var c = self.credentials else { return }
            if !c.pendingPayload.isEmpty {
                try await self.api!.ownerClaim(payload: c.pendingPayload, session: c.token, device: c.device)
                c.pendingPayload = ""; try self.store.save(c); self.credentials = c
            }
            self.document = try await self.api!.ownerRead(session: c.token, device: c.device)
        }
    }
    func scan(_ payload: String) async {
        await perform {
            guard self.credentials == nil else { throw NSError(domain: "VVN", code: 0, userInfo: [NSLocalizedDescriptionKey: "Este teléfono ya tiene una vinculación. Solicita su revocación al administrador."]) }
            self.preview = try await self.api!.ownerPreview(payload: payload); self.payload = payload
        }
    }
    func cancelPreview() { preview = nil; payload = "" }
    func claim() async {
        await perform {
            var c: OwnerCredentials
            if let existing = self.credentials { c = existing } else { c = try self.store.create(payload: self.payload); self.credentials = c }
            try await self.api!.ownerClaim(payload: self.payload, session: c.token, device: c.device)
            c.pendingPayload = ""; try self.store.save(c); self.credentials = c
            self.preview = nil; self.payload = ""
            self.document = try await self.api!.ownerRead(session: c.token, device: c.device)
        }
    }
    func save(section: String, revision: Int64, json: String, itemID: String?, delete: Bool, onSaved: @escaping () -> Void) async {
        await perform {
            guard let c = self.credentials else {
                throw NSError(domain: "VVN", code: 0, userInfo: [NSLocalizedDescriptionKey: "El acceso no está disponible. Vuelve a abrir Mi negocio para actualizarlo."])
            }
            try await self.api!.ownerSave(session: c.token, device: c.device, section: section, revision: revision, valuesJson: json, itemId: itemID, delete: delete)
            self.message = "Cambios guardados"; onSaved()
            self.document = try await self.api!.ownerRead(session: c.token, device: c.device)
        }
    }
    func upload(_ data: Data, mime: String, onUploaded: @escaping (String) -> Void) async {
        await perform {
            guard let c = self.credentials else { return }
            let url = try await self.api!.ownerUploadEncoded(session: c.token, device: c.device, base64: data.base64EncodedString(), mimeType: mime)
            onUploaded(url)
        }
    }
}
