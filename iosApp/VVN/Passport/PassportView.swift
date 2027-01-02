import SwiftUI
@preconcurrency import VvnKit

@MainActor
enum PassportMemberAccess {
    private static let environment = Bundle.main.object(forInfoDictionaryKey: "VVNEnvironment") as? String ?? ""
    private static let store = OwnerSessionStore(namespace: "passport.member." + environment, directory: "PassportMember/" + environment)
    static func credential() throws -> String {
        if let current = try store.readPreservingCredential() { return current.token }
        return try store.create(payload: "").token
    }
    /// Reads the credential without creating a Passport for someone who has not used it.
    static func existingCredential() -> String? { store.read()?.token }
    static func isAvailable() async -> Bool {
        guard let api = AppContainer.shared.api else { return false }
        return (try? await api.passportMember(operation: "catalog", credential: credential(),
                                              kind: nil, challengeId: nil, payload: nil)) != nil
    }
}

enum PassportDestination: Hashable {
    /// Un pasaporte por su id, general o de un negocio.
    case challenge(String)
    case businesses
}

/// La primera ruta general de la API (premio listo o mayor avance) va en grande y
/// las demás en filas compactas, seguidas del acceso a los pasaportes de negocios.
struct PassportDiscoverCard: View {
    @State private var featured: PassportChallenge?
    @State private var others: [PassportChallenge] = []
    @State private var available = false

    var body: some View {
        Group {
            if available {
                VStack(alignment: .leading, spacing: 10) {
                    if let featured { PassportCoverCard(challenge: featured) }
                    ForEach(others, id: \.id) { challenge in
                        NavigationLink(value: PassportDestination.challenge(challenge.id)) {
                            PassportCompactRow(challenge: challenge)
                        }
                        .buttonStyle(.plain)
                        .accessibilityHint("Abre el pasaporte")
                        .accessibilityIdentifier("passport-general-row")
                    }
                    NavigationLink(value: PassportDestination.businesses) {
                        PassportBusinessesEntry()
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("passport-businesses-entry")
                }.padding(.horizontal, 16)
            } else {
                Color.clear.frame(height: 0).accessibilityHidden(true)
            }
        }.task {
            guard let api = AppContainer.shared.api else { return }
            do {
                let data = try await api.passportMember(operation: "catalog", credential: PassportMemberAccess.credential(), kind: nil, challengeId: nil, payload: nil)
                let generals = data?.challenges.filter { $0.venueId == nil } ?? []
                featured = generals.first
                others = Array(generals.dropFirst())
                available = data?.challenges.isEmpty == false
            } catch { }
        }
    }
}

/// Pasaportes ligados a la ficha de un negocio: la portada de su reto propio
/// (`venue_id` igual al negocio) y, si participa en la ruta general, un aviso que
/// abre ese pasaporte. Sin ninguno de los dos no ocupa espacio.
struct PassportBusinessLink: View {
    let venueID: String
    @State private var own: PassportChallenge?
    @State private var general: PassportChallenge?

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let own {
                PassportCoverCard(challenge: own)
                    .accessibilityIdentifier("venue-passport-card")
            }
            if let general, let venue = general.venues.first(where: { $0.id == venueID }) {
                PassportGeneralNotice(challenge: general, venue: venue)
            }
        }
        .padding(.top, own == nil && general == nil ? 0 : 4)
        .padding(.bottom, own == nil && general == nil ? 0 : 12)
        .task(id: venueID) { await load() }
    }

    private func load() async {
        guard let api = AppContainer.shared.api else { return }
        do {
            let data = try await api.passportCatalog(credential: PassportMemberAccess.credential(), challengeId: nil, venueId: venueID)
            let challenges = data?.challenges ?? []
            own = challenges.first { $0.venueId == venueID }
            general = challenges.first { $0.venueId == nil && $0.venues.contains { $0.id == venueID } }
        } catch { }
    }
}

/// Tarjeta compacta de la ruta general en la ficha de un negocio participante:
/// el sello que se gana aquí, el avance y el premio de la ruta.
private struct PassportGeneralNotice: View {
    let challenge: PassportChallenge
    let venue: PassportVenue
    @ScaledMetric(relativeTo: .caption) private var stampSize = 68.0

    var body: some View {
        PassportPaper(compact: true) {
            PassportHeading(title: "PASAPORTE · \(challenge.title.uppercased())")
            HStack(alignment: .center, spacing: 14) {
                PassportStampFace(venue: venue, compact: true)
                    .frame(width: stampSize, height: stampSize)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text(venue.stamped ? "Ya tienes el sello de este negocio" : "Tu compra aquí suma un sello")
                        .font(.headline)
                    Text("\(challenge.progressLabel) · Premio: \(challenge.reward)")
                        .font(.subheadline).foregroundStyle(Brand.secondaryText)
                }.frame(maxWidth: .infinity, alignment: .leading)
            }
            NavigationLink(value: PassportDestination.challenge(challenge.id)) {
                HStack(spacing: 8) {
                    Text("Ver pasaporte").font(.subheadline.bold())
                    Image(systemName: "chevron.right").font(.caption.bold()).accessibilityHidden(true)
                }.frame(maxWidth: .infinity, minHeight: 44, alignment: .trailing)
            }.buttonStyle(.plain)
        }
        .accessibilityIdentifier("venue-passport-general")
    }
}

struct PassportView: View {
    let destination: PassportDestination
    @State private var challenges: [PassportChallenge] = []
    @State private var loading = true
    @State private var error: String?
    @State private var qr: PassportQR?
    @State private var issuing = false
    @State private var result: String?

    private var challenge: PassportChallenge? {
        switch destination {
        case .challenge(let id): challenges.first { $0.id == id }
        case .businesses: nil
        }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if let result { Text(result).font(.headline).accessibilityAddTraits(.updatesFrequently) }
                if let error {
                    Text(error).foregroundStyle(.red)
                    Button("Reintentar") { Task { await load() } }.frame(minHeight: 44)
                }
                if let challenge {
                    PassportPaper {
                        PassportHeading()
                        Text(challenge.title).font(.largeTitle.bold())
                            .frame(maxWidth: .infinity)
                            .multilineTextAlignment(.center)
                            .accessibilityAddTraits(.isHeader)
                        PassportProgress(challenge: challenge)
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Cómo completar tu pasaporte").font(.title3.bold())
                                .accessibilityAddTraits(.isHeader)
                            Text(challenge.venueId == nil
                                 ? "Compra en \(challenge.target) negocios distintos y muestra tu QR en caja para recibir un sello."
                                 : "Completa \(challenge.target) compras y muestra tu QR en caja para recibir tus sellos.")
                            Text("Compra elegible en cada negocio").font(.headline.bold())
                            Text(challenge.condition).foregroundStyle(.secondary)
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Brand.charcoal.opacity(0.035), in: .rect(cornerRadius: 12))
                        .overlay { RoundedRectangle(cornerRadius: 12).stroke(Brand.secondaryText.opacity(0.22), lineWidth: 0.6) }
                        if challenge.venueId == nil {
                            PassportSectionHeading(title: "Tus sellos")
                            PassportStamps(challenge: challenge, linksToVenues: true)
                        }
                        Divider().padding(.top, 4)
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Tu premio").font(.title3.bold())
                            Text(challenge.reward).font(.title2.bold())
                            Text("Canje en \(challenge.rewardVenue)")
                            Text("Hasta el \(passportDate(challenge.endsOn))")
                        }.padding(14).frame(maxWidth: .infinity, alignment: .leading)
                            .background(Brand.charcoal.opacity(0.035), in: .rect(cornerRadius: 12))
                            .overlay { RoundedRectangle(cornerRadius: 12).stroke(Brand.secondaryText.opacity(0.22), lineWidth: 0.6) }
                        if challenge.redeemed {
                            Label("Beneficio canjeado", systemImage: "checkmark.seal.fill")
                                .foregroundStyle(Brand.green)
                        }
                        Text("Tu progreso se guarda en este teléfono.")
                            .font(.footnote).italic().foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity).multilineTextAlignment(.center)
                    }
                } else if destination == .businesses {
                    LazyVStack(spacing: 10) {
                        ForEach(challenges.filter { $0.venueId != nil }, id: \.id) { item in
                            PassportCoverCard(challenge: item)
                        }
                    }
                }
                if loading {
                    ProgressView("Cargando pasaportes")
                        .frame(maxWidth: .infinity, minHeight: 120, alignment: .center)
                }
                if !loading && error == nil && challenge == nil &&
                    (destination != .businesses || !challenges.contains { $0.venueId != nil }) {
                    Text("Por el momento no hay retos disponibles.")
                }
            }.frame(maxWidth: .infinity, alignment: .leading).padding(16)
        }
        .background(Brand.background)
        .navigationTitle(destination == .businesses ? "Pasaportes de negocios" : "Pasaporte VVN")
        .navigationBarTitleDisplayMode(.inline)
        .safeAreaInset(edge: .bottom) {
            if let challenge, !challenge.redeemed {
                let redeem = Int(challenge.progress) >= Int(challenge.target)
                Button {
                    Task { qr = await issue(kind: redeem ? "redeem" : "purchase", challengeID: challenge.id) }
                } label: {
                    Text(redeem ? "Canjear beneficio" : "Mostrar mi QR")
                        .font(.headline).frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.borderedProminent).controlSize(.large)
                .disabled(issuing).padding(10).frame(maxWidth: .infinity)
                .background(Brand.background)
            }
        }
        .task { await load() }
        .refreshable { await load() }
        .sheet(item: $qr) { code in
            PassportQRView(code: code, regenerate: {
                await issue(kind: code.kind, challengeID: code.challengeID)
            }, confirmed: { response in
                result = code.kind == "redeem" ? "Beneficio canjeado" :
                    response.entries.map { entry in
                        if let progress = entry.progress { return "\(entry.title) · \(progress) sellos" }
                        return entry.title
                    }.joined(separator: "\n")
                qr = nil
                await load()
            })
        }
    }

    private func load() async {
        loading = true; error = nil
        defer { loading = false }
        do {
            let challengeID: String? = if case .challenge(let id) = destination { id } else { nil }
            challenges = try await AppContainer.shared.api?.passportCatalog(credential: PassportMemberAccess.credential(), challengeId: challengeID, venueId: nil)?.challenges ?? []
        } catch is CancellationError { } catch { self.error = passportError(error) }
    }

    private func issue(kind: String, challengeID: String) async -> PassportQR? {
        guard !issuing else { return nil }
        issuing = true; error = nil
        defer { issuing = false }
        do {
            guard let response = try await AppContainer.shared.api?.passportMember(operation: "issue", credential: PassportMemberAccess.credential(), kind: kind, challengeId: challengeID, payload: nil),
                  let payload = response.payload, let image = response.image,
                  let data = Data(base64Encoded: image), let bitmap = UIImage(data: data) else {
                self.error = "No se pudo generar el código."
                return nil
            }
            return PassportQR(id: payload, kind: kind, challengeID: challengeID, image: bitmap,
                            reward: challenge?.reward, rewardVenue: challenge?.rewardVenue, expiresAt: Date().addingTimeInterval(Double(response.expiresIn)))
        } catch is CancellationError { } catch { self.error = passportError(error) }
        return nil
    }
}

private struct PassportHeading: View {
    var title = "PASAPORTE"
    var body: some View {
        HStack(spacing: 12) {
            Rectangle().frame(height: 1).opacity(0.4)
            Text(title).font(.caption.weight(.semibold)).tracking(2)
                .fixedSize()
            Rectangle().frame(height: 1).opacity(0.4)
        }.foregroundStyle(Brand.secondaryText)
    }
}

private struct PassportSectionHeading: View {
    let title: String
    var body: some View {
        HStack(spacing: 12) {
            Rectangle().frame(height: 1).foregroundStyle(Brand.hairlineStrong)
            Text(title).font(.title2.bold()).multilineTextAlignment(.center).layoutPriority(1)
            Rectangle().frame(height: 1).foregroundStyle(Brand.hairlineStrong)
        }.accessibilityAddTraits(.isHeader)
    }
}

/// Portada compacta de la libreta. Descubre la usa para la ruta general principal y
/// la lista de negocios para cada reto; «Ver pasaporte» abre ese mismo pasaporte.
private struct PassportCoverCard: View {
    let challenge: PassportChallenge
    @Environment(\.dynamicTypeSize) private var typeSize

    private var summary: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(challenge.title).font(.title.bold())
            if challenge.venueId != nil {
                Text(challenge.rewardVenue).font(.subheadline).foregroundStyle(Brand.secondaryText)
            }
            Text(challenge.reward).font(.subheadline.bold())
            PassportProgress(challenge: challenge, compact: true)
        }.frame(maxWidth: .infinity, alignment: .leading)
    }

    private var openLabel: some View {
        HStack(spacing: 8) {
            Text("Ver pasaporte").font(.subheadline.bold())
            Image(systemName: "chevron.right").font(.caption.bold()).accessibilityHidden(true)
        }.frame(maxWidth: .infinity, minHeight: 44, alignment: .trailing)
    }

    var body: some View {
        PassportPaper(compact: true) {
            PassportHeading()
            if typeSize.isAccessibilitySize {
                summary
                PassportStampStrip(challenge: challenge)
            } else {
                HStack(alignment: .center, spacing: 12) {
                    summary
                    PassportStampStrip(challenge: challenge).frame(maxWidth: .infinity)
                }
            }
            NavigationLink(value: PassportDestination.challenge(challenge.id)) { openLabel }.buttonStyle(.plain)
        }
    }
}

/// Fila de una ruta general secundaria en Descubre: nombre, premio y avance.
private struct PassportCompactRow: View {
    let challenge: PassportChallenge
    @Environment(\.dynamicTypeSize) private var typeSize

    private var summary: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(challenge.title).font(.headline)
            Text(challenge.reward).font(.subheadline).foregroundStyle(Brand.secondaryText)
        }
        .multilineTextAlignment(.leading)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    var body: some View {
        PassportPaper(compact: true, decorated: false) {
            HStack(spacing: 12) {
                if typeSize.isAccessibilitySize {
                    VStack(alignment: .leading, spacing: 6) {
                        summary
                        PassportCompactProgress(challenge: challenge)
                    }
                } else {
                    summary
                    PassportCompactProgress(challenge: challenge)
                }
                Image(systemName: "chevron.right").font(.subheadline.bold()).accessibilityHidden(true)
            }
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
        }
        .contentShape(RoundedRectangle(cornerRadius: 14))
        .accessibilityElement(children: .combine)
    }
}

/// Un círculo por sello, lleno si ya se consiguió. «Canjeado» evita que una ruta
/// terminada parezca tener un premio pendiente.
private struct PassportCompactProgress: View {
    let challenge: PassportChallenge
    @ScaledMetric(relativeTo: .subheadline) private var dotSize = 12.0

    var body: some View {
        if challenge.redeemed {
            Text("Canjeado").font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
        } else if challenge.showsProgressDots {
            HStack(spacing: 5) {
                ForEach(0..<Int(challenge.target), id: \.self) { index in
                    let stamped = index < Int(challenge.progress)
                    Circle().fill(stamped ? Brand.green : .clear)
                        .overlay { Circle().strokeBorder(stamped ? Brand.green : Brand.secondaryText, lineWidth: 1.5) }
                        .frame(width: dotSize, height: dotSize)
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(challenge.progressLabel)
        } else {
            Text(challenge.progressLabel).font(.caption.weight(.semibold)).foregroundStyle(Brand.green)
        }
    }
}

private struct PassportBusinessesEntry: View {
    var body: some View {
        PassportPaper(compact: true, decorated: false) {
            HStack(spacing: 12) {
                Text("Pasaportes de negocios").font(.subheadline.bold())
                Spacer(minLength: 4)
                Image(systemName: "chevron.right").font(.subheadline.bold())
                    .accessibilityHidden(true)
            }
            .frame(maxWidth: .infinity, minHeight: 24, alignment: .leading)
        }
        .contentShape(RoundedRectangle(cornerRadius: 14))
        .accessibilityElement(children: .combine)
    }
}

private struct PassportPaper<Content: View>: View {
    @Environment(\.colorScheme) private var colorScheme
    var compact = false
    var decorated = true
    @ViewBuilder let content: Content
    private var dark: Bool { colorScheme == .dark }
    private var paper: Color { dark ? Color(hex: 0x292A26) : Color(hex: 0xF8F1DF) }
    private var edge: Color { dark ? Color(hex: 0x20221F) : Color(hex: 0xE8DCC0) }

    var body: some View {
        VStack(alignment: .leading, spacing: compact ? 6 : 18) { content }
            .foregroundStyle(Brand.charcoal)
            .padding(.horizontal, 22).padding(.vertical, compact ? 12 : 24)
            .background {
                ZStack {
                    if decorated {
                        RoundedRectangle(cornerRadius: 19)
                            .fill(LinearGradient(colors: [Brand.greenLight, Color(hex: 0x145C14)],
                                                 startPoint: .topLeading, endPoint: .bottomTrailing))
                            .padding(.top, -5).padding(.horizontal, -3).padding(.bottom, -7)
                        RoundedRectangle(cornerRadius: 15).fill(edge).offset(x: 1, y: 3)
                    }
                    RoundedRectangle(cornerRadius: 14)
                        .fill(LinearGradient(stops: [
                            .init(color: edge, location: 0),
                            .init(color: paper, location: 0.07),
                            .init(color: paper, location: 0.85),
                            .init(color: edge, location: 1)
                        ], startPoint: .topLeading, endPoint: .bottomTrailing))
                    Canvas { context, size in
                        var grain = Path()
                        for index in 0..<650 {
                            let x = CGFloat((index * 73 + 19) % 997) / 997 * size.width
                            let y = CGFloat((index * 157 + 41) % 991) / 991 * size.height
                            grain.addEllipse(in: CGRect(x: x, y: y, width: index % 3 == 0 ? 1.2 : 0.6, height: 0.6))
                        }
                        context.fill(grain, with: .color((dark ? Color.white : Color.brown).opacity(dark ? 0.035 : 0.065)))
                    }.clipShape(RoundedRectangle(cornerRadius: 14))
                }
            }
            .overlay {
                if decorated {
                    RoundedRectangle(cornerRadius: 10).stroke(Brand.secondaryText.opacity(0.22), lineWidth: 0.6)
                        .padding(5).allowsHitTesting(false)
                }
            }
            .compositingGroup()
            .shadow(color: .black.opacity(dark ? 0.22 : 0.12), radius: 6, x: 0, y: 4)
            .padding(.horizontal, decorated ? 3 : 0).padding(.top, decorated ? 5 : 0).padding(.bottom, decorated ? 9 : 0)
    }
}

private struct PassportStampStrip: View {
    let challenge: PassportChallenge
    @ScaledMetric(relativeTo: .caption) private var stampSize = 68.0

    var body: some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: 10) {
                ForEach(challenge.coverStamps, id: \.id) { venue in
                    PassportStampFace(venue: venue, compact: true)
                        .frame(width: stampSize, height: stampSize)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel(venue.name)
                        .accessibilityValue(venue.stamped ? "Sello conseguido" : "Sin sello")
                }
            }.padding(.vertical, 2)
        }
        .scrollIndicators(.hidden)
        .frame(height: stampSize + 4)
    }
}

private struct PassportStamps: View {
    let challenge: PassportChallenge
    var linksToVenues = false
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: typeSize.isAccessibilitySize ? 1 : 3), spacing: 16) {
            ForEach(challenge.venues, id: \.id) { venue in
                if linksToVenues {
                    NavigationLink(value: VenueRoute(id: venue.id)) { PassportStampFace(venue: venue) }
                        .buttonStyle(.plain)
                        .accessibilityLabel(venue.name)
                        .accessibilityValue(venue.stamped ? "Sello conseguido" : "Sin sello")
                        .accessibilityHint("Abre la ficha del negocio")
                } else {
                    PassportStampFace(venue: venue).accessibilityHidden(true)
                }
            }
        }
    }
}

private struct PassportStampFace: View {
    let venue: PassportVenue
    var compact = false

    var body: some View {
        VStack(spacing: 4) {
            if venue.stamped { Image(systemName: "checkmark.seal.fill").accessibilityHidden(true) }
            Text(venue.name).font((compact ? Font.caption2 : Font.caption).weight(.semibold))
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
        }
        .padding(compact ? 2 : 10)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .aspectRatio(1, contentMode: .fit)
        .background { Circle().fill(venue.stamped ? Brand.green.opacity(0.12) : .clear) }
        .overlay {
            Circle().strokeBorder(venue.stamped ? Brand.green : Brand.secondaryText.opacity(0.55),
                                  style: StrokeStyle(lineWidth: 1.5, dash: venue.stamped ? [] : [5, 4]))
        }
        .foregroundStyle(venue.stamped ? Brand.green : Brand.charcoal)
    }
}

private func passportDate(_ raw: String) -> String {
    let input = DateFormatter()
    input.locale = Locale(identifier: "en_US_POSIX")
    input.timeZone = TimeZone(secondsFromGMT: 0)
    input.dateFormat = "yyyy-MM-dd"
    guard let date = input.date(from: raw) else { return raw }
    let output = DateFormatter()
    output.locale = Locale(identifier: "es_MX")
    output.timeZone = input.timeZone
    output.setLocalizedDateFormatFromTemplate("d MMM yyyy")
    return output.string(from: date)
}

private struct PassportProgress: View {
    let challenge: PassportChallenge
    var compact = false

    var body: some View {
        Text(challenge.progressLabel)
            .font((compact ? Font.caption : Font.subheadline).weight(.semibold))
            .foregroundStyle(.white)
            .padding(.horizontal, compact ? 10 : 18).padding(.vertical, compact ? 4 : 7)
            .background(Brand.greenLight, in: .capsule)
            .frame(maxWidth: .infinity, alignment: compact ? .leading : .center)
    }
}

private struct PassportQR: Identifiable {
    let id: String
    let kind: String
    let challengeID: String
    let image: UIImage
    let reward: String?
    let rewardVenue: String?
    let expiresAt: Date
}

private struct PassportQRView: View {
    @Environment(\.dismiss) private var dismiss
    @State var code: PassportQR
    let regenerate: @MainActor () async -> PassportQR?
    let confirmed: @MainActor (PassportResponse) async -> Void
    @State private var expired = false
    @State private var error: String?
    @State private var regenerating = false
    @State private var checkingResult = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    if !expired {
                        Image(uiImage: code.image).interpolation(.none).resizable().scaledToFit()
                            .frame(maxWidth: 260).accessibilityLabel("Código QR")
                        if code.kind == "redeem", let reward = code.reward, let venue = code.rewardVenue {
                            Text(reward).font(.headline)
                            Text("Canje en \(venue)")
                        }
                        Text("Muestra este código en caja.")
                        Text(code.expiresAt, style: .timer).monospacedDigit().accessibilityHidden(true)
                    } else {
                        Text("El código venció.")
                        Button("Generar otro código") {
                            Task {
                                regenerating = true
                                defer { regenerating = false }
                                if let next = await regenerate() { code = next; expired = false; error = nil }
                                else { error = "No se pudo generar otro código. Intenta de nuevo." }
                            }
                        }.buttonStyle(.borderedProminent).disabled(regenerating || checkingResult)
                    }
                    if let error { Text(error).foregroundStyle(.secondary) }
                }.frame(maxWidth: .infinity).padding(20)
            }
            .navigationTitle(code.kind == "purchase" ? "QR de compra" : "Canjear beneficio")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { dismiss() } } }
        }
        .task(id: code.id) {
            guard let api = AppContainer.shared.api else { return }
            repeat {
                do {
                    let response = try await api.passportMember(operation: "status", credential: PassportMemberAccess.credential(), kind: nil, challengeId: nil, payload: code.id)
                    if let response, response.status == "confirmed" { await confirmed(response); dismiss(); return }
                    expired = response?.status == "expired" || Date() >= code.expiresAt
                    checkingResult = false
                    error = nil
                } catch is CancellationError { return } catch {
                    checkingResult = true
                    expired = Date() >= code.expiresAt
                    self.error = "Esperando conexión para comprobar el resultado."
                }
                if expired && !checkingResult { return }
                do { try await Task.sleep(for: .seconds(expired ? 10 : 5)) } catch { return }
            } while !Task.isCancelled
        }
    }
}

@MainActor
func passportError(_ error: Error) -> String {
    let api = (error as NSError).userInfo["KotlinException"] as? VvnApiException
    return api?.detail ?? "No se pudo completar la operación. Intenta de nuevo."
}

/// An offline illustration; these sample stamps never represent member progress.
struct PassportOnboardingIllustration: View {
    var body: some View {
        PassportPaper {
            VStack(spacing: 24) {
                Text("PASAPORTE VVN").font(.title2.bold())
                HStack(spacing: 10) {
                    ForEach(0..<3) { _ in
                        Circle()
                            .strokeBorder(Brand.green, style: StrokeStyle(lineWidth: 2.5, dash: [4, 3]))
                            .aspectRatio(1, contentMode: .fit)
                            .frame(maxWidth: .infinity)
                            .overlay { Text("VVN").font(.headline.bold()).foregroundStyle(Brand.green) }
                    }
                }.frame(maxWidth: .infinity)
                Text("En negocios participantes").font(.subheadline)
            }.frame(maxWidth: .infinity)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Pasaporte VVN. Ilustración de una libreta de sellos.")
    }
}
