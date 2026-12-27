package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Venue
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DiscoverPayload(
    val featuredVenues: FeaturedVenues = FeaturedVenues(),
    val sponsored: SponsoredCampaigns = SponsoredCampaigns(),
    val plazas: List<DiscoverPlaza> = emptyList(),
    val sectionOrder: List<String> = DiscoverSections.defaultOrder,
    val hiddenSections: List<String> = emptyList(),
    val entrepreneurs: Entrepreneurs = Entrepreneurs(),
)
@Serializable data class DiscoverPlaza(val id: String, val name: String)
@Serializable data class FeaturedVenues(
    val visible: Boolean = false, val items: List<FeaturedPlacement> = emptyList(),
    val nextCursor: String? = null, val total: Int = 0,
)
@Serializable data class FeaturedPlacement(
    val placementId: String, val venue: Venue, val startsAt: String, val endsAt: String? = null,
)
@Serializable data class SponsoredCampaigns(
    val visible: Boolean = false, val items: List<SponsoredCampaign> = emptyList(),
    val nextCursor: String? = null, val total: Int = 0,
)
@Serializable data class SponsoredCampaign(
    val id: String, val title: String, val imageUrl: String, val ctaLabel: String,
    val kind: String, val target: SponsoredTarget, val startsAt: String, val endsAt: String? = null,
    val body: String = "",
)
@Serializable data class SponsoredTarget(
    val type: String, val venueId: String? = null, val url: String? = null,
) {
    /** Only the two destinations documented by VVN-API can reach native UI. */
    fun isSupported(): Boolean = when (type) {
        "venue" -> !venueId.isNullOrBlank()
        "url" -> safeUrl() != null
        else -> false
    }
    fun safeUrl(): String? = url?.takeIf { raw ->
        runCatching {
            val parsed = Url(raw)
            parsed.protocol == URLProtocol.HTTPS && parsed.host.isNotBlank() &&
                parsed.user.isNullOrEmpty() && parsed.password.isNullOrEmpty()
        }.getOrDefault(false)
    }
}

@Serializable data class Entrepreneurs(
    val visible: Boolean = false, val items: List<Entrepreneur> = emptyList(),
    val nextCursor: String? = null, val total: Int = 0,
)
@Serializable data class Entrepreneur(
    val id: String, val name: String, val imageUrl: String, val startsAt: String,
    val endsAt: String? = null, @SerialName("description") val body: String = "",
    val whatsapp: String? = null, val contactUrl: String? = null,
    val detailImageUrl: String? = null,
) {
    fun safeImageUrl(): String? = SponsoredTarget("url", url = imageUrl).safeUrl()
    /** Optional image for the detail sheet only; without it the sheet uses the card image. */
    fun safeDetailImageUrl(): String? = SponsoredTarget("url", url = detailImageUrl).safeUrl()
    fun safeContactUrl(): String? = SponsoredTarget("url", url = contactUrl).safeUrl()
    fun whatsAppNumber(): String? = whatsapp?.takeIf { Regex("^[1-9][0-9]{10,14}$").matches(it) }
    fun whatsAppUrl(): String? = whatsAppNumber()?.let { "https://wa.me/$it" }
}
