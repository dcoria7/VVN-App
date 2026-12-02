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

                Section {
                    Button { ownerPresented = true } label: {
                        HStack { Label("Mi negocio", systemImage: "storefront"); Spacer(); Image(systemName: "chevron.right").foregroundStyle(.secondary) }
                    }.foregroundStyle(Brand.charcoal).accessibilityIdentifier("owner-entry")
                }

                Section {
                    webRow("Preguntas frecuentes", symbol: "questionmark.circle", url: model.state.questionsUrl)
                    webRow("Aviso de privacidad", symbol: "lock", url: model.state.privacyUrl)
                    webRow("Contacto", symbol: "envelope", url: model.state.contactUrl, subtitle: model.state.contactEmail)
                    if let whatsapp = model.state.whatsappUrl {
                        webRow("WhatsApp", symbol: "message", url: whatsapp)
                    }
                } header: {
                    Text("Ayuda")
                } footer: {
                    if let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String {
                        Text("Versión \(version)")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity)
                    }
                }
            }
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { VvnLogoToolbar() }
            .navigationDestination(isPresented: $ownerPresented) { OwnerView() }
            .sheet(item: $link) { SafariView(url: $0.url) }
            .task { await model.observe() }
        }
    }

    private func webRow(_ title: String, symbol: String, url: String, subtitle: String? = nil) -> some View {
        Button { link = SafariLink(url) } label: {
            HStack {
                Label {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title)
                        if let subtitle {
                            Text(subtitle).font(.footnote).foregroundStyle(Brand.secondaryText)
                        }
                    }
                } icon: {
                    Image(systemName: symbol).foregroundStyle(Brand.green)
                }
                Spacer()
                Image(systemName: "arrow.up.right").font(.footnote).foregroundStyle(Brand.secondaryText)
            }
            .frame(minHeight: minTouchTarget)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
