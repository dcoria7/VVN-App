import SwiftUI
@preconcurrency import VvnKit

private struct OwnerRoute: Identifiable {
    let id = UUID()
    let section: OwnerSection
}
struct OwnerView: View {
    @State private var model = OwnerModel()
    @State private var scanner = false
    @State private var route: OwnerRoute?
    @State private var publicVenue = false
    @State private var passportAvailable = false
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if model.busy { ProgressView("Cargando…").frame(maxWidth: .infinity) }
                if let error = model.error {
                    OwnerPanel {
                        Text(error).font(.subheadline).foregroundStyle(.red)
                        if model.canRetryAccess {
                            Button("Reintentar acceso") { Task { await model.load() } }.frame(minHeight: 44)
                        }
                    }
                }
                if let message = model.message {
                    Text(message).font(.subheadline.weight(.medium)).foregroundStyle(Brand.charcoal)
                        .padding(14).frame(maxWidth: .infinity, alignment: .leading)
                        .background(Brand.surfaceMuted, in: .rect(cornerRadius: 14))
                }
                if let document = model.document {
                    OwnerPanel {
                        Text("Tu ficha pública").font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                        Text(document.venue.text(key: "name")).font(.title2.bold()).foregroundStyle(Brand.charcoal)
                        Text("Los cambios se publican al guardar.").font(.subheadline).foregroundStyle(Brand.secondaryText)
                        Button("Ver ficha pública") { publicVenue = true }
                            .buttonStyle(.bordered).frame(minHeight: 44)
                    }
                    OwnerStatusCard(model: model, document: document)
                    NavigationLink { PassportMerchantView(owner: model.linkedCredentials) } label: {
                        HStack(spacing: 14) {
                            VStack(alignment: .leading, spacing: 5) {
                                Text("Pasaporte VVN").font(.headline).foregroundStyle(Brand.charcoal)
                                Text("Crea el pasaporte de tu negocio y valida compras y canjes.")
                                    .font(.subheadline).foregroundStyle(Brand.secondaryText)
                            }
                            Spacer(minLength: 0)
                            Image(systemName: "chevron.right").font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                        }
                        .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
                        .padding(16).background(Brand.surface, in: .rect(cornerRadius: 18))
                        .overlay(RoundedRectangle(cornerRadius: 18).stroke(Brand.hairline, lineWidth: 1))
                        .contentShape(.rect(cornerRadius: 18))
                    }.buttonStyle(.plain)
                        .accessibilityIdentifier("owner-passport-entry")
                    Text("Administra tu ficha").font(.headline).foregroundStyle(Brand.charcoal)
                    VStack(spacing: 10) {
                        ForEach(OwnerForms.shared.sections.filter { section in
                            let type = document.venue.text(key: "type")
                            return (section.key != "menu" || ["food", "both", "product"].contains(type)) && (section.key != "services" || ["service", "both"].contains(type))
                        }, id: \.key) { section in
                            Button { route = OwnerRoute(section: section) } label: {
                                HStack(spacing: 14) {
                                    VStack(alignment: .leading, spacing: 5) {
                                        Text(section.title).font(.headline).foregroundStyle(Brand.charcoal)
                                        Text(section.subtitle).font(.subheadline).foregroundStyle(Brand.secondaryText)
                                    }
                                    Spacer(minLength: 0)
                                    Image(systemName: "chevron.right").font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                                }
                                .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
                                .padding(16).background(Brand.surface, in: .rect(cornerRadius: 18))
                                .overlay(RoundedRectangle(cornerRadius: 18).stroke(Brand.hairline, lineWidth: 1))
                                .contentShape(.rect(cornerRadius: 18))
                            }.buttonStyle(.plain)
                        }
                    }
                    Button("Actualizar ficha") { Task { await model.load() } }
                        .frame(maxWidth: .infinity, minHeight: 44)
                } else {
                    OwnerPanel {
                        Text("Tu negocio, al día").font(.title2.bold()).foregroundStyle(Brand.charcoal)
                            .accessibilityIdentifier("owner-welcome")
                        Text("Actualiza tu ficha, fotos y promociones desde aquí.")
                            .font(.body).foregroundStyle(Brand.secondaryText)
                        if let preview = model.preview {
                            if let cover = preview.coverUrl {
                                RemoteImage(url: cover) { Brand.surfaceMuted }.aspectRatio(4 / 3, contentMode: .fit)
                                    .clipShape(.rect(cornerRadius: 14))
                            }
                            Text(preview.name).font(.headline).foregroundStyle(Brand.charcoal)
                            Text("Este teléfono será el único autorizado para editar la ficha.")
                                .font(.subheadline).foregroundStyle(Brand.secondaryText)
                            Button("Vincular este teléfono") { Task { await model.claim() } }.buttonStyle(OwnerPrimaryButtonStyle())
                            Button("Cancelar") { model.cancelPreview() }.frame(minHeight: 44)
                        } else {
                            if passportAvailable {
                                NavigationLink("Validar Pasaporte VVN") { PassportMerchantView(owner: nil) }
                                    .frame(minHeight: 44)
                            }
                            if model.canScanAccess {
                                Text(model.relinkMessage ?? "Pide al administrador tu QR privado de acceso Pro.")
                                    .font(.subheadline).foregroundStyle(Brand.secondaryText)
                                Button { scanner = true } label: { Label("Escanear QR de acceso", systemImage: "qrcode.viewfinder") }
                                    .buttonStyle(OwnerPrimaryButtonStyle())
                            }
                        }
                    }
                }
            }.padding(16)
        }
        .background(Brand.background)
        .tint(Brand.charcoal)
        .navigationTitle("Mi negocio")
        .toolbar(.hidden, for: .tabBar)
        .disabled(model.busy)
        .task { await model.load() }
        .task { passportAvailable = await PassportMemberAccess.isAvailable() }
        .sheet(isPresented: $scanner) {
            NavigationStack { OwnerScanner { code in scanner = false; Task { await model.scan(code) } }
                .navigationTitle("Escanear acceso").navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { scanner = false } } }
            }
        }
        .sheet(item: $route) { destination in OwnerSectionView(model: model, section: destination.section) }
        .sheet(isPresented: $publicVenue) {
            if let id = model.document?.venue.id { NavigationStack { VenueDetailView(venueId: id).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { publicVenue = false } } }.venueDestinations() } }
        }
        .onChange(of: model.document?.venue.id) { _, newValue in if newValue == nil { route = nil } }
    }
}

private struct OwnerEditTarget: Identifiable {
    let id = UUID()
    let record: OwnerRecord
    let revision: Int64
}
private struct OwnerSectionView: View {
    let model: OwnerModel
    let section: OwnerSection
    @Environment(\.dismiss) private var dismiss
    @State private var editTarget: OwnerEditTarget?
    var body: some View {
        NavigationStack {
            if !section.collection, let document = model.document {
                OwnerEditor(model: model, section: section, record: document.venue, revision: document.revision, onClose: { dismiss() })
            } else {
                List {
                    if let error = model.error { Text(error).foregroundStyle(.red) }
                    Button("Agregar") { editTarget = OwnerEditTarget(record: OwnerForms.shared.defaults(section: section.key), revision: model.document?.revision ?? 0) }
                        .disabled(model.busy || section.key == "photos" && (model.document?.photos.count ?? 0) >= 10)
                    let records = model.document?.records(section: section.key) ?? []
                    if records.isEmpty { Text("Todavía no has agregado contenido aquí.").foregroundStyle(.secondary) }
                    ForEach(records, id: \.id) { record in
                        Button { editTarget = OwnerEditTarget(record: record, revision: model.document?.revision ?? 0) } label: {
                            VStack(alignment: .leading, spacing: 8) {
                                if section.key == "photos", let url = URL(string: record.text(key: "url")) { AsyncImage(url: url) { image in image.resizable().scaledToFit() } placeholder: { ProgressView() }.frame(maxHeight: 150) }
                                let title = record.text(key: section.key == "promotions" ? "title" : "name")
                                Text(title.isEmpty ? "Fotografía \(record.text(key: "order"))" : title)
                                Text("Editar").font(.caption.weight(.medium)).foregroundStyle(Brand.secondaryText)
                            }.frame(minHeight: 44)
                        }
                    }
                }
                .navigationTitle(section.title)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { dismiss() } } }
                .sheet(item: $editTarget) { target in
                    NavigationStack { OwnerEditor(model: model, section: section, record: target.record, revision: target.revision, onClose: { editTarget = nil }) }
                }
            }
        }
        .tint(Brand.charcoal)
    }
}

/// Manual open/closed switch. The server keeps the change until local midnight when the
/// venue has a schedule; the switch follows the saved document, so a failed save reverts it.
private struct OwnerStatusCard: View {
    let model: OwnerModel
    let document: OwnerDocument
    @State private var saving = false
    var body: some View {
        let status = document.status
        OwnerPanel {
            Toggle(isOn: Binding(get: { status.isOpen }, set: { open in
                guard open != status.isOpen, !saving else { return }
                saving = true
                Task {
                    await model.save(section: OwnerForms.shared.STATUS_SECTION, revision: document.revision,
                                     json: OwnerForms.shared.statusPatch(open: open), itemID: nil, delete: false) {}
                    saving = false
                }
            })) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Estado de tu negocio").font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                    Text(status.title).font(.headline).foregroundStyle(Brand.charcoal)
                }
            }
            .tint(Brand.green)
            .disabled(saving)
            .frame(minHeight: 44)
            .accessibilityIdentifier("owner-status-toggle")
            if saving {
                Label("Guardando…", systemImage: "arrow.triangle.2.circlepath")
                    .font(.subheadline).foregroundStyle(Brand.secondaryText)
            } else {
                Text(status.note).font(.subheadline).foregroundStyle(Brand.secondaryText)
            }
        }
    }
}

private struct OwnerPanel<Content: View>: View {
    @ViewBuilder let content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 12) { content }
            .frame(maxWidth: .infinity, alignment: .leading).padding(20)
            .background(Brand.surface, in: .rect(cornerRadius: 20))
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(Brand.hairline, lineWidth: 1))
    }
}

struct OwnerPrimaryButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.font(.body.weight(.semibold))
            .foregroundStyle(Brand.surface)
            .frame(maxWidth: .infinity, minHeight: 48).padding(.horizontal, 14)
            .background(Brand.charcoal, in: .rect(cornerRadius: 14))
            .opacity(!isEnabled ? 0.45 : configuration.isPressed ? 0.8 : 1)
    }
}
