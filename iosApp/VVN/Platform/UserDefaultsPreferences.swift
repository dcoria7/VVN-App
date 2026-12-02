import Foundation
import VvnKit

/// Persist the selected neighborhood in `UserDefaults`.
///
/// The web selector navigates. The app remembers the selected neighborhood so residents can
/// keep their choice between launches.
final class UserDefaultsPreferences: NSObject, VvnPreferences {
    private let defaults: UserDefaults
    private let key = "vvn.fraccionamientoSlug"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    var fraccionamientoSlug: String? {
        get { defaults.string(forKey: key) }
        set { defaults.set(newValue, forKey: key) }
    }

    var firstIncomingLink: String? {
        get { defaults.string(forKey: "vvn.firstIncomingLink") }
        set { defaults.set(newValue, forKey: "vvn.firstIncomingLink") }
    }
    var latestIncomingLink: String? {
        get { defaults.string(forKey: "vvn.latestIncomingLink") }
        set { defaults.set(newValue, forKey: "vvn.latestIncomingLink") }
    }
}
