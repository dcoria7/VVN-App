package com.clicklocal.vvn

import com.clicklocal.vvn.model.DayHours
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueStatus
import kotlin.time.Instant

/**
 * Shared test fixtures. Instants are explicit and in UTC. Use a six-hour offset for these
 * Guadalajara cases: 2026-10-19T15:00Z is Monday 09:00, 2026-10-19T02:00Z is Sunday 20:00,
 * and 2026-10-20T04:30Z is Monday 22:30. Monday is index 0 and Sunday is 6.
 */
object T {
    /** Monday 09:00 in Guadalajara. */
    val MON_09 = Instant.parse("2026-10-19T15:00:00Z")
    /** Monday 22:30 in Guadalajara. */
    val MON_2230 = Instant.parse("2026-10-20T04:30:00Z")
    /** Monday 01:00 in Guadalajara, within the overnight spillover window. */
    val MON_0100 = Instant.parse("2026-10-19T07:00:00Z")
    /** Sunday 20:00 in Guadalajara. */
    val SUN_20 = Instant.parse("2026-10-19T02:00:00Z")
    /** Saturday 14:00 in Guadalajara. */
    val SAT_14 = Instant.parse("2026-10-24T20:00:00Z")

    fun closedAllWeek(): List<DayHours> = List(7) { DayHours(closed = true) }

    /** Configure one day and leave all others closed. */
    fun onlyDay(index: Int, open: String, close: String): List<DayHours> =
        List(7) { i ->
            if (i == index) DayHours(closed = false, open = open, close = close)
            else DayHours(closed = true)
        }

    fun venue(
        id: String = "v1",
        name: String = "Negocio",
        status: VenueStatus = VenueStatus.CLOSED,
        openingHours: List<DayHours>? = null,
        statusOverride: VenueStatus? = null,
        statusOverrideUntil: String? = null,
        fraccionamientoId: String? = "fracc-1",
        plazaId: String? = null,
        isPremium: Boolean = false,
        isFeatured: Boolean = false,
        isDeprioritized: Boolean = false,
        isPro: Boolean? = null,
        category: String? = null,
        tags: List<String> = emptyList(),
    ): Venue = Venue(
        id = id,
        name = name,
        status = status,
        openingHours = openingHours,
        statusOverride = statusOverride,
        statusOverrideUntil = statusOverrideUntil,
        fraccionamientoId = fraccionamientoId,
        plazaId = plazaId,
        isPremium = isPremium,
        isFeatured = isFeatured,
        isDeprioritized = isDeprioritized,
        isPro = isPro,
        category = category,
        tags = tags,
    )
}
