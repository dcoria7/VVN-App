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
 * Formas de respuesta de VVN-API y de los fixtures del directorio.
 */

/** Envoltura que ya usan las rutas del repo web: `{ ok, data }` / `{ ok, error }`. */
@Serializable
data class ApiEnvelope<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
internal data class FraccionamientosPayload(val fraccionamientos: List<Fraccionamiento>)

/** `GET /api/v1/fraccionamientos/{slug}` — todo el home de Explorar en una llamada. */
@Serializable
data class FraccionamientoPayload(
    val fraccionamiento: Fraccionamiento,
    val plazas: List<Plaza> = emptyList(),
    val parques: List<Parque> = emptyList(),
    val venues: List<Venue> = emptyList(),
    val announcements: List<VvnAnnouncement> = emptyList(),
    val counts: Counts = Counts(),
) {
    @Serializable
    data class Counts(
        val venues: Int = 0,
        val plazas: Int = 0,
        val parques: Int = 0,
    )
}

/** `GET /api/v1/venues/{id}` — la ficha completa. */
@Serializable
data class VenueDetailPayload(
    val venue: Venue,
    val menuItems: List<MenuItem> = emptyList(),
    val services: List<Service> = emptyList(),
    val photos: List<VenuePhoto> = emptyList(),
    val promotions: List<Promotion> = emptyList(),
    /** Plaza a la que pertenece, para la tarjeta "Ubicado en". */
    @JsonNames("plaza_card") val plaza: VenuePlazaCard? = null,
)

/** La ficha solo muestra el nombre y la portada. Explorar usa el modelo [Plaza]. */
@Serializable
data class VenuePlazaCard(
    val name: String,
    @JsonNames("coverUrl") val coverUrl: String? = null,
)
