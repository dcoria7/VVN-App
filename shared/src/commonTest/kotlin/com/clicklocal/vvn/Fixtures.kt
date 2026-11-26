package com.clicklocal.vvn

import com.clicklocal.vvn.model.DayHours
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueStatus
import kotlin.time.Instant

/**
 * Ayudas de test.
 *
 * Todos los instantes son explícitos y en UTC. México no observa horario de
 * verano desde 2022, así que `America/Mexico_City` es UTC-6 todo el año y la
 * conversión en los tests es una resta de 6 horas.
 *
 *   2026-10-19T15:00Z → lunes   09:00 local (índice de día 0)
 *   2026-10-19T02:00Z → domingo 20:00 local (índice 6)
 *   2026-10-20T04:30Z → lunes   22:30 local (índice 0)
 */
object T {
    /** Lunes 09:00 en Guadalajara. */
    val MON_09 = Instant.parse("2026-10-19T15:00:00Z")
    /** Lunes 22:30 en Guadalajara. */
    val MON_2230 = Instant.parse("2026-10-20T04:30:00Z")
    /** Lunes 01:00 en Guadalajara (madrugada: zona de spillover). */
    val MON_0100 = Instant.parse("2026-10-19T07:00:00Z")
    /** Domingo 20:00 en Guadalajara. */
    val SUN_20 = Instant.parse("2026-10-19T02:00:00Z")
    /** Sábado 14:00 en Guadalajara. */
    val SAT_14 = Instant.parse("2026-10-24T20:00:00Z")

    fun closedAllWeek(): List<DayHours> = List(7) { DayHours(closed = true) }

    /** Horario con un solo día configurado; el resto cerrado. */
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
