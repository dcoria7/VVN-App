package com.clicklocal.vvn.rules

/**
 * Build directions URLs in the shared layer and let each platform open them. iOS opens
 * Apple Maps directly via `MKMapItem.openInMaps` and keeps Google Maps in a secondary
 * `Menu`. Android uses `ACTION_VIEW` with `geo:` so the system offers installed map apps.
 */
object Directions {

    /** Apple Maps directions URL, which opens the app on iOS. */
    fun appleMaps(lat: Double, lng: Double): String = "maps://?daddr=$lat,$lng&dirflg=d"

    /** Universal Google Maps URL opens the app when installed or the website otherwise. */
    fun googleMaps(lat: Double, lng: Double): String =
        "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng&travelmode=driving"

    /** Android `geo:` intent lets the system offer installed map apps. */
    fun geo(lat: Double, lng: Double, label: String? = null): String {
        val destination = "$lat,$lng"
        val name = label?.trim()
        val query = if (!name.isNullOrEmpty()) "$destination($name)" else destination
        return "geo:$destination?q=$query"
    }

    /** Web map fallback when no map app is available. */
    fun webFallback(lat: Double, lng: Double): String =
        "https://www.google.com/maps/search/?api=1&query=$lat,$lng"
}
