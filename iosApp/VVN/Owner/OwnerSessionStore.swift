import Foundation
import Security

struct OwnerCredentials: Codable {
    let token: String
    let device: String
    var pendingPayload: String
}

@MainActor
final class OwnerSessionStore {
    private let service: String
    private var query: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service, kSecAttrAccount as String: "owner"]
    }
    init(namespace: String = "owner", directory: String = "OwnerAccess") {
        service = (Bundle.main.bundleIdentifier ?? "vvn") + "." + namespace + ".v1"
        // Keychain survives uninstall; the unbacked installation marker does not.
        let dir = URL.applicationSupportDirectory.appending(path: directory, directoryHint: .isDirectory)
        let marker = dir.appending(path: "installation")
        if !FileManager.default.fileExists(atPath: marker.path) {
            SecItemDelete(query as CFDictionary)
            do {
                try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
                var values = URLResourceValues(); values.isExcludedFromBackup = true
                var excluded = dir; try excluded.setResourceValues(values)
                try Data(UUID().uuidString.utf8).write(to: marker, options: .atomic)
            } catch { /* A failed marker cannot grant an old installation access. */ }
        }
    }
    func read() -> OwnerCredentials? { try? readPreservingCredential() }
    func readPreservingCredential() throws -> OwnerCredentials? {
        var q = query; q[kSecReturnData as String] = true; q[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        let status = SecItemCopyMatching(q as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess, let data = result as? Data else {
            throw CocoaError(.fileReadUnknown)
        }
        return try JSONDecoder().decode(OwnerCredentials.self, from: data)
    }
    func create(payload: String) throws -> OwnerCredentials {
        func secret() throws -> String {
            var bytes = [UInt8](repeating: 0, count: 32)
            guard SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes) == errSecSuccess else { throw CocoaError(.fileWriteUnknown) }
            return bytes.map { String(format: "%02x", $0) }.joined()
        }
        let value = try OwnerCredentials(token: secret(), device: secret(), pendingPayload: payload)
        try save(value); return value
    }
    func save(_ value: OwnerCredentials) throws {
        let data = try JSONEncoder().encode(value)
        let status = SecItemUpdate(query as CFDictionary, [kSecValueData as String: data] as CFDictionary)
        if status == errSecItemNotFound {
            var q = query
            q[kSecValueData as String] = data
            q[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
            guard SecItemAdd(q as CFDictionary, nil) == errSecSuccess else { throw CocoaError(.fileWriteUnknown) }
        } else if status != errSecSuccess { throw CocoaError(.fileWriteUnknown) }
    }
    func clear() { SecItemDelete(query as CFDictionary) }
}
