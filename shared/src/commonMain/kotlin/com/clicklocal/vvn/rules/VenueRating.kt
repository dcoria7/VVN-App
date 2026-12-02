package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue

/**
 * One-to-five-star ratings for Vive Valle Norte venues. Ports `src/lib/venue-rating.ts`.
 */
object VenueRating {

    /**
     * Minimum votes for a public average. Below the threshold, invite visitors to rate and
     * show only the count.
     */
    const val MIN_RATINGS_TO_SHOW: Int = 3

    data class Value(
        val avg: Double,
        val count: Int,
        /** True when there are enough votes to show the average publicly. */
        val show: Boolean,
    )

    fun build(sum: Int, count: Int): Value {
        val n = count.coerceAtLeast(0)
        val s = sum.coerceAtLeast(0)
        return Value(
            avg = if (n > 0) s.toDouble() / n else 0.0,
            count = n,
            show = n >= MIN_RATINGS_TO_SHOW,
        )
    }

    fun of(venue: Venue): Value = build(venue.stats.ratingSum, venue.stats.ratingCount)

    /** Format the average with one decimal place, such as 4.6. */
    fun formatAvg(avg: Double): String {
        val tenths = kotlin.math.round(avg * 10).toInt()
        return "${tenths / 10}.${tenths % 10}"
    }
}
