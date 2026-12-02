package com.clicklocal.vvn.android.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * The app uses Vive Valle Norte green for accents instead of wallpaper-derived Material You
 * colors. It uses the system Roboto font to support native rendering and font scaling. The
 * website uses Geist.
 */

private val LightScheme = lightColorScheme(
    primary = Brand.Green,
    onPrimary = Color.White,
    primaryContainer = Brand.GreenLight,
    onPrimaryContainer = Brand.GreenDark,
    secondary = Brand.Charcoal,
    onSecondary = Color.White,
    secondaryContainer = Brand.GreenWash,
    onSecondaryContainer = Brand.GreenDark,
    background = Brand.Beige,
    onBackground = Brand.Charcoal,
    surface = Brand.Surface,
    onSurface = Brand.Charcoal,
    surfaceVariant = Brand.SurfaceMuted,
    onSurfaceVariant = Brand.LockedText,
    outline = Brand.HairlineStrong,
    outlineVariant = Brand.HairlineSoft,
    error = Color(0xFFB3261E),
    onError = Color.White,
    // Material 3 uses the `surfaceContainer*` roles for NavigationBar, SearchBar and chips.
    // Set them to keep the default purple palette out of branded surfaces.
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF9F6),
    surfaceContainer = Color(0xFFF2EEE9),
    surfaceContainerHigh = Color(0xFFEDE9E4),
    surfaceContainerHighest = Color(0xFFE7E2DC),
    surfaceDim = Color(0xFFE4DFD8),
    surfaceBright = Color(0xFFFFFDFB),
    surfaceTint = Brand.Green,
    inverseSurface = Brand.Charcoal,
    inverseOnSurface = Brand.Beige,
    inversePrimary = Brand.GreenOnDark,
)

private val DarkScheme = darkColorScheme(
    primary = Brand.GreenOnDark,
    onPrimary = Color(0xFF07230A),
    primaryContainer = Brand.GreenWashDark,
    onPrimaryContainer = Brand.GreenOnDark,
    secondary = Brand.TextOnDark,
    onSecondary = Brand.BeigeDark,
    secondaryContainer = Brand.GreenWashDark,
    onSecondaryContainer = Brand.GreenOnDark,
    background = Brand.BeigeDark,
    onBackground = Brand.TextOnDark,
    surface = Brand.SurfaceDark,
    onSurface = Brand.TextOnDark,
    surfaceVariant = Brand.SurfaceMutedDark,
    onSurfaceVariant = Brand.LockedTextDark,
    outline = Brand.HairlineDark,
    outlineVariant = Brand.HairlineDark,
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    surfaceContainerLowest = Color(0xFF0E100F),
    surfaceContainerLow = Color(0xFF1A1D1B),
    surfaceContainer = Color(0xFF1E211F),
    surfaceContainerHigh = Color(0xFF282C29),
    surfaceContainerHighest = Color(0xFF333734),
    surfaceDim = Brand.BeigeDark,
    surfaceBright = Color(0xFF3A3E3B),
    surfaceTint = Brand.GreenOnDark,
    inverseSurface = Brand.TextOnDark,
    inverseOnSurface = Brand.BeigeDark,
    inversePrimary = Brand.Green,
)

/**
 * Use `sp` so text follows the system font scale.
 */
private val VvnTypography = Typography().let { base ->
    base.copy(
        headlineSmall = base.headlineSmall.copy(
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Default,
        ),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        // Use `copy` to keep the Material font family and `lineHeight`. A fresh `TextStyle`
        // lost both and let labels overlap with larger text sizes.
        labelSmall = base.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.5.sp,
        ),
    )
}

/** Brand colors outside the Material color scheme. */
data class VvnBrandColors(
    val whatsApp: Color,
    val amberWash: Color,
    val amberText: Color,
    val lockedIcon: Color,
    val lockedLock: Color,
    val lockedLabel: Color,
    val greenWash: Color,
    /**
     * Use this green for text and icons on themed surfaces such as the rating badge.
     * `Brand.Green` reaches only 2.7:1 on [greenWash] in dark mode, below the 4.5:1 AA
     * threshold. Keep `Brand.Green` on surfaces that always stay light, such as a white
     * badge on a photo.
     */
    val greenOnSurface: Color,
)

private val LightBrandColors = VvnBrandColors(
    whatsApp = Brand.WhatsApp,
    amberWash = Brand.AmberWash,
    amberText = Brand.AmberText,
    lockedIcon = Brand.LockedIcon,
    lockedLock = Brand.LockedLock,
    lockedLabel = Brand.LockedLabel,
    greenWash = Brand.GreenWash,
    greenOnSurface = Brand.Green,
)

private val DarkBrandColors = VvnBrandColors(
    whatsApp = Brand.WhatsApp,
    amberWash = Brand.AmberWashDark,
    amberText = Brand.AmberTextDark,
    lockedIcon = Brand.LockedTextDark,
    lockedLock = Brand.LockedTextDark,
    lockedLabel = Brand.LockedTextDark,
    greenWash = Brand.GreenWashDark,
    greenOnSurface = Brand.GreenOnDark,
)

/**
 * The theme provides these colors so they follow [VvnTheme]'s `darkTheme` parameter.
 * Reading `isSystemInDarkTheme()` in the getter caused previews and overridden themes to
 * mix palettes.
 */
private val LocalVvnBrandColors = staticCompositionLocalOf { LightBrandColors }

val MaterialTheme.vvn: VvnBrandColors
    @Composable get() = LocalVvnBrandColors.current

@Composable
fun VvnTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val activity = LocalContext.current as? Activity
    if (activity != null) {
        SideEffect {
            // Update system bar icon contrast when the theme changes. `enableEdgeToEdge()`
            // sets it in `onCreate`, and the activity handles `uiMode` changes without
            // recreation.
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(
        LocalVvnBrandColors provides if (darkTheme) DarkBrandColors else LightBrandColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = VvnTypography,
            content = content,
        )
    }
}
