package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.VenueContact
import io.ktor.http.Url
import io.ktor.http.URLProtocol

data class DeliveryLink(val platform: String, val label: String, val url: String)

/** Same platform order and host policy as the public web, with no network I/O. */
object DeliveryLinks {
    private val hosts = mapOf(
        "rappi" to listOf("rappi.com.mx", "rappi.com", "rappi.onelink.me"),
        "didi" to listOf("didifood.com.mx", "didiglobal.com", "didi.onelink.me"),
        "uber_eats" to listOf("ubereats.com", "ubereats.app.link"),
    )
    fun normalize(platform: String, raw: String?): String? {
        val allowed = hosts[platform] ?: return null
        val input = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val candidate = when {
            input.startsWith("https://", true) -> "https://" + input.substring(8)
            input.startsWith("http://", true) -> "https://" + input.substring(7)
            input.contains("://") -> return null
            else -> "https://$input"
        }
        return runCatching {
            val parsed = Url(candidate)
            val host = parsed.host.lowercase().removeSuffix(".")
            if (parsed.protocol != URLProtocol.HTTPS || !parsed.user.isNullOrEmpty() || !parsed.password.isNullOrEmpty() ||
                allowed.none { host == it || host.endsWith(".$it") }) null else parsed.toString()
        }.getOrNull()
    }
    fun from(contact: VenueContact): List<DeliveryLink> = listOfNotNull(
        normalize("rappi", contact.rappiUrl)?.let { DeliveryLink("rappi", "Rappi", it) },
        normalize("didi", contact.didiUrl)?.let { DeliveryLink("didi", "DiDi Food", it) },
        normalize("uber_eats", contact.uberEatsUrl)?.let { DeliveryLink("uber_eats", "Uber Eats", it) },
    )
}
