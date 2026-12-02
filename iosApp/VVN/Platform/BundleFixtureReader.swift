import Foundation
import VvnKit

/// Reads fixtures from the bundle's `Fixtures/` directory.
///
/// At approximately 520 KB, fixtures are bundled as app resources. Remove this reader with
/// `FakeVvnDataSource` when API integration is complete.
final class BundleFixtureReader: NSObject, FixtureReader {
    private let bundle: Bundle

    init(bundle: Bundle = .main) {
        self.bundle = bundle
    }

    func read(name: String) -> String? {
        guard let url = bundle.url(forResource: name, withExtension: nil, subdirectory: "Fixtures")
            ?? bundle.url(forResource: name, withExtension: nil)
        else { return nil }
        return try? String(contentsOf: url, encoding: .utf8)
    }
}
