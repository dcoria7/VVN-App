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
 * Precomputed list-card content. The shared layer supplies effective status, rating
 * visibility and category labels so both apps agree. Ordering also depends on a stable
 * sort, which Swift does not guarantee.
 */
data class VenueCard(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val status: VenueStatus,
    /** Shopping center name. `null` for a standalone venue. */
    val plazaName: String?,
    /** Secondary line for a reference or location note. */
    val sub: String?,
    val categoryLabel: String?,
    val hasPromo: Boolean,
    val isPremium: Boolean,
    /** Formatted average, or `null` if there are too few votes to display it. */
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
