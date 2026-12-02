package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueStatus
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Sort and group venue lists. Input order is `is_deprioritized` ascending, `is_featured`
 * descending, `status` descending, then `name` ascending. Apply Pro-first ordering, then
 * group by effective status. Stable sorting preserves each previous sort pass, so keep this
 * in the shared layer.
 */
object VenueSort {

    /**
     * Reconstruct query order for fixtures, caches or responses reordered by a proxy. Fold
     * names with [TextFold] so "Ángel" and "Angel" compare consistently on both platforms.
     * This intentionally differs from PostgreSQL collation.
     */
    fun sourceOrder(venues: List<Venue>): List<Venue> = venues.sortedWith(
        compareBy<Venue> { if (it.isDeprioritized) 1 else 0 }
            .thenBy { if (it.isFeatured) 0 else 1 }
            .thenBy { if (it.status == VenueStatus.OPEN) 0 else 1 }
            .thenBy { TextFold.fold(it.name) },
    )

    /** Put Pro venues first and preserve input order within each tier. */
    fun premiumFirst(venues: List<Venue>): List<Venue> =
        venues.sortedBy { if (it.isPremium) 0 else 1 }

    data class Groups(
        val open: List<Venue>,
        val closed: List<Venue>,
    ) {
        val total: Int get() = open.size + closed.size
        val isEmpty: Boolean get() = total == 0
    }

    /**
     * Group venues by effective opening status, with Pro venues first in each group.
     */
    fun group(venues: List<Venue>, now: Instant = Clock.System.now()): Groups {
        val (open, closed) = venues.partition {
            VenueHours.effectiveStatus(it, now) == VenueStatus.OPEN
        }
        return Groups(open = premiumFirst(open), closed = premiumFirst(closed))
    }
}
