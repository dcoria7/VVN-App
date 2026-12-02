package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.DayHours
import com.clicklocal.vvn.model.OpeningHours
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueStatus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Opening hours and computed business status, ported from `src/lib/venue-hours.ts`. Monday
 * is index 0. Evaluate hours in `America/Mexico_City`. Opening is inclusive and closing
 * exclusive. `close < open` crosses midnight; equal times mean closed. A range that crossed
 * midnight yesterday remains open until its closing time.
 */
object VenueHours {

    /** Venue hours are recorded in Guadalajara time. */
    val ZONE: TimeZone = TimeZone.of("America/Mexico_City")

    /** Day labels indexed Monday (0) through Sunday (6). */
    val DAY_LABELS: List<String> = listOf(
        "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo",
    )

    private val HHMM = Regex("""^(\d{1,2}):(\d{2})$""")

    /** Default schedule when enabled: 09:00 to 20:00 every day. */
    fun defaultOpeningHours(): OpeningHours =
        List(7) { DayHours(closed = false, open = "09:00", close = "20:00") }

    /** Convert "HH:mm" to minutes since midnight. Return `null` for invalid input. */
    fun toMinutes(hhmm: String?): Int? {
        val match = HHMM.matchEntire(hhmm?.trim().orEmpty()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    /** Current time in Guadalajara. */
    data class Moment(
        /** Monday (0) through Sunday (6), matching the hours array. */
        val day: Int,
        /** Minutes elapsed since midnight. */
        val minutes: Int,
        val seconds: Int,
    )

    fun nowInGuadalajara(now: Instant = Clock.System.now()): Moment {
        val local = now.toLocalDateTime(ZONE)
        // DayOfWeek starts at MONDAY, so `ordinal` matches the array index. Swift Calendar
        // uses Sunday as 1 and would need conversion.
        return Moment(
            day = local.dayOfWeek.ordinal,
            minutes = local.hour * 60 + local.minute,
            seconds = local.second,
        )
    }

    /** One day of the schedule, or `null` for an out-of-range index. */
    private fun dayAt(hours: OpeningHours, index: Int): DayHours? = hours.getOrNull(index)

    /**
     * Check if the venue is open at `now`, including overnight ranges and spillover from
     * the previous day.
     */
    fun isOpenByHours(hours: OpeningHours?, now: Instant = Clock.System.now()): Boolean {
        if (hours.isNullOrEmpty()) return false
        val (day, minutes, _) = nowInGuadalajara(now)

        fun ranges(d: DayHours?) = if(d == null || d.closed) emptyList() else
            d.intervals?.map { it.open to it.close } ?: listOf(d.open to d.close)
        for((open, close) in ranges(dayAt(hours,day))) {
            val o=toMinutes(open) ?: continue; val c=toMinutes(close) ?: continue
            if(c>o && minutes>=o && minutes<c || c<o && minutes>=o) return true
        }
        for((open,close) in ranges(dayAt(hours,(day+6)%7))) {
            val o=toMinutes(open) ?: continue; val c=toMinutes(close) ?: continue
            if(c<o && minutes<c) return true
        }

        return false
    }

    /**
     * Effective status precedence: use the raw `status` without a schedule, use an active
     * override when a schedule exists, or compute status from the schedule in Guadalajara
     * time.
     */
    fun effectiveStatus(venue: Venue, now: Instant = Clock.System.now()): VenueStatus {
        if (venue.openingHours.isNullOrEmpty()) return venue.status

        val override = venue.statusOverride
        if (override != null && isOverrideLive(venue.statusOverrideUntil, now)) return override

        return if (isOpenByHours(venue.openingHours, now)) VenueStatus.OPEN else VenueStatus.CLOSED
    }

    /** A manual override is active while `until` is strictly greater than the current time. */
    fun hasActiveOverride(venue: Venue, now: Instant = Clock.System.now()): Boolean =
        venue.statusOverride != null && isOverrideLive(venue.statusOverrideUntil, now)

    private fun isOverrideLive(until: String?, now: Instant): Boolean {
        val deadline = parseInstantOrNull(until) ?: return false
        return deadline > now
    }

    /**
     * Sanitize incoming hours by padding to seven days and discarding invalid values. An
     * empty input returns `null` and leaves status manual. Ports `parseOpeningHours`.
     */
    fun sanitize(raw: OpeningHours?): OpeningHours? {
        if (raw.isNullOrEmpty()) return null
        return List(7) { i ->
            val day = raw.getOrNull(i)
            if (day == null) {
                DayHours(closed = true, open = "09:00", close = "18:00")
            } else {
                DayHours(
                    closed = day.closed,
                    open = day.open.ifBlank { "09:00" },
                    close = day.close.ifBlank { "18:00" },
                    intervals = day.intervals,
                )
            }
        }
    }

    /** Short hours label for today: "Hoy 9:00–18:00" or "Cerrado hoy". */
    fun todayHoursLabel(hours: OpeningHours?, now: Instant = Clock.System.now()): String {
        if (hours.isNullOrEmpty()) return "Cerrado hoy"
        val day = dayAt(hours, nowInGuadalajara(now).day)
        if (day == null || day.closed) return "Cerrado hoy"
        return "Hoy " + (day.intervals?.joinToString(" / ") { "${it.open}–${it.close}" } ?: "${day.open}–${day.close}")
    }

    /**
     * Milliseconds until the next minute boundary in Guadalajara. The ticker uses this to
     * update status on time without drifting.
     */
    fun millisUntilNextMinute(now: Instant = Clock.System.now()): Long {
        val seconds = nowInGuadalajara(now).seconds
        return ((60 - seconds).coerceAtLeast(1)).toLong() * 1_000L
    }
}

/** Tolerant ISO timestamp parser. Returns `null` if parsing fails. */
internal fun parseInstantOrNull(iso: String?): Instant? {
    val value = iso?.trim()
    if (value.isNullOrEmpty()) return null
    return try {
        Instant.parse(value)
    } catch (_: IllegalArgumentException) {
        null
    }
}
