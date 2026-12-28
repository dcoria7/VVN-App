import Foundation
import VvnKit

@MainActor
final class AppContainer {
    static let shared = AppContainer()
    let repository: VvnRepository
    let preferences: VvnPreferences
    let api: HttpVvnDataSource?
    let adminWhatsApp: String? = nil
    private let environment: String

    private init() {
        preferences = UserDefaultsPreferences()
        let environment = Bundle.main.object(forInfoDictionaryKey: "VVNEnvironment") as? String ?? ""
        let baseUrl = Bundle.main.object(forInfoDictionaryKey: "VVNAPIBaseURL") as? String ?? ""
        precondition(["staging", "production"].contains(environment), "Falta el ambiente de VVN")
        self.environment = environment
        #if DEBUG
        let fixtures = environment == "staging" && ProcessInfo.processInfo.environment["VVN_USE_FIXTURES"] == "1"
        #else
        let fixtures = false
        #endif
        if fixtures {
            api = nil
            repository = VvnKit.makeRepository(dataSource: VvnKit.makeFixtureDataSource(reader: BundleFixtureReader(), devOverlay: true))
        } else {
            // Kotlin coroutines can request the ID off the main actor.
            let source = VvnKit.makeHttpVvnDataSource(
                baseUrl: baseUrl, environment: environment,
                visitorId: { @Sendable in DeviceVisitorIdentity.resolve(environment: environment) }
            )
            api = source
            repository = VvnKit.makeRepository(dataSource: source)
        }
    }
    func makeExploreViewModel() -> ExploreViewModel {
        VvnKit.makeExploreViewModel(repository: repository, preferences: preferences)
    }
    func makeVenueDetailViewModel() -> VenueDetailViewModel {
        VvnKit.makeVenueDetailViewModel(repository: repository, adminWhatsApp: adminWhatsApp)
    }
    func makePlazaDetailViewModel() -> PlazaDetailViewModel {
        VvnKit.makePlazaDetailViewModel(repository: repository)
    }

    func shareUrl(_ url: String, promotion: Bool = false) -> String {
        VenuePath.shared.attributedShareUrl(url: url, platform: "ios", staging: environment == "staging", promotion: promotion)
    }
}
