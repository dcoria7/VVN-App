import Foundation
import Security

enum DeviceVisitorIdentity {
    private static let legacyKey = "vvn.visitorId"

    static func resolve(environment: String, defaults: UserDefaults = .standard) -> String? {
        let service = Bundle.main.bundleIdentifier ?? "com.clicklocal.vvn"
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: "vvn.visitor.\(environment).v1"
        ]

        let existing = read(query)
        if existing.status == errSecSuccess {
            if existing.id != nil { defaults.removeObject(forKey: legacyKey) }
            return existing.id
        }
        // Un fallo temporal del Keychain no debe convertirse en otro visitante.
        guard existing.status == errSecItemNotFound else { return nil }

        let visitor = defaults.string(forKey: legacyKey)
            .flatMap { UUID(uuidString: $0) } ?? UUID()
        let id = visitor.uuidString.lowercased()
        var item = query
        item[kSecValueData as String] = Data(id.utf8)
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly

        let saved: String?
        switch SecItemAdd(item as CFDictionary, nil) {
        case errSecSuccess:
            saved = id
        case errSecDuplicateItem:
            // Dos primeras peticiones pueden leer antes de que se inserte el UUID.
            saved = read(query).id
        default:
            saved = nil
        }
        if saved != nil { defaults.removeObject(forKey: legacyKey) }
        return saved
    }

    private static func read(_ query: [String: Any]) -> (status: OSStatus, id: String?) {
        var lookup = query
        lookup[kSecReturnData as String] = true
        lookup[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        let status = SecItemCopyMatching(lookup as CFDictionary, &result)
        let id = (result as? Data)
            .flatMap { String(data: $0, encoding: .utf8) }
            .flatMap { UUID(uuidString: $0)?.uuidString.lowercased() }
        return (status, id)
    }
}
