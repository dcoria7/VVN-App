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
 * Tema de la app.
 *
 * Decisión deliberada: **no se usa Material You** para los acentos. El verde de
 * Vive Valle Norte es la identidad, y dejar que el fondo de pantalla del usuario
 * se la coma sería perder la marca. Material You sí se respeta donde no
 * compromete identidad (nada por ahora; si se adopta, solo en superficies).
 *
 * La tipografía es **la del sistema** (Roboto). La web usa Geist y no se trae:
 * una fuente de marca en móvil pelea con Dynamic Type y con el renderizado
 * nativo, y el requisito es que los chromes se sientan del sistema.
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
    // Los roles `surfaceContainer*` son los que pintan NavigationBar, SearchBar
    // y los chips. Si no se declaran, Material 3 cae a su paleta morada de
    // referencia y la barra de pestañas sale lila: la identidad se pierde justo
    // en el chrome que el vecino ve todo el tiempo.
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
 * Tipografía: todo en `sp` y sin tamaños fijos en dp, para que el ajuste de
 * tamaño de fuente del sistema (Dynamic Type) funcione de verdad.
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
        // `copy` y no un `TextStyle` nuevo: construirlo desde cero descartaba la
        // familia y el `lineHeight` de la escala de Material, y una etiqueta sin
        // lineHeight se encima con la de arriba en cuanto sube Dynamic Type.
        labelSmall = base.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.5.sp,
        ),
    )
}

/** Colores que no vienen del esquema de Material porque son de marca. */
data class VvnBrandColors(
    val whatsApp: Color,
    val amberWash: Color,
    val amberText: Color,
    val lockedIcon: Color,
    val lockedLock: Color,
    val lockedLabel: Color,
    val greenWash: Color,
    /**
     * Verde para texto e iconos **sobre una superficie del tema** (la pastilla
     * de calificación en la ficha, por ejemplo).
     *
     * No es `Brand.Green`: ese verde sobre [greenWash] en oscuro da 2.7:1 de
     * contraste y es ilegible — muy por debajo del 4.5:1 de AA. Sobre un fondo
     * que **siempre** es claro (una pastilla blanca encima de una foto) sí va
     * `Brand.Green`, y por eso son dos tokens y no uno.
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
 * Los colores de marca los **provee el tema**, no los deduce cada quien.
 *
 * Antes esto era un getter que preguntaba `isSystemInDarkTheme()` por su
 * cuenta, así que ignoraba el parámetro `darkTheme` de [VvnTheme]: una preview
 * en claro, o el día que haya un ajuste de tema dentro de la app, mezclaba los
 * colores de Material del tema elegido con los de marca del tema del sistema.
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
            // Edge-to-edge: los iconos de las barras del sistema se invierten
            // según el tema para que se vean sobre el beige o sobre el oscuro.
            // La barra de navegación también: `enableEdgeToEdge()` la resuelve
            // una sola vez en `onCreate`, y como la Activity declara `uiMode` en
            // `configChanges` no se recrea al cambiar a oscuro, así que sin esta
            // línea los iconos de la barra inferior se quedaban del color viejo.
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
