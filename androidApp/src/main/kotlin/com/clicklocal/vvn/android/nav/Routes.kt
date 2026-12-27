package com.clicklocal.vvn.android.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

/**
 * Typed Navigation Compose routes use serializable arguments to catch misspellings at
 * compile time.
 */
@Serializable
sealed interface Route {
    @Serializable data object Explorar : Route
    @Serializable data object Cupones : Route
    @Serializable data object Hoy : Route
    @Serializable data object Mas : Route
    @Serializable data object Owner : Route

    /** Venue detail. */
    @Serializable data class Venue(val id: String) : Route

    /** Shopping center detail, opened from one of its venues. */
    @Serializable data class Plaza(val id: String) : Route
}

/** The three tabs in display order. */
enum class Tab(
    val label: String,
    val icon: ImageVector,
    val route: Route,
) {
    HOY("Descubre", Icons.Outlined.Home, Route.Hoy),
    EXPLORAR("Explorar", Icons.Outlined.Search, Route.Explorar),
    MAS("Más", Icons.Outlined.MoreHoriz, Route.Mas),
}
