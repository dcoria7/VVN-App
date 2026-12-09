import SwiftUI
import PhotosUI
import UniformTypeIdentifiers
import VvnKit

struct OwnerEditor: View {
    let model: OwnerModel
    let section: OwnerSection
    let record: OwnerRecord
    let revision: Int64
    let onClose: () -> Void
    @State private var values: [String: String]
    private let initial: [String: String]
    @State private var discard = false
    @State private var deleting = false
    /// Campo de texto con foco; `nil` oculta el teclado.
    @FocusState private var focusedField: String?
    init(model: OwnerModel, section: OwnerSection, record: OwnerRecord, revision: Int64, onClose: @escaping () -> Void) {
        self.model = model; self.section = section; self.record = record; self.revision = revision; self.onClose = onClose
        var value = Dictionary(uniqueKeysWithValues: OwnerForms.shared.fields(section: section.key).map { ($0.key, record.text(key: $0.key)) })
        if section.key == "hours" { value["opening_hours"] = record.text(key: "opening_hours") }
        if record.id.isEmpty, value["order"] != nil {
            let next = (model.document?.records(section: section.key).compactMap { Int($0.text(key: "order")) }.max() ?? -1) + 1
            value["order"] = String(next)
        }
        initial = value; _values = State(initialValue: value)
    }
    private var dirty: Bool { values != initial }
    /// Claves de los campos de texto en orden, para que "Siguiente" avance al próximo.
    private var textFieldKeys: [String] {
        OwnerForms.shared.fields(section: section.key).filter { OwnerFieldInput.isText($0.kind) }.map(\.key)
    }
    var body: some View {
        Form {
            if model.busy { ProgressView("Guardando…") }
            if section.key == "hours" { OwnerHoursEditor(value: values["opening_hours"] ?? "", focus: $focusedField) { values["opening_hours"] = $0 } }
            ForEach(OwnerForms.shared.fields(section: section.key), id: \.key) { field in
                OwnerFieldInput(field: field, value: Binding(get: { values[field.key] ?? "" }, set: { values[field.key] = $0 }), model: model,
                                focus: $focusedField, isLast: field.key == textFieldKeys.last) { focusNext(after: field.key) }
                if field.key == "daily_image_url" {
                    Text(section.subtitle).font(.footnote).foregroundStyle(.secondary)
                }
            }
            if section.key == "daily" {
                Section("Vista previa") {
                    Text(values["daily_text"] ?? "")
                    if let url = URL(string: values["daily_image_url"] ?? ""), !url.absoluteString.isEmpty { AsyncImage(url: url) { image in image.resizable().scaledToFit() } placeholder: { ProgressView() }.frame(maxHeight: 180) }
                    Text("Se muestra durante 24 horas después de publicar.").font(.footnote).foregroundStyle(.secondary)
                }
            }
            if section.collection && !record.id.isEmpty { Section { Button("Eliminar contenido", role: .destructive) { deleting = true } } }
        }
        .scrollDismissesKeyboard(.interactively)
        .tint(Brand.charcoal)
        .disabled(model.busy)
        .navigationTitle(section.title).navigationBarTitleDisplayMode(.inline)
        .interactiveDismissDisabled(dirty || model.busy)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { if dirty { discard = true } else { onClose() } }.disabled(model.busy) }
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button("Listo") { focusedField = nil }
            }
        }
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 8) {
                if let error = model.error {
                    Text(error)
                        .font(.callout)
                        .foregroundStyle(.red)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .accessibilityIdentifier("owner-save-error")
                    if error.localizedCaseInsensitiveContains("recarga") {
                        Button("Recargar ficha") { Task { await model.load(); if model.error == nil { onClose() } } }
                            .disabled(model.busy)
                    }
                }
                Button { focusedField = nil; Task { await save() } } label: { Text(model.busy ? "Guardando…" : "Guardar cambios").frame(maxWidth: .infinity, minHeight: 44) }
                    .buttonStyle(OwnerPrimaryButtonStyle())
                    .disabled(model.busy || (!dirty && !record.id.isEmpty))
            }
            .padding().background(.bar)
        }
        .confirmationDialog("¿Descartar cambios?", isPresented: $discard, titleVisibility: .visible) { Button("Descartar", role: .destructive) { onClose() }; Button("Seguir editando", role: .cancel) { } }
        .confirmationDialog("¿Eliminar este contenido?", isPresented: $deleting, titleVisibility: .visible) {
            Button("Eliminar", role: .destructive) { Task { await model.save(section: section.key, revision: revision, json: "{}", itemID: record.id, delete: true, onSaved: onClose) } }
        }
    }
    private func focusNext(after key: String) {
        let keys = textFieldKeys
        guard let index = keys.firstIndex(of: key), index + 1 < keys.count else { focusedField = nil; return }
        focusedField = keys[index + 1]
    }
    private func save() async {
        do {
            let json = try OwnerForms.shared.patch(section: section.key, original: record, values: values, creating: record.id.isEmpty)
            var patch = (try JSONSerialization.jsonObject(with: Data(json.utf8))) as! [String: Any]
            if section.key == "hours", values["opening_hours"] != initial["opening_hours"] {
                let text = values["opening_hours"] ?? "null"
                patch["opening_hours"] = text.isEmpty || text == "null" ? NSNull() : try JSONSerialization.jsonObject(with: Data(text.utf8))
            }
            guard !patch.isEmpty else { onClose(); return }
            let data = try JSONSerialization.data(withJSONObject: patch, options: [.sortedKeys])
            await model.save(section: section.key, revision: revision, json: String(decoding: data, as: UTF8.self), itemID: record.id.isEmpty ? nil : record.id, delete: false, onSaved: onClose)
        } catch { model.error = error.localizedDescription }
    }
}

private struct OwnerCrop: Identifiable { let id = UUID(); let image: UIImage }
private struct OwnerFieldInput: View {
    let field: OwnerField
    @Binding var value: String
    let model: OwnerModel
    let focus: FocusState<String?>.Binding
    let isLast: Bool
    let onSubmit: () -> Void
    @State private var selection: PhotosPickerItem?
    @State private var filePicker = false
    @State private var crop: OwnerCrop?
    @State private var fileError: String?
    var body: some View {
        Section(field.label) {
            switch field.kind {
            case "bool": Toggle(field.label, isOn: Binding(get: { value == "true" }, set: { value = String($0) }))
            case "choice":
                Picker(field.label, selection: $value) { ForEach(field.options, id: \.self) { option in Text(OwnerForms.shared.optionLabel(value: option)).tag(option) } }
            case "date":
                Toggle("Definir fecha", isOn: Binding(get: { !value.isEmpty }, set: { value = $0 ? Self.dateFormatter.string(from: Date()) : "" }))
                if !value.isEmpty {
                    DatePicker(field.label, selection: Binding(get: { Self.dateFormatter.date(from: value) ?? Date() }, set: { value = Self.dateFormatter.string(from: $0) }), displayedComponents: .date)
                        .environment(\.timeZone, TimeZone(identifier: "America/Mexico_City")!)
                }
            case "image", "pdf":
                if !value.isEmpty {
                    if field.kind == "image", let url = URL(string: value) { AsyncImage(url: url) { image in image.resizable().scaledToFit() } placeholder: { ProgressView() }.frame(maxHeight: 170).accessibilityLabel(field.label) }
                    else { Text("PDF adjunto") }
                    Button("Retirar archivo", role: .destructive) { value = "" }
                }
                if field.kind == "pdf" { Button("Seleccionar PDF") { filePicker = true } }
                else { PhotosPicker(selection: $selection, matching: .images) { Label(value.isEmpty ? "Seleccionar imagen" : "Cambiar imagen", systemImage: "photo") } }
                if let fileError { Text(fileError).foregroundStyle(.red) }
            default:
                TextField(field.label, text: $value, axis: field.kind == "multiline" ? .vertical : .horizontal)
                    .lineLimit(field.kind == "multiline" ? 3...8 : 1...1)
                    .keyboardType(field.kind == "phone" ? .phonePad : field.kind == "number" ? .numbersAndPunctuation : field.kind == "integer" ? .numberPad : field.kind == "url" ? .URL : .default)
                    .textInputAutocapitalization(["url", "date"].contains(field.kind) ? .never : .sentences)
                    .autocorrectionDisabled(["url", "date", "number", "integer", "phone"].contains(field.kind))
                    .focused(focus, equals: field.key)
                    .submitLabel(isLast ? .done : .next)
                    .onSubmit(onSubmit)
                if field.kind == "date" { Text("AAAA-MM-DD").font(.caption).foregroundStyle(.secondary) }
            }
        }
        .onChange(of: selection) { _, item in
            guard let item else { return }
            Task {
                do {
                    guard let data = try await item.loadTransferable(type: Data.self), data.count <= 20 * 1024 * 1024, let image = UIImage(data: data) else { fileError = "No se pudo leer la imagen o supera 20 MB."; return }
                    fileError = nil
                    if ["logo_url", "cover_url"].contains(field.key) { crop = OwnerCrop(image: image) }
                    else { await uploadImage(image) }
                    selection = nil
                } catch { fileError = "No se pudo leer la imagen. Intenta de nuevo." }
            }
        }
        .fileImporter(isPresented: $filePicker, allowedContentTypes: [.pdf]) { result in
            Task {
                do {
                    let url = try result.get(); guard url.startAccessingSecurityScopedResource() else { fileError = "No se pudo abrir el archivo."; return }
                    defer { url.stopAccessingSecurityScopedResource() }
                    let size = try url.resourceValues(forKeys: [.fileSizeKey]).fileSize ?? 0
                    guard size <= 80 * 1024 * 1024 else { fileError = "El PDF supera 80 MB."; return }
                    let data = try Data(contentsOf: url); await model.upload(data, mime: "application/pdf") { value = $0 }
                } catch { fileError = "No se pudo abrir el PDF." }
            }
        }
        .sheet(item: $crop) { item in OwnerCropView(image: item.image, ratio: field.key == "logo_url" ? 1 : 4 / 3) { image in crop = nil; Task { await uploadImage(image) } } }
    }
    /// Tipos que se muestran con `TextField` (el caso `default` del switch).
    static func isText(_ kind: String) -> Bool { !["bool", "choice", "date", "image", "pdf"].contains(kind) }
    private static var dateFormatter: DateFormatter {
        let format = DateFormatter(); format.locale = Locale(identifier: "en_US_POSIX"); format.timeZone = TimeZone(identifier: "America/Mexico_City"); format.dateFormat = "yyyy-MM-dd"; return format
    }
    private func uploadImage(_ image: UIImage) async {
        let longest = max(image.size.width, image.size.height); let scale = min(1, 1600 / longest)
        let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
        let resized = UIGraphicsImageRenderer(size: size).image { _ in image.draw(in: CGRect(origin: .zero, size: size)) }
        guard let data = resized.jpegData(compressionQuality: 0.85) else { fileError = "No se pudo procesar la imagen."; return }
        await model.upload(data, mime: "image/jpeg") { value = $0 }
    }
}

private struct OwnerCropView: View {
    let image: UIImage
    let ratio: CGFloat
    let onUse: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var zoom = 1.0
    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                GeometryReader { geometry in
                    Image(uiImage: image).resizable().scaledToFill().frame(width: geometry.size.width, height: geometry.size.height).scaleEffect(zoom).clipped()
                }.aspectRatio(ratio, contentMode: .fit).accessibilityLabel("Vista previa del recorte")
                Text("Acercamiento"); Slider(value: $zoom, in: 1...3).accessibilityLabel("Acercamiento")
                Button("Usar recorte") {
                    let width = min(image.size.width, image.size.height * ratio) / zoom
                    let height = width / ratio
                    let cropped = UIGraphicsImageRenderer(size: CGSize(width: width, height: height)).image { _ in
                        image.draw(in: CGRect(x: -(image.size.width - width) / 2, y: -(image.size.height - height) / 2, width: image.size.width, height: image.size.height))
                    }
                    onUse(cropped)
                }.buttonStyle(OwnerPrimaryButtonStyle())
            }.padding().navigationTitle("Ajustar imagen")
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { dismiss() } } }
        }
    }
}
