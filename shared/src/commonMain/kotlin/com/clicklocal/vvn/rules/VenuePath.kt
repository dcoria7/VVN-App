package com.clicklocal.vvn.rules

import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.encodedPath

/**
 * Venue slugs and routes from `src/lib/venue-path.ts`. Provides the canonical web share URL
 * and resolves incoming links to venue IDs.
 */
object VenuePath {

    private val UUID = Regex(
        """^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$""",
        RegexOption.IGNORE_CASE,
    )
    private val NON_SLUG = Regex("""[^a-z0-9]+""")
    private val EDGE_DASHES = Regex("""^-+|-+$""")
    private val SHORT_ID = Regex("""^[0-9a-f]{8}$""", RegexOption.IGNORE_CASE)

    fun slugify(name: String): String =
        TextFold.fold(name)
            .replace(NON_SLUG, "-")
            .replace(EDGE_DASHES, "")

    fun isUuid(value: String): Boolean = UUID.matches(value.trim())

    /** Canonical web route uses the slug when available and the ID otherwise. */
    fun webPath(id: String, name: String? = null): String {
        val trimmedId = id.trim()
        if (name.isNullOrBlank()) return "/venue/$trimmedId"
        val slug = slugify(name)
        return if (slug.isEmpty()) "/venue/$trimmedId" else "/venue/$slug"
    }

    /** Absolute share URL. */
    fun shareUrl(id: String, name: String? = null, origin: String = DEFAULT_ORIGIN): String =
        origin.trimEnd('/') + webPath(id, name)

    /** Tag an app share link while preserving the canonical path. */
    fun attributedShareUrl(url: String, platform: String, staging: Boolean, promotion: Boolean): String {
        val builder = runCatching { URLBuilder(url) }.getOrNull() ?: return url
        val link: Url = builder.build()
        if (link.protocol != URLProtocol.HTTPS || !isVvnHost(link.host) ||
            link.port != URLProtocol.HTTPS.defaultPort || link.user != null || link.password != null ||
            !link.encodedPath.startsWith("/venue/")
        ) return url

        return builder.apply {
            host = CANONICAL_HOST
            parameters["utm_source"] = if (staging) "vvn_${platform}_staging" else "vvn_$platform"
            parameters["utm_medium"] = "share"
            parameters["utm_content"] = if (promotion) "promotion" else "venue"
        }.buildString()
    }

    /** Short suffix from the route segment, when present in the slug. */
    fun parseShortId(segment: String): String? =
        segment.trim().substringAfterLast('-').takeIf { SHORT_ID.matches(it) }?.lowercase()

    const val CANONICAL_HOST: String = "www.vivevallenorte.com"
    const val DEFAULT_ORIGIN: String = "https://www.vivevallenorte.com"

    /** Exact allowlist: both the canonical host and previously shared links. */
    fun isVvnHost(host: String): Boolean =
        host.lowercase() == CANONICAL_HOST || host.lowercase() == "vivevallenorte.com"
}
