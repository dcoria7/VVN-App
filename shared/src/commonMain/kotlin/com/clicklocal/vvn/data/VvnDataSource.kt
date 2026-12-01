package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Fraccionamiento

/** Lecturas usadas por el repositorio; intercambiables con fixtures. */
interface VvnDataSource {
    suspend fun resolveVenue(path: String): ResolvedVenue? = null

    /** Lista para el onboarding y el selector de fraccionamiento. */
    suspend fun fraccionamientos(): List<Fraccionamiento>

    /** Payload completo del home de Explorar. `null` si el slug no existe. */
    suspend fun fraccionamiento(slug: String): FraccionamientoPayload?

    /** Ficha completa. `null` si no existe o no está activa. */
    suspend fun venueDetail(id: String): VenueDetailPayload?

    suspend fun coupons(fraccionamiento: String? = null, cursor: String? = null, limit: Int = 20): CouponsPayload

    suspend fun feed(cursor: String? = null, limit: Int = 20): FeedPayload

    suspend fun discover(featuredCursor: String? = null, sponsoredCursor: String? = null, entrepreneursCursor: String? = null): DiscoverPayload = DiscoverPayload()

    suspend fun blogPost(slug: String): BlogDetailPayload? = null

    /** Publicaciones editoriales de VVN-API. */
    suspend fun blog(category: String? = null, cursor: String? = null, limit: Int = 20): BlogPayload =
        BlogPayload(emptyList(), total = 0)

    /** Configuración remota. Los fixtures locales no tienen configuración de servidor. */
    suspend fun config(): MobileConfig? = null
}

/**
 * Escrituras implementadas por HttpVvnDataSource; push continúa bloqueado. Cada método mapea a una ruta de VVN-API.
 */
interface VvnWriteDataSource {
    /** `POST /api/v1/stats/venue` — kind: view | whatsapp | website. */
    suspend fun recordVenueStat(venueId: String, kind: String)

    /** `POST /api/v1/stats/promotions` — lote de ids, kind: view | tap. */
    suspend fun recordPromotionStats(ids: List<String>, kind: String): PromotionStatsResult

    /** `GET`/`POST /api/v1/ratings`. */
    suspend fun rating(venueId: String): RatingSummary?
    suspend fun submitRating(venueId: String, stars: Int): RatingSummary

    /** `POST /api/v1/track` — eventos de producto de la lista blanca. */
    suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String? = null)

    suspend fun trackDelivery(venueId: String, platform: String) {}

    suspend fun trackDiscover(event: String, placementOrCampaignId: String, venueId: String? = null) {}

    /** `POST /api/v1/devices` — registro del token de push. */
    suspend fun registerDevice(token: String, topics: List<String>)
}
