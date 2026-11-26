package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class MobileConfig(
    val apiVersion: String,
    val environment: String,
    val killSwitch: KillSwitch,
    val defaultFraccionamientoSlug: String? = null,
    val contact: Contact,
) {
    @Serializable data class KillSwitch(val enabled: Boolean, val message: String? = null)
    @Serializable data class Contact(val email: String, val whatsapp: String? = null)
}
@Serializable data class PlazaPayload(val plaza: Plaza, val venues: List<Venue> = emptyList())
@Serializable data class ParquePayload(val parque: Parque)
@Serializable data class ResolvedVenue(val id: String, val name: String, val webPath: String)
@Serializable data class FeedPayload(val venues: List<Venue>, val announcements: List<VvnAnnouncement>, val nextCursor: String? = null, val total: Int)
@Serializable data class CouponGroup(val venueId: String, val venueName: String, val venueLogoUrl: String? = null, val venueWebPath: String, val fraccionamientoId: String, val promotions: List<Promotion>)
@Serializable data class CouponsPayload(val groups: List<CouponGroup>, val nextCursor: String? = null, val total: Int)
@Serializable data class BlogPost(val id: String, val slug: String, val title: String, val body: String, val category: String, val coverUrl: String? = null)
@Serializable data class BlogPayload(val posts: List<BlogPost>, val nextCursor: String? = null, val total: Int)
// Las tarjetas resueltas todavía no tienen pantalla; conservar su forma completa.
@Serializable data class BlogDetailPayload(val post: BlogPost, val venueCards: Map<String, JsonObject> = emptyMap())
@Serializable data class RatingSummary(val sum: Int? = null, val count: Int? = null, val mine: Int? = null)
@Serializable data class PromotionStatsResult(val recorded: Int, val received: Int, val rejected: Int, val maxPerRequest: Int)
