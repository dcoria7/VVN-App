import Observation
import SwiftUI
import VvnKit

@MainActor
@Observable
private final class MoreModel {
    let core: MoreViewModel
    private(set) var state = MoreState(
        isLoading: true, error: nil, fraccionamientos: [], selectedSlug: nil,
        contactEmail: nil, whatsappUrl: nil
    )

    init(container: AppContainer = .shared) {
        core = makeMoreViewModel(repository: container.repository, preferences: container.preferences)
    }

    func observe() async {
        core.onAppear()
        for await update in moreStateFlow(viewModel: core) {
            state = update
        }
    }
}

struct MoreView: View {
    @State private var model = MoreModel()
    @State private var link: SafariLink?
    @State private var ownerPresented = false

    var body: some View {
        NavigationStack {
            List {

                NotificationPreference()

                Section("Para tu negocio") {
                    Button { ownerPresented = true } label: {
                        HStack {
                            Label {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text("Administrar mi negocio").font(.body.weight(.semibold))
                                    Text("Acceso para propietarios con dispositivo vinculado.")
                                        .font(.footnote).foregroundStyle(Brand.secondaryText)
                                }
                            } icon: {
                                Image(systemName: "storefront").foregroundStyle(Brand.secondaryText)
                            }
                            Spacer()
                            Image(systemName: "chevron.right").foregroundStyle(Brand.secondaryText)
                                .accessibilityHidden(true)
                        }.frame(minHeight: minTouchTarget)
                    }.foregroundStyle(Brand.charcoal).accessibilityIdentifier("owner-entry")
                    BusinessWhatsAppButton {
                        Label {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Impulsa tu presencia").font(.body.weight(.semibold))
                                Text("Conoce las opciones para aparecer en VVN.")
                                    .font(.footnote).foregroundStyle(Brand.secondaryText)
                            }
                        } icon: {
                            Image(systemName: "megaphone").foregroundStyle(Brand.secondaryText)
                        }
                        .frame(maxWidth: .infinity, minHeight: minTouchTarget, alignment: .leading)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .foregroundStyle(Brand.charcoal)
                    .accessibilityIdentifier("more-plans")
                }

                Section("Acerca de VVN") {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Vive Valle Norte").font(.headline)
                        Text("Negocios y servicios de Capital Norte y Valle Imperial.")
                            .font(.subheadline).foregroundStyle(Brand.secondaryText)
                        if let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String {
                            Text("Versión \(version)").font(.footnote).foregroundStyle(Brand.secondaryText)
                        }
                    }.padding(.vertical, 5).accessibilityElement(children: .combine)
                    webRow("Abrir el directorio web", symbol: "globe", url: model.state.websiteUrl,
                           subtitle: "vivevallenorte.com", identifier: "more-website")
                }

                Section("Estamos para ayudarte") {
                    webRow("Cómo funciona VVN", symbol: "questionmark.circle", url: model.state.questionsUrl,
                           identifier: "more-questions")
                    webRow("Escríbenos", symbol: "envelope", url: model.state.contactUrl,
                           subtitle: model.state.contactEmail, identifier: "more-contact")
                    if let whatsapp = model.state.whatsappUrl {
                        webRow("Conversemos por WhatsApp", symbol: "message", url: whatsapp,
                               identifier: "more-whatsapp")
                    }
                }

                Section("Información y confianza") {
                    NavigationLink {
                        PrivacySettingsView(privacyUrl: model.state.privacyUrl)
                    } label: {
                        Label("Privacidad y datos", systemImage: "lock")
                            .font(.body.weight(.semibold))
                            .frame(minHeight: minTouchTarget)
                    }
                    .foregroundStyle(Brand.charcoal)
                    .accessibilityIdentifier("more-privacy")
                    webRow("Condiciones de uso", symbol: "doc.text", url: model.state.termsUrl,
                           identifier: "more-terms")
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { VvnLogoToolbar() }
            .navigationDestination(isPresented: $ownerPresented) { OwnerView() }
            .sheet(item: $link) { SafariView(url: $0.url) }
            .task { await model.observe() }
        }
    }

    private func webRow(_ title: String, symbol: String, url: String, subtitle: String? = nil, identifier: String) -> some View {
        Button { link = SafariLink(url) } label: {
            HStack {
                Label {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title).font(.body.weight(.semibold))
                        if let subtitle {
                            Text(subtitle).font(.footnote).foregroundStyle(Brand.secondaryText)
                        }
                    }
                } icon: {
                    Image(systemName: symbol).foregroundStyle(Brand.secondaryText)
                }
            }
            .frame(maxWidth: .infinity, minHeight: minTouchTarget, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .foregroundStyle(Brand.charcoal)
        .accessibilityIdentifier(identifier)
    }
}

private struct PrivacySettingsView: View {
    let privacyUrl: String
    @State private var push = PushNotifications.shared
    @State private var link: SafariLink?

    var body: some View {
        List {
            if push.available {
                Section {
                    Toggle("Medir aperturas de notificaciones", isOn: Binding(
                        get: { push.measurementEnabled },
                        set: { push.setMeasurement($0) }
                    ))
                    .toggleStyle(.switch)
                    .disabled(!push.optedIn || push.permissionDenied)
                    .accessibilityIdentifier("privacy-push-opens")
                } header: {
                    Text("Medición de uso")
                } footer: {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Permite saber qué notificaciones abres. Comparte una referencia de instalación, iOS y la versión de VVN, sin tu nombre ni ubicación.")
                        Text("Es opcional. Puedes desactivarlo sin dejar de recibir notificaciones. Al hacerlo, se eliminan las aperturas pendientes de envío; las ya enviadas se conservan.")
                        if !push.optedIn || push.permissionDenied {
                            Text("Para habilitarlo, activa las notificaciones en Más y permite recibirlas en los Ajustes de iOS.")
                        }
                    }
                }
            }
            Section {
                Button("Consultar aviso de privacidad") { link = SafariLink(privacyUrl) }
                    .frame(minHeight: minTouchTarget)
                    .accessibilityIdentifier("privacy-notice")
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("Privacidad y datos")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $link) { SafariView(url: $0.url) }
    }
}
