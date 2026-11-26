package com.clicklocal.vvn.rules

/**
 * "Cómo llegar". El núcleo solo arma las URLs; **quién las abre y con qué
 * selector es decisión de cada plataforma**, y divergen a propósito:
 *
 *  - iOS: se abre Apple Maps directo con `MKMapItem.openInMaps`, y Google Maps
 *    queda en un `Menu` secundario. Preguntar primero no es nativo en iOS, así
 *    que el diálogo de la web **no se porta**.
 *  - Android: se lanza un `ACTION_VIEW` con `geo:` y **el sistema** ofrece el
 *    selector de apps instaladas. Aquí sí el selector es lo nativo — al revés
 *    que en iOS.
 */
object Directions {

    /** Indicaciones en Apple Maps (abre la app en iOS). */
    fun appleMaps(lat: Double, lng: Double): String = "maps://?daddr=$lat,$lng&dirflg=d"

    /** Universal de Google Maps: abre la app si está instalada, si no el sitio. */
    fun googleMaps(lat: Double, lng: Double): String =
        "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng&travelmode=driving"

    /** Intent `geo:` de Android: deja que el sistema ofrezca las apps de mapas. */
    fun geo(lat: Double, lng: Double, label: String? = null): String {
        val destination = "$lat,$lng"
        val name = label?.trim()
        val query = if (!name.isNullOrEmpty()) "$destination($name)" else destination
        return "geo:$destination?q=$query"
    }

    /** "Ver mapa" en web, como fallback si no hay app de mapas. */
    fun webFallback(lat: Double, lng: Double): String =
        "https://www.google.com/maps/search/?api=1&query=$lat,$lng"
}
