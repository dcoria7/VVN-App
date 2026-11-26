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

    var body: some View {
        NavigationStack {
            List {
                Section("Fraccionamiento") {
                    if model.state.isLoading {
                        ProgressView("Cargando fraccionamientos")
                    } else if let error = model.state.error {
                        ErrorStateView(error: error) { model.core.reload() }
                    } else if model.state.fraccionamientos.isEmpty {
                        Text("No hay fraccionamientos disponibles.")
                            .foregroundStyle(Brand.secondaryText)
                    } else {
                        ForEach(model.state.fraccionamientos, id: \.id) { zone in
                            let selected = model.state.selectedSlug == zone.slug
                            Button { model.core.selectFraccionamiento(slug: zone.slug) } label: {
                                HStack {
                                    Text(zone.name)
                                    Spacer()
                                    if selected {
                                        Image(systemName: "checkmark").foregroundStyle(Brand.green)
                                    }
                                }
                                .frame(minHeight: minTouchTarget)
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(selected ? .isSelected : [])
                        }
                    }
                }

                Section("Ayuda") {
                    webRow("Preguntas frecuentes", symbol: "questionmark.circle", url: model.state.questionsUrl)
                    webRow("Contacto", symbol: "envelope", url: model.state.contactUrl, subtitle: model.state.contactEmail)
                    if let whatsapp = model.state.whatsappUrl {
                        webRow("WhatsApp", symbol: "message", url: whatsapp)
                    }
                    webRow("Aviso de privacidad", symbol: "lock", url: model.state.privacyUrl)
                }
            }
            .navigationTitle("Más")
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
