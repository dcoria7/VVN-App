package com.clicklocal.vvn.rules

import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.encodedPath

/**
 * Slug y rutas de negocio. Puerto de `src/lib/venue-path.ts`.
 *
 * Sirve para dos cosas: compartir la ficha (la URL web canónica) y resolver un
 * deep link entrante hacia el id del negocio.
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

    /** Ruta web canónica de la ficha: por slug si hay nombre, si no por id. */
    fun webPath(id: String, name: String? = null): String {
        val trimmedId = id.trim()
        if (name.isNullOrBlank()) return "/venue/$trimmedId"
        val slug = slugify(name)
        return if (slug.isEmpty()) "/venue/$trimmedId" else "/venue/$slug"
    }

    /** URL absoluta para compartir. */
    fun shareUrl(id: String, name: String? = null, origin: String = DEFAULT_ORIGIN): String =
        origin.trimEnd('/') + webPath(id, name)

    /** Etiqueta el enlace al compartirlo desde una app, conservando la ruta canónica. */
    fun attributedShareUrl(url: String, platform: String, staging: Boolean, promotion: Boolean): String {
        val builder = runCatching { URLBuilder(url) }.getOrNull() ?: return url
        val link: Url = builder.build()
        if (link.protocol != URLProtocol.HTTPS || link.host != "vivevallenorte.com" ||
            link.port != URLProtocol.HTTPS.defaultPort || link.user != null || link.password != null ||
            !link.encodedPath.startsWith("/venue/")
        ) return url

        return builder.apply {
            parameters["utm_source"] = if (staging) "vvn_${platform}_staging" else "vvn_$platform"
            parameters["utm_medium"] = "share"
            parameters["utm_content"] = if (promotion) "promotion" else "venue"
        }.buildString()
    }

    /** Sufijo corto de un segmento de ruta, cuando el slug lo trae. */
    fun parseShortId(segment: String): String? =
        segment.trim().substringAfterLast('-').takeIf { SHORT_ID.matches(it) }?.lowercase()

    const val DEFAULT_ORIGIN: String = "https://vivevallenorte.com"
}
