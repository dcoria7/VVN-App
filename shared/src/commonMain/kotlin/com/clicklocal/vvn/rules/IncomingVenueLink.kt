package com.clicklocal.vvn.rules

import io.ktor.http.Url
import io.ktor.http.URLProtocol
import io.ktor.http.decodeURLPart
import io.ktor.http.encodedPath
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Only venue links from the public VVN domain. Never persist the full URL. */
@Serializable
data class IncomingVenueLink(
    val path: String,
    val source: String?,
    val medium: String?,
    val campaign: String?,
    val content: String?,
    val term: String?,
) {
    fun encode(): String = Json.encodeToString(this)

    companion object {
        fun parse(raw: String): IncomingVenueLink? = runCatching {
            if (raw.length > 4096) return null
            val url = Url(raw)
            if (url.protocol != URLProtocol.HTTPS || url.host != "vivevallenorte.com" ||
                url.port != 443 || url.user != null || url.password != null) return null
            val segments = url.encodedPath.trimEnd('/').split('/')
            if (segments.size != 3 || segments[1] != "venue") return null
            val slug = segments[2].decodeURLPart()
            if (!Regex("[a-zA-Z0-9][a-zA-Z0-9-]{0,80}").matches(slug)) return null
            fun field(key: String) = url.parameters[key]?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
            IncomingVenueLink("/venue/$slug", field("utm_source"), field("utm_medium"),
                field("utm_campaign"), field("utm_content"), field("utm_term"))
        }.getOrNull()
    }
}
