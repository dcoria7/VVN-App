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
 * Horario de atención y estado automático abierto/cerrado.
 * Puerto de `src/lib/venue-hours.ts` del repo web.
 *
 * Las trampas, todas reales y todas cubiertas por tests:
 *
 *  - El índice 0 del arreglo es **LUNES**, no domingo.
 *  - "Ahora" se calcula **siempre** en `America/Mexico_City`, nunca con el reloj
 *    del dispositivo ni en UTC. Un vecino de viaje debe ver el estado correcto.
 *  - El cierre es **exclusivo**: abierto si `open <= ahora < close`.
 *  - `close < open` significa que **cruza medianoche**. No hay bandera: se infiere.
 *  - `close == open` significa **CERRADO**, no 24 horas.
 *  - Hay **spillover** del día anterior: si ayer cruzaba medianoche y ahora es
 *    antes de su `close`, el negocio sigue abierto.
 */
object VenueHours {

    /** Zona del negocio. Fija: el horario está capturado en hora de Guadalajara. */
    val ZONE: TimeZone = TimeZone.of("America/Mexico_City")

    /** Etiquetas de los días, índice 0=Lunes … 6=Domingo (orden del arreglo). */
    val DAY_LABELS: List<String> = listOf(
        "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo",
    )

    private val HHMM = Regex("""^(\d{1,2}):(\d{2})$""")

    /** Horario por defecto al activarlo: todos los días 9–20. */
    fun defaultOpeningHours(): OpeningHours =
        List(7) { DayHours(closed = false, open = "09:00", close = "20:00") }

    /** "HH:mm" → minutos desde medianoche. `null` si el formato es inválido. */
    fun toMinutes(hhmm: String?): Int? {
        val match = HHMM.matchEntire(hhmm?.trim().orEmpty()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    /** Momento actual en Guadalajara. */
    data class Moment(
        /** 0=Lunes … 6=Domingo, el mismo índice que el arreglo de horarios. */
        val day: Int,
        /** Minutos transcurridos del día. */
        val minutes: Int,
        val seconds: Int,
    )

    fun nowInGuadalajara(now: Instant = Clock.System.now()): Moment {
        val local = now.toLocalDateTime(ZONE)
        // DayOfWeek es un enum que arranca en MONDAY, así que `ordinal` ya es el
        // índice del arreglo (0=lunes). En Swift habría que remapear a mano
        // porque Calendar devuelve 1=domingo; aquí no, y por eso vive en el núcleo.
        return Moment(
            day = local.dayOfWeek.ordinal,
            minutes = local.hour * 60 + local.minute,
            seconds = local.second,
        )
    }

    /** Un día del arreglo. `null` si el índice no existe. */
    private fun dayAt(hours: OpeningHours, index: Int): DayHours? = hours.getOrNull(index)

    /**
     * ¿El negocio está abierto según su horario en el instante `now`?
     * Contempla rangos que cruzan medianoche y el spillover del día anterior.
     */
    fun isOpenByHours(hours: OpeningHours?, now: Instant = Clock.System.now()): Boolean {
        if (hours.isNullOrEmpty()) return false
        val (day, minutes, _) = nowInGuadalajara(now)

        // Rango de hoy.
        val today = dayAt(hours, day)
        if (today != null && !today.closed) {
            val openAt = toMinutes(today.open)
            val closeAt = toMinutes(today.close)
            if (openAt != null && closeAt != null) {
                when {
                    // Rango normal dentro del mismo día; el cierre es exclusivo.
                    closeAt > openAt -> if (minutes >= openAt && minutes < closeAt) return true
                    // Cruza medianoche: hoy abre desde `openAt` hasta las 24:00.
                    closeAt < openAt -> if (minutes >= openAt) return true
                    // closeAt == openAt → rango de longitud cero: cerrado.
                }
            }
        }

        // Spillover: ayer cruzaba medianoche y el rango sigue vigente de madrugada.
        val prev = dayAt(hours, (day + 6) % 7)
        if (prev != null && !prev.closed) {
            val openAt = toMinutes(prev.open)
            val closeAt = toMinutes(prev.close)
            if (openAt != null && closeAt != null && closeAt < openAt && minutes < closeAt) {
                return true
            }
        }

        return false
    }

    /**
     * Estado efectivo del negocio. La precedencia importa:
     *  1. Sin horario → gana la columna `status` cruda (lo mueve el bot a mano).
     *  2. Con horario y override **vigente** → gana el override.
     *  3. En otro caso → se calcula del horario y la hora de Guadalajara.
     */
    fun effectiveStatus(venue: Venue, now: Instant = Clock.System.now()): VenueStatus {
        if (venue.openingHours.isNullOrEmpty()) return venue.status

        val override = venue.statusOverride
        if (override != null && isOverrideLive(venue.statusOverrideUntil, now)) return override

        return if (isOpenByHours(venue.openingHours, now)) VenueStatus.OPEN else VenueStatus.CLOSED
    }

    /** ¿El override manual sigue vigente? El corte es **exclusivo**: `until > ahora`. */
    fun hasActiveOverride(venue: Venue, now: Instant = Clock.System.now()): Boolean =
        venue.statusOverride != null && isOverrideLive(venue.statusOverrideUntil, now)

    private fun isOverrideLive(until: String?, now: Instant): Boolean {
        val deadline = parseInstantOrNull(until) ?: return false
        return deadline > now
    }

    /**
     * Sanea un horario que llega de la red: rellena a 7 días y descarta formas
     * inválidas. Vacío → `null` (= sin horario, estado manual).
     * Puerto de `parseOpeningHours`.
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
                )
            }
        }
    }

    /** Texto corto del horario de hoy: "Hoy 9:00–18:00" o "Cerrado hoy". */
    fun todayHoursLabel(hours: OpeningHours?, now: Instant = Clock.System.now()): String {
        if (hours.isNullOrEmpty()) return "Cerrado hoy"
        val day = dayAt(hours, nowInGuadalajara(now).day)
        if (day == null || day.closed) return "Cerrado hoy"
        return "Hoy ${day.open}–${day.close}"
    }

    /**
     * Cuántos milisegundos faltan para que el estado **pueda** cambiar: el inicio
     * del próximo minuto en Guadalajara. Es lo que usa el ticker de la UI para
     * recalcular en el borde del minuto en vez de cada 60 s a la deriva.
     */
    fun millisUntilNextMinute(now: Instant = Clock.System.now()): Long {
        val seconds = nowInGuadalajara(now).seconds
        return ((60 - seconds).coerceAtLeast(1)).toLong() * 1_000L
    }
}

/** Parseo tolerante de una marca de tiempo ISO. `null` si no se puede. */
internal fun parseInstantOrNull(iso: String?): Instant? {
    val value = iso?.trim()
    if (value.isNullOrEmpty()) return null
    return try {
        Instant.parse(value)
    } catch (_: IllegalArgumentException) {
        null
    }
}
