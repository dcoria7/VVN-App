package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import io.ktor.http.URLProtocol
import io.ktor.http.Url

/**
 * Link for the "Calificar en Google Maps" button. Same host policy as `venue-google.ts` on
 * the web: a plain link, with no Google API involved.
 */
object GoogleReviewLink {
    private val hosts = setOf(
        "g.page", "maps.app.goo.gl", "search.google.com",
        "www.google.com", "google.com", "maps.google.com",
    )

    /**
     * Requires `is_premium` rather than [VenueGate.isPro], which is also true for standalone
     * venues on the free plan. The API already returns `null` when the admin switch is off.
     */
    fun of(venue: Venue): String? =
        if (VenueGate.isVvn(venue) && venue.isPremium) normalize(venue.googleReviewUrl) else null

    fun normalize(raw: String?): String? {
        val input = raw?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: return null
        return runCatching {
            val url = Url(input)
            input.takeIf {
                url.protocol == URLProtocol.HTTPS && url.user.isNullOrEmpty() &&
                    url.password.isNullOrEmpty() && url.port == URLProtocol.HTTPS.defaultPort &&
                    url.host.lowercase() in hosts
            }
        }.getOrNull()
    }
}
