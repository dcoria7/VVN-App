package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.model.Plaza
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueStatus
import com.clicklocal.vvn.rules.VenueCategory
import com.clicklocal.vvn.rules.VenueHours
import com.clicklocal.vvn.rules.VenueRating
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Lo que una tarjeta de la lista necesita pintar, **ya calculado**.
 *
 * Existe para que ninguna de las dos capas de UI vuelva a derivar nada: ni el
 * estado efectivo, ni si el promedio se muestra, ni la etiqueta del giro. Si la
 * UI recalculara, Android e iOS podrían discrepar, y el orden además depende de
 * un sort estable que Swift no garantiza.
 */
data class VenueCard(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val status: VenueStatus,
    /** Nombre de la plaza; `null` = suelto del coto. */
    val plazaName: String?,
    /** Línea secundaria: referencia o nota de ubicación. */
    val sub: String?,
    val categoryLabel: String?,
    val hasPromo: Boolean,
    val isPremium: Boolean,
    /** Promedio formateado, o `null` si no hay votos suficientes para mostrarlo. */
    val ratingAvgLabel: String?,
    val ratingCount: Int,
) {
    val isOpen: Boolean get() = status == VenueStatus.OPEN

    companion object {
        fun of(
            venue: Venue,
            plazasById: Map<String, Plaza> = emptyMap(),
            now: Instant = Clock.System.now(),
        ): VenueCard {
            val rating = VenueRating.of(venue)
            return VenueCard(
                id = venue.id,
                name = venue.name,
                imageUrl = venue.media.coverUrl ?: venue.media.logoUrl,
                status = VenueHours.effectiveStatus(venue, now),
                plazaName = venue.plazaId?.let { plazasById[it]?.name },
                sub = venue.locationNote?.takeIf { it.isNotBlank() }
                    ?: venue.location.reference.takeIf { it.isNotBlank() },
                categoryLabel = VenueCategory.label(venue.category),
                hasPromo = venue.hasPromo,
                isPremium = venue.isPremium,
                ratingAvgLabel = if (rating.show) VenueRating.formatAvg(rating.avg) else null,
                ratingCount = rating.count,
            )
        }
    }
}
