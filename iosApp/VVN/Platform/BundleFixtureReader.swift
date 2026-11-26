import Foundation
import VvnKit

/// Lee los fixtures de `Fixtures/` dentro del bundle.
///
/// Pesan ~520 KB, así que viajan como recursos de la app y no como constantes
/// de Kotlin. Desaparece junto con `FakeVvnDataSource` cuando la API esté
/// conectada.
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
