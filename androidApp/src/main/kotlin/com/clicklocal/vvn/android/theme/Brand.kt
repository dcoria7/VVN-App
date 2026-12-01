package com.clicklocal.vvn.android.theme

import androidx.compose.ui.graphics.Color

/**
 * Paleta de Vive Valle Norte, tomada tal cual del repo web.
 *
 * Los valores claros son los de la web (`#f5f2ee` de fondo, `#1a7a1a` de marca).
 * Los oscuros **no existen en la web**, que es solo clara: se derivaron aquí
 * manteniendo el verde como acento y subiéndole luminosidad para que conserve
 * contraste sobre fondo oscuro. El verde de marca a 4.5:1 sobre negro no alcanza,
 * así que en oscuro se usa [GreenOnDark].
 */
object Brand {
    // ── Claro: idéntico a la web ──────────────────────────────────────────────
    val Beige = Color(0xFFF5F2EE)          // fondo de la app
    val Green = Color(0xFF1A7A1A)          // verde de marca
    // bg-amber-500 web: oklch(76.9% .188 70.08), equivalente sRGB; fijo en ambos temas.
    val OfferPill = Color(0xFFFE9A00)
    val GreenDark = Color(0xFF145C14)      // hover / presionado
    val GreenLight = Color(0xFFD1F0D1)     // relleno suave
    val GreenWash = Color(0xFFECF8EC)      // fondo de botones secundarios
    val Charcoal = Color(0xFF2D3130)       // texto principal
    val HairlineSoft = Color(0xFFEDE9E4)   // separadores
    val HairlineStrong = Color(0xFFD0CBC5) // bordes de chips
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFFAF8F5)

    /** Verde de WhatsApp. Es el color de la marca ajena: no se adapta al tema. */
    val WhatsApp = Color(0xFF25D366)

    // Grises del bloque "Esta ficha apenas empieza".
    val LockedText = Color(0xFF6B645B)
    val LockedLabel = Color(0xFF9A938A)
    val LockedIcon = Color(0xFFB9B1A6)
    val LockedLock = Color(0xFFCAC2B7)

    // Ámbar de la pastilla de vigencia.
    val AmberWash = Color(0xFFFDF4E3)
    val AmberText = Color(0xFF8A6508)

    // ── Oscuro: derivado, no copiado ─────────────────────────────────────────
    val BeigeDark = Color(0xFF141615)
    val GreenOnDark = Color(0xFF6FD36F)
    val GreenWashDark = Color(0xFF1B2A1B)
    val SurfaceDark = Color(0xFF1E211F)
    val SurfaceMutedDark = Color(0xFF262A27)
    val HairlineDark = Color(0xFF343833)
    val TextOnDark = Color(0xFFECEAE6)
    val LockedTextDark = Color(0xFFA8A29A)
    val AmberWashDark = Color(0xFF3A2F18)
    val AmberTextDark = Color(0xFFF2C75C)
}
