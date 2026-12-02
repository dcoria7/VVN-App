package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * Daily updates expire 24 hours after `updated_at`. They stay in the database, and
 * publishing a new update resets the window. This ports `src/lib/daily-update-fresh.ts` and
 * prevents cached API data from resurfacing expired updates.
 */
object DailyUpdateFreshness {

    val TTL = 24.hours

    /** True while the update is valid. A missing timestamp makes it invalid. */
    fun isFresh(updatedAt: String?, now: Instant = Clock.System.now()): Boolean {
        val timestamp = parseInstantOrNull(updatedAt) ?: return false
        return now - timestamp < TTL
    }

    /**
     * Returns the current update or `null` if expired. Use this instead of reading
     * `venue.dailyUpdate` directly.
     */
    fun liveUpdateOf(venue: Venue, now: Instant = Clock.System.now()) =
        venue.dailyUpdate?.takeIf { update ->
            isFresh(update.updatedAt, now) && (
                !update.text.isNullOrBlank() || !update.imageUrl.isNullOrBlank()
                )
        }
}
