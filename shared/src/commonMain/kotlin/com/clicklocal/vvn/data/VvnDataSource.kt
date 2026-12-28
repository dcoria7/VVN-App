package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Fraccionamiento

/** Repository read operations, interchangeable with fixtures. */
interface VvnDataSource {
    suspend fun resolveVenue(path: String): ResolvedVenue? = null

    /** List used by onboarding and the neighborhood picker. */
    suspend fun fraccionamientos(): List<Fraccionamiento>

    /** Full Explore home payload. Returns `null` for an unknown slug. */
    suspend fun fraccionamiento(slug: String): FraccionamientoPayload?

    /** Full venue detail. Returns `null` if absent or inactive. */
    suspend fun venueDetail(id: String): VenueDetailPayload?

    /** Shopping center with its businesses in display order. Returns `null` if absent. */
    suspend fun plaza(id: String): PlazaPayload? = null

    suspend fun coupons(fraccionamiento: String? = null, cursor: String? = null, limit: Int = 20): CouponsPayload

    suspend fun feed(cursor: String? = null, limit: Int = 20): FeedPayload

    suspend fun discover(featuredCursor: String? = null, sponsoredCursor: String? = null, entrepreneursCursor: String? = null): DiscoverPayload = DiscoverPayload()

    suspend fun blogPost(slug: String): BlogDetailPayload? = null

    /** Editorial posts from VVN-API. */
    suspend fun blog(category: String? = null, cursor: String? = null, limit: Int = 20): BlogPayload =
        BlogPayload(emptyList(), total = 0)

    /** Remote settings. Local fixtures carry no server configuration. */
    suspend fun config(): MobileConfig? = null
}

/**
 * Writes implemented by HttpVvnDataSource. Each method maps to a
 * VVN-API route.
 */
interface VvnWriteDataSource {
    /** `POST /api/v1/stats/venue` — kind: view | whatsapp | website. */
    suspend fun recordVenueStat(venueId: String, kind: String)

    /** `POST /api/v1/stats/vvn` — kind: plaza | parque. */
    suspend fun recordVvnStat(id: String, kind: String) {}

    /** `POST /api/v1/stats/promotions` accepts a batch of IDs and a kind of view or tap. */
    suspend fun recordPromotionStats(ids: List<String>, kind: String): PromotionStatsResult

    /** `GET`/`POST /api/v1/ratings`. */
    suspend fun rating(venueId: String): RatingSummary?
    suspend fun submitRating(venueId: String, stars: Int): RatingSummary

    /** `POST /api/v1/track` accepts allowlisted product events. */
    suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String? = null)

    suspend fun trackDelivery(venueId: String, platform: String) {}

    suspend fun trackPlazaRent(plazaId: String, fraccionamientoId: String) {}

    suspend fun trackGoogleReview(venueId: String) {}

    suspend fun trackDiscover(event: String, placementOrCampaignId: String, venueId: String? = null) {}

}
