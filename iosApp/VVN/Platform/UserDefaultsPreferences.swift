import Foundation
import VvnKit

/// El fraccionamiento elegido, persistido en `UserDefaults`.
///
/// En la web el selector es un control que navega; aquí es preferencia, porque
/// un vecino vive en un solo coto y no debería re-elegirlo cada vez que abre.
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
