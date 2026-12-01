package com.clicklocal.vvn.android.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

/**
 * Rutas tipadas de Navigation Compose. Serializables en vez de strings para que
 * un argumento mal escrito sea un error de compilación y no una pantalla en
 * blanco en producción.
 */
@Serializable
sealed interface Route {
    @Serializable data object Explorar : Route
    @Serializable data object Cupones : Route
    @Serializable data object Hoy : Route
    @Serializable data object Mas : Route
    @Serializable data object Owner : Route

    /** Ficha de negocio. */
    @Serializable data class Venue(val id: String) : Route
}

/** Las tres pestañas, en orden. */
enum class Tab(
    val label: String,
    val icon: ImageVector,
    val route: Route,
) {
    HOY("Descubre", Icons.Outlined.Home, Route.Hoy),
    EXPLORAR("Explorar", Icons.Outlined.Search, Route.Explorar),
    MAS("Más", Icons.Outlined.MoreHoriz, Route.Mas),
}
