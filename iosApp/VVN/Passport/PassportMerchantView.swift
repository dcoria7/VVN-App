import SwiftUI
@preconcurrency import VvnKit

struct PassportMerchantView: View {
    let owner: OwnerCredentials?
    @State private var access: OwnerCredentials?
    @State private var overview: PassportResponse?
    @State private var preview: PassportResponse?
    @State private var payload: String?
    @State private var kind = "purchase"
    @State private var selection: Set<String> = []
    @State private var scan = false
    @State private var busy = false
    @State private var error: String?
    @State private var message: String?
    @State private var configuring = false
    @State private var title = ""
    @State private var condition = ""
    @State private var reward = ""
    @State private var target = 4
    @State private var end = Date().addingTimeInterval(7 * 86400)
    @FocusState private var focusedField: ChallengeField?
    private enum ChallengeField: Hashable { case title, condition, reward }

    private static let environment = Bundle.main.object(forInfoDictionaryKey: "VVNEnvironment") as? String ?? ""
    private let store = OwnerSessionStore(namespace: "passport.merchant." + PassportMerchantView.environment,
                                          directory: "PassportMerchant/" + PassportMerchantView.environment)

    var body: some View {
        List {
            if let error { Text(error).foregroundStyle(.red) }
            if let message { Text(message).font(.headline) }
            if busy { ProgressView() }
            if let preview {
                Section(kind == "purchase" ? "Revisar compra" : "Revisar canje") {
                    if preview.entries.isEmpty { Text("Esta compra no suma sellos en este negocio.") }
                    ForEach(preview.entries, id: \.id) { entry in
                        if kind == "purchase" {
                            Toggle(isOn: Binding(get: { selection.contains(entry.id) }, set: {
                                if $0 { selection.insert(entry.id) } else { selection.remove(entry.id) }
                            })) {
                                entryLabel(entry)
                            }
                        } else { entryLabel(entry) }
                    }
                    if !preview.entries.isEmpty {
                        Button(kind == "purchase" ? "Confirmar compra" : "Confirmar canje") {
                            Task { await confirm() }
                        }.disabled(busy || (kind == "purchase" && selection.isEmpty))
                    }
                    Button("Volver") { self.preview = nil; payload = nil; error = nil }.disabled(busy)
                }
            } else if let overview {
                Section {
                    Button("Validar compra") { openScanner(kind: "purchase") }
                    Button("Validar canje") { openScanner(kind: "redeem") }
                    if overview.canConfigure { Button("Crear pasaporte VVN") { configuring = true } }
                }.disabled(busy)
                Section("Historial") {
                    if overview.history.isEmpty { Text("Aún no hay operaciones.") }
                    ForEach(Array(overview.history.enumerated()), id: \.offset) { _, row in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(row.kind == "purchase" ? "Compra validada" : "Beneficio canjeado").font(.headline)
                            Text(row.date).foregroundStyle(.secondary)
                            Text(row.entries.map(\.title).joined(separator: " · "))
                        }
                    }
                }
            } else {
                if owner == nil && access == nil {
                    Text("Vincula el dispositivo autorizado para validar el Pasaporte general.")
                    Button("Escanear QR de acceso") { openScanner(kind: "access") }.disabled(busy)
                } else {
                    Button("Actualizar acceso") { Task { await load() } }.disabled(busy)
                }
            }
        }
        .navigationTitle("Pasaporte VVN")
        .navigationBarTitleDisplayMode(.inline)
        .task { access = owner ?? store.read(); if access != nil { await load() } }
        .sheet(isPresented: $scan) {
            NavigationStack {
                OwnerScanner { code in scan = false; Task { await scanned(code) } }
                    .navigationTitle("Escanear QR")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { scan = false } } }
            }
        }
        .sheet(isPresented: $configuring) {
            NavigationStack {
                Form {
                    if let error { Text(error).foregroundStyle(.red) }
                    TextField("Nombre del reto", text: $title)
                        .focused($focusedField, equals: .title)
                        .submitLabel(.next)
                        .onSubmit { focusedField = .condition }
                    TextField("Compra elegible", text: $condition, axis: .vertical)
                        .focused($focusedField, equals: .condition)
                    TextField("Premio", text: $reward)
                        .focused($focusedField, equals: .reward)
                        .submitLabel(.done)
                        .onSubmit { focusedField = nil }
                    Stepper("\(target) compras", value: $target, in: 2...12)
                    DatePicker("Vigente hasta", selection: $end, displayedComponents: .date)
                        .environment(\.timeZone, TimeZone(identifier: "America/Mexico_City") ?? .current)
                    Button("Publicar pasaporte") { focusedField = nil; Task { await configure() } }
                        .disabled(busy || [title, condition, reward].contains { $0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty })
                }
                .scrollDismissesKeyboard(.interactively)
                .navigationTitle("Pasaporte de mi negocio")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { configuring = false }.disabled(busy) }
                    ToolbarItemGroup(placement: .keyboard) {
                        Spacer()
                        Button("Listo") { focusedField = nil }
                    }
                }
            }
        }
    }

    private func entryLabel(_ entry: PassportEntry) -> some View {
        VStack(alignment: .leading) {
            Text(entry.title).font(.headline)
            Text(entry.condition)
        }
    }

    private func openScanner(kind: String) {
        self.kind = kind; error = nil; message = nil; scan = true
    }

    private func load() async {
        await perform {
            if let access, !access.pendingPayload.isEmpty { try await claim(access.pendingPayload) }
            overview = try await request("history")
        }
    }

    private func scanned(_ code: String) async {
        await perform {
            if kind == "access" {
                try await claim(code)
                overview = try await request("history")
            } else {
                payload = code
                let response = try await request("preview", kind: kind, payload: code)
                if response.status == "confirmed" { try await completed(response) }
                else { preview = response; selection = [] }
            }
        }
    }

    private func claim(_ code: String) async throws {
        if access == nil { access = try store.create(payload: code) }
        _ = try await request("claim", payload: code)
        if var linked = access {
            linked.pendingPayload = ""
            try store.save(linked)
            access = linked
        }
    }

    private func confirm() async {
        guard let payload else { return }
        await perform {
            let response = try await request("confirm", kind: kind, payload: payload, selected: selection.sorted())
            try await completed(response)
        }
    }

    private func completed(_ response: PassportResponse) async throws {
        message = kind == "purchase" ? "Compra validada · " + response.entries.map(\.title).joined(separator: " · ") :
            "Beneficio canjeado"
        preview = nil; payload = nil
        overview = try await request("history")
    }

    private func configure() async {
        await perform {
            let formatter = DateFormatter()
            formatter.calendar = Calendar(identifier: .gregorian)
            formatter.locale = Locale(identifier: "en_US_POSIX")
            formatter.timeZone = TimeZone(identifier: "America/Mexico_City")
            formatter.dateFormat = "yyyy-MM-dd"
            _ = try await request("configure", endsOn: formatter.string(from: end))
            configuring = false
            message = "Reto publicado"
        }
    }

    private func request(_ op: String, kind: String? = nil, payload: String? = nil,
                         selected: [String] = [], endsOn: String? = nil) async throws -> PassportResponse {
        guard let api = AppContainer.shared.api, let access else { throw CocoaError(.featureUnsupported) }
        return try await api.passportMerchant(operation: op, session: access.token, device: access.device,
            kind: kind, payload: payload, selectedIds: selected, title: endsOn == nil ? nil : title,
            condition: endsOn == nil ? nil : condition, reward: endsOn == nil ? nil : reward,
            target: Int32(target), endsOn: endsOn)
    }

    private func perform(_ action: () async throws -> Void) async {
        guard !busy else { return }
        busy = true; error = nil
        defer { busy = false }
        do { try await action() }
        catch is CancellationError { }
        catch {
            self.error = passportError(error)
            let api = (error as NSError).userInfo["KotlinException"] as? VvnApiException
            if owner == nil, overview == nil, let api, ["unauthorized", "conflict", "invalid"].contains(api.code) {
                store.clear(); access = nil
            }
        }
    }
}
