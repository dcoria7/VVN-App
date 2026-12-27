package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.DailyUpdate
import com.clicklocal.vvn.model.Fraccionamiento
import com.clicklocal.vvn.model.MenuItem
import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.Service
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueContactCta
import com.clicklocal.vvn.rules.DailyUpdateFreshness
import com.clicklocal.vvn.rules.VenueGate
import com.clicklocal.vvn.rules.VenuePath
import com.clicklocal.vvn.rules.VenueSort
import com.clicklocal.vvn.rules.parseInstantOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * Serve local fixtures without an API environment. [devOverlay] applies synthetic data from
 * `fixtures/dev-overlay.json` so Pro sections can be exercised when the captured catalog
 * lacks premium venues, menus, photos and active offers.
 */
class FakeVvnDataSource(
    private val reader: FixtureReader,
    private val devOverlay: Boolean = false,
    private val json: Json = VvnJson.instance,
    /** Artificial delay so loading states can be inspected. */
    private val latency: suspend () -> Unit = {},
) : VvnDataSource {

    /**
     * Cache the roughly 282 KB `venue-details.json` to avoid parsing it on every detail
     * open.
     */
    private val detailsById: Map<String, VenueDetailPayload> by lazy {
        val raw = reader.read(VENUE_DETAILS_FILE) ?: return@lazy emptyMap()
        runCatching { json.decodeFromString<Map<String, VenueDetailPayload>>(raw) }
            .getOrElse { emptyMap() }
    }

    private val overlay: DevOverlay? by lazy {
        if (!devOverlay) return@lazy null
        reader.read(OVERLAY_FILE)?.let { runCatching { json.decodeFromString<DevOverlay>(it) }.getOrNull() }
    }

    override suspend fun fraccionamientos(): List<Fraccionamiento> {
        latency()
        val raw = reader.read(FRACCIONAMIENTOS_FILE) ?: return emptyList()
        return json.decodeFromString(ListSerializer(Fraccionamiento.serializer()), raw)
    }

    override suspend fun fraccionamiento(slug: String): FraccionamientoPayload? {
        latency()
        val raw = reader.read("fracc-$slug.json") ?: return null
        val payload = json.decodeFromString<FraccionamientoPayload>(raw)
        // Recompute order once in the shared layer. See VenueSort for why stable order
        // matters.
        return payload.copy(
            venues = VenueSort.sourceOrder(payload.venues.map(::applyOverlay)),
        )
    }

    override suspend fun venueDetail(id: String): VenueDetailPayload? {
        latency()
        return detailsById[id]?.let(::withOverlay)
    }

    override suspend fun plaza(id: String): PlazaPayload? {
        for (zone in fraccionamientos()) {
            val payload = fraccionamiento(zone.slug) ?: continue
            val plaza = payload.plazas.firstOrNull { it.id == id } ?: continue
            return PlazaPayload(plaza, payload.venues.filter { it.plazaId == id })
        }
        return null
    }

    override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int): CouponsPayload {
        val zoneId = if (fraccionamiento == null) null else {
            fraccionamientos().firstOrNull { it.slug == fraccionamiento }?.id
                ?: throw VvnApiException("not_found")
        }
        val groups = detailsById.values.mapNotNull { payload ->
            val detail = withOverlay(payload)
            val venue = detail.venue
            val fraccionamientoId = venue.fraccionamientoId ?: return@mapNotNull null
            if (!venue.isActive || !VenueGate.isPro(venue) || detail.promotions.isEmpty() ||
                (zoneId != null && zoneId != fraccionamientoId)
            ) return@mapNotNull null
            CouponGroup(
                venue.id, venue.name, venue.media.logoUrl, VenuePath.webPath(venue.id, venue.name),
                fraccionamientoId, detail.promotions,
            )
        }
        val offset = cursor?.toInt() ?: 0
        val page = groups.drop(offset).take(limit)
        val next = offset + page.size
        return CouponsPayload(page, next.toString().takeIf { next < groups.size }, groups.size)
    }

    override suspend fun feed(cursor: String?, limit: Int): FeedPayload {
        latency()
        val now = Clock.System.now()
        val venues = detailsById.values.map { applyOverlay(it.venue) }
            .filter { it.isActive && it.fraccionamientoId != null && DailyUpdateFreshness.liveUpdateOf(it, now) != null }
            .sortedByDescending { parseInstantOrNull(it.dailyUpdate?.updatedAt) }
        val offset = cursor?.toInt() ?: 0
        val page = venues.drop(offset).take(limit)
        val next = offset + page.size
        val announcements = if (offset == 0) {
            fraccionamientos().flatMap { fraccionamiento(it.slug)?.announcements.orEmpty() }
                .filter { it.isActive }
                .distinctBy { it.id }
        } else {
            emptyList()
        }
        return FeedPayload(page, announcements, next.toString().takeIf { next < venues.size }, venues.size)
    }

    private fun withOverlay(payload: VenueDetailPayload): VenueDetailPayload {
        val venue = applyOverlay(payload.venue)
        val extra = overlay
        return payload.copy(
            venue = venue,
            menuItems = payload.menuItems.ifEmpty { extra?.menuItems?.get(venue.id).orEmpty() },
            services = payload.services.ifEmpty { extra?.services?.get(venue.id).orEmpty() },
            promotions = payload.promotions.ifEmpty { extra?.promotions?.get(venue.id).orEmpty() },
        )
    }

    /** Apply the synthetic overlay to a venue when enabled. */
    private fun applyOverlay(venue: Venue): Venue {
        val extra = overlay ?: return venue
        val isPremium = venue.isPremium || venue.id in extra.premiumVenueIds
        val rating = extra.ratings[venue.id]
        val daily = extra.dailyUpdates[venue.id]
        val contact = extra.contacts[venue.id]
        val patched = venue.copy(
            isPremium = isPremium,
            contact = if (contact == null) venue.contact else venue.contact.copy(
                phone = contact.phone ?: venue.contact.phone,
                instagram = contact.instagram ?: venue.contact.instagram,
                websiteUrl = contact.websiteUrl ?: venue.contact.websiteUrl,
                cta = if (contact.cta == "website") {
                    VenueContactCta.WEBSITE
                } else {
                    VenueContactCta.WHATSAPP
                },
            ),
            stats = if (rating == null) venue.stats else venue.stats.copy(
                ratingSum = rating.ratingSum,
                ratingCount = rating.ratingCount,
            ),
            dailyUpdate = daily ?: venue.dailyUpdate,
            hasPromo = venue.hasPromo || extra.promotions[venue.id]?.isNotEmpty() == true,
            // The server derives `is_pro`. Recompute it when overriding is_premium so the
            // fixture shows its Pro content.
            isPro = null,
        )
        return patched.copy(isPro = VenueGate.isPro(patched))
    }

    private companion object {
        const val FRACCIONAMIENTOS_FILE = "fraccionamientos.json"
        const val VENUE_DETAILS_FILE = "venue-details.json"
        const val OVERLAY_FILE = "dev-overlay.json"
    }
}

/** Schema of `fixtures/dev-overlay.json`, for development only. */
@kotlinx.serialization.Serializable
internal data class DevOverlay(
    val premiumVenueIds: List<String> = emptyList(),
    val menuItems: Map<String, List<MenuItem>> = emptyMap(),
    val services: Map<String, List<Service>> = emptyMap(),
    val promotions: Map<String, List<Promotion>> = emptyMap(),
    val dailyUpdates: Map<String, DailyUpdate> = emptyMap(),
    val ratings: Map<String, OverlayRating> = emptyMap(),
    val contacts: Map<String, OverlayContact> = emptyMap(),
) {
    @kotlinx.serialization.Serializable
    internal data class OverlayContact(
        val cta: String = "whatsapp",
        val phone: String? = null,
        val instagram: String? = null,
        val websiteUrl: String? = null,
    )

    @kotlinx.serialization.Serializable
    internal data class OverlayRating(
        val ratingSum: Int = 0,
        val ratingCount: Int = 0,
    )
}
