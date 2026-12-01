import SwiftUI

/// Paleta de Vive Valle Norte, tomada del repo web.
///
/// Los valores claros son idénticos a los de la web. Los oscuros **no existen
/// allá** (el sitio es solo claro): se derivaron aquí subiéndole luminosidad al
/// verde, porque el verde de marca sobre fondo oscuro no alcanza contraste.
///
/// Se declaran como `Color` dinámicos con `UIColor { traits in … }` en vez de
/// con dos constantes separadas, para que cualquier vista responda al cambio de
/// apariencia sin tener que consultar `@Environment(\.colorScheme)`.
enum Brand {

    // ── Valores fijos ────────────────────────────────────────────────────────
    /// Verde de WhatsApp: es marca ajena, no se adapta al tema.
    static let whatsApp = Color(hex: 0x25D366)
    /// Verde de marca en claro. Para superficies que siempre son claras.
    static let greenLight = Color(hex: 0x1A7A1A)
    /// `bg-amber-500` de la web: oklch(76.9% .188 70.08), equivalente sRGB.
    /// Los badges sobre fotografía conservan el mismo color en ambos temas.
    static let offerPill = Color(hex: 0xFE9A00)

    // ── Dinámicos ────────────────────────────────────────────────────────────
    static let background = dynamic(light: 0xF5F2EE, dark: 0x141615)
    static let surface = dynamic(light: 0xFFFFFF, dark: 0x1E211F)
    static let surfaceMuted = dynamic(light: 0xFAF8F5, dark: 0x262A27)
    static let green = dynamic(light: 0x1A7A1A, dark: 0x6FD36F)
    static let greenDeep = dynamic(light: 0x145C14, dark: 0x4FB84F)
    static let greenWash = dynamic(light: 0xECF8EC, dark: 0x1B2A1B)
    static let charcoal = dynamic(light: 0x2D3130, dark: 0xECEAE6)
    static let secondaryText = dynamic(light: 0x6B645B, dark: 0xA8A29A)
    static let hairline = dynamic(light: 0xEDE9E4, dark: 0x343833)
    static let hairlineStrong = dynamic(light: 0xD0CBC5, dark: 0x3F443E)

    // Grises del bloque "Esta ficha apenas empieza".
    static let lockedLabel = dynamic(light: 0x9A938A, dark: 0x8E8880)
    static let lockedIcon = dynamic(light: 0xB9B1A6, dark: 0x6E6A63)

    // Ámbar de la pastilla de vigencia.
    static let amberWash = dynamic(light: 0xFDF4E3, dark: 0x3A2F18)
    static let amberText = dynamic(light: 0x8A6508, dark: 0xF2C75C)

    /// Gris del estado "Cerrado". No es el gris del sistema: es más cálido, para
    /// que no pelee con el beige.
    static let closedChip = dynamic(light: 0x6B7280, dark: 0x4A4F4C)

    private static func dynamic(light: UInt32, dark: UInt32) -> Color {
        Color(UIColor { traits in
            traits.userInterfaceStyle == .dark
                ? UIColor(rgb: dark)
                : UIColor(rgb: light)
        })
    }
}

extension Color {
    init(hex: UInt32) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: 1,
        )
    }
}

extension UIColor {
    convenience init(rgb: UInt32) {
        self.init(
            red: CGFloat((rgb >> 16) & 0xFF) / 255,
            green: CGFloat((rgb >> 8) & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: 1,
        )
    }
}
