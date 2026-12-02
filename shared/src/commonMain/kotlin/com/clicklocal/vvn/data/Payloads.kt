package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Fraccionamiento
import com.clicklocal.vvn.model.MenuItem
import com.clicklocal.vvn.model.Parque
import com.clicklocal.vvn.model.Plaza
import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.Service
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenuePhoto
import com.clicklocal.vvn.model.VvnAnnouncement
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/**
 * Response shapes for VVN-API and directory fixtures.
 */

/** Envelope used by the web routes: `{ ok, data }` or `{ ok, error }`. */
@Serializable
data class ApiEnvelope<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
internal data class FraccionamientosPayload(val fraccionamientos: List<Fraccionamiento>)

/** `GET /api/v1/fraccionamientos/{slug}` returns the full Explore home in one call. */
@Serializable
data class FraccionamientoPayload(
    val fraccionamiento: Fraccionamiento,
    val plazas: List<Plaza> = emptyList(),
    val parques: List<Parque> = emptyList(),
    val venues: List<Venue> = emptyList(),
    val announcements: List<VvnAnnouncement> = emptyList(),
    val counts: Counts = Counts(),
    val searchIndex: SearchIndex = SearchIndex(),
) {
    @Serializable
    data class SearchIndex(
        val venues: Map<String, String> = emptyMap(),
        val parques: Map<String, String> = emptyMap(),
    )

    @Serializable
    data class Counts(
        val venues: Int = 0,
        val plazas: Int = 0,
        val parques: Int = 0,
    )
}

/** `GET /api/v1/venues/{id}` returns full venue detail. */
@Serializable
data class VenueDetailPayload(
    val venue: Venue,
    val menuItems: List<MenuItem> = emptyList(),
    val services: List<Service> = emptyList(),
    val photos: List<VenuePhoto> = emptyList(),
    val promotions: List<Promotion> = emptyList(),
    /** Parent shopping center for the "Ubicado en" card. */
    @JsonNames("plaza_card") val plaza: VenuePlazaCard? = null,
)

/** Detail shows only the name and cover. Explore uses [Plaza]. */
@Serializable
data class VenuePlazaCard(
    val name: String,
    @JsonNames("coverUrl") val coverUrl: String? = null,
)
