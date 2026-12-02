package com.clicklocal.vvn.android.theme

import androidx.compose.ui.graphics.Color

/**
 * Vive Valle Norte palette. Light colors match the website, including background `#f5f2ee`
 * and brand green `#1a7a1a`. The dark palette uses a lighter [GreenOnDark] accent to
 * achieve adequate contrast.
 */
object Brand {
    // ── Light palette from the website ────────────────────────────────────────
    val Beige = Color(0xFFF5F2EE)          // App background
    val Green = Color(0xFF1A7A1A)          // Brand green
    // sRGB equivalent of the web's bg-amber-500, oklch(76.9% .188 70.08). Fixed across
    // themes.
    val OfferPill = Color(0xFFFE9A00)
    val GreenDark = Color(0xFF145C14)      // Hover or pressed
    val GreenLight = Color(0xFFD1F0D1)     // Subtle fill
    val GreenWash = Color(0xFFECF8EC)      // Secondary button background
    val Charcoal = Color(0xFF2D3130)       // Primary text
    val HairlineSoft = Color(0xFFEDE9E4)   // Dividers
    val HairlineStrong = Color(0xFFD0CBC5) // Chip borders
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFFAF8F5)

    /** WhatsApp's official green stays the same across themes. */
    val WhatsApp = Color(0xFF25D366)

    // Grays for the "Esta ficha apenas empieza" section.
    val LockedText = Color(0xFF6B645B)
    val LockedLabel = Color(0xFF9A938A)
    val LockedIcon = Color(0xFFB9B1A6)
    val LockedLock = Color(0xFFCAC2B7)

    // Amber for the promotion validity badge.
    val AmberWash = Color(0xFFFDF4E3)
    val AmberText = Color(0xFF8A6508)

    // ── Derived dark palette ─────────────────────────────────────────────────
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
