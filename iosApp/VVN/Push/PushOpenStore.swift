import Foundation
import Security

/// Separate Keychain item: push receipts never share the owner's credentials or backups.
@MainActor
final class PushOpenStore {
    private var query: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: Bundle.main.bundleIdentifier ?? "vvn",
         kSecAttrAccount as String: "push-open-buffer.v1"]
    }
    func read() -> String {
        var q = query
        q[kSecReturnData as String] = true
        q[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        guard SecItemCopyMatching(q as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data else { return "[]" }
        return String(data: data, encoding: .utf8) ?? "[]"
    }
    func save(_ text: String) {
        let data = Data(text.utf8)
        let status = SecItemUpdate(query as CFDictionary, [kSecValueData as String: data] as CFDictionary)
        if status == errSecItemNotFound {
            var q = query; q[kSecValueData as String] = data
            q[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            SecItemAdd(q as CFDictionary, nil)
        }
    }
    func clear() { SecItemDelete(query as CFDictionary) }
}
