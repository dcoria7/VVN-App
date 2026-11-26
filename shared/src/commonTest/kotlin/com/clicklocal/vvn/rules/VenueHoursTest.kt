package com.clicklocal.vvn.rules

import com.clicklocal.vvn.T
import com.clicklocal.vvn.model.DayHours
import com.clicklocal.vvn.model.VenueStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class VenueHoursTest {

    // ── El índice 0 es LUNES, y "ahora" se calcula en Guadalajara ─────────────

    @Test
    fun `el indice 0 del arreglo es lunes`() {
        assertEquals(0, VenueHours.nowInGuadalajara(T.MON_09).day)
        assertEquals(6, VenueHours.nowInGuadalajara(T.SUN_20).day)
        assertEquals(5, VenueHours.nowInGuadalajara(T.SAT_14).day)
        assertEquals("Lunes", VenueHours.DAY_LABELS[0])
        assertEquals("Domingo", VenueHours.DAY_LABELS[6])
    }

    @Test
    fun `ahora se calcula en Guadalajara y no en UTC`() {
        // 15:00Z son las 09:00 en Guadalajara (UTC-6). Si se usara UTC daría 900.
        val moment = VenueHours.nowInGuadalajara(T.MON_09)
        assertEquals(9 * 60, moment.minutes)
    }

    @Test
    fun `cruzar de dia en UTC no adelanta el dia local`() {
        // 2026-10-20T04:30Z ya es martes en UTC, pero en Guadalajara sigue siendo
        // lunes 22:30. Un bug aquí abriría el negocio con el horario del día
        // equivocado todas las noches.
        val moment = VenueHours.nowInGuadalajara(T.MON_2230)
        assertEquals(0, moment.day)
        assertEquals(22 * 60 + 30, moment.minutes)
    }

    // ── Bordes del rango ─────────────────────────────────────────────────────

    @Test
    fun `el cierre es exclusivo y la apertura inclusiva`() {
        val hours = T.onlyDay(0, "09:00", "18:00")
        // Lunes 09:00 exacto: abierto (apertura inclusiva).
        assertTrue(VenueHours.isOpenByHours(hours, T.MON_09))
        // Lunes 18:00 exacto: cerrado (cierre exclusivo).
        assertFalse(VenueHours.isOpenByHours(hours, Instant.parse("2026-10-20T00:00:00Z")))
        // Lunes 17:59: abierto.
        assertTrue(VenueHours.isOpenByHours(hours, Instant.parse("2026-10-19T23:59:00Z")))
    }

    @Test
    fun `close igual a open significa cerrado y no 24 horas`() {
        val hours = T.onlyDay(0, "09:00", "09:00")
        assertFalse(VenueHours.isOpenByHours(hours, T.MON_09))
        assertFalse(VenueHours.isOpenByHours(hours, T.MON_2230))
        assertFalse(VenueHours.isOpenByHours(hours, T.MON_0100))
    }

    @Test
    fun `un dia marcado cerrado no abre aunque traiga horas`() {
        val hours = List(7) { DayHours(closed = true, open = "00:00", close = "23:59") }
        assertFalse(VenueHours.isOpenByHours(hours, T.MON_09))
    }

    @Test
    fun `horario vacio o nulo nunca esta abierto`() {
        assertFalse(VenueHours.isOpenByHours(null, T.MON_09))
        assertFalse(VenueHours.isOpenByHours(emptyList(), T.MON_09))
    }

    // ── Cruce de medianoche y spillover ──────────────────────────────────────

    @Test
    fun `un rango que cruza medianoche abre despues de la hora de apertura`() {
        // Lunes 18:00 → 02:00 del martes.
        val hours = T.onlyDay(0, "18:00", "02:00")
        assertTrue(VenueHours.isOpenByHours(hours, T.MON_2230))
        // A las 09:00 del lunes todavía no abrió.
        assertFalse(VenueHours.isOpenByHours(hours, T.MON_09))
    }

    @Test
    fun `spillover del dia anterior mantiene abierto de madrugada`() {
        // El DOMINGO (índice 6) abre 18:00 y cierra 02:00 del lunes.
        val hours = T.onlyDay(6, "18:00", "02:00")
        // Lunes 01:00: el lunes está cerrado, pero el domingo sigue corriendo.
        assertTrue(VenueHours.isOpenByHours(hours, T.MON_0100))
    }

    @Test
    fun `el spillover tambien respeta el cierre exclusivo`() {
        val hours = T.onlyDay(6, "18:00", "02:00")
        // Lunes 02:00 exacto: ya cerró.
        assertFalse(VenueHours.isOpenByHours(hours, Instant.parse("2026-10-19T08:00:00Z")))
        // Lunes 01:59: abierto.
        assertTrue(VenueHours.isOpenByHours(hours, Instant.parse("2026-10-19T07:59:00Z")))
    }

    @Test
    fun `el spillover usa el dia anterior real y no el indice menos uno`() {
        // Caso que rompe un `day - 1` ingenuo: el lunes (0) debe mirar al
        // domingo (6), no al índice -1.
        val hours = T.onlyDay(6, "20:00", "03:00")
        assertTrue(VenueHours.isOpenByHours(hours, T.MON_0100))
    }

    // ── Precedencia del estado efectivo ──────────────────────────────────────

    @Test
    fun `sin horario gana la columna status cruda`() {
        val open = T.venue(status = VenueStatus.OPEN, openingHours = null)
        val closed = T.venue(status = VenueStatus.CLOSED, openingHours = null)
        assertEquals(VenueStatus.OPEN, VenueHours.effectiveStatus(open, T.MON_09))
        assertEquals(VenueStatus.CLOSED, VenueHours.effectiveStatus(closed, T.MON_09))
    }

    @Test
    fun `con horario el status crudo se ignora`() {
        // La columna dice "abierto" pero el horario dice que no: manda el horario.
        val venue = T.venue(
            status = VenueStatus.OPEN,
            openingHours = T.onlyDay(0, "18:00", "20:00"),
        )
        assertEquals(VenueStatus.CLOSED, VenueHours.effectiveStatus(venue, T.MON_09))
    }

    @Test
    fun `un override vigente le gana al horario`() {
        val venue = T.venue(
            openingHours = T.onlyDay(0, "09:00", "18:00"),
            statusOverride = VenueStatus.CLOSED,
            statusOverrideUntil = "2026-10-19T23:00:00Z", // futuro respecto de MON_09
        )
        assertEquals(VenueStatus.CLOSED, VenueHours.effectiveStatus(venue, T.MON_09))
        assertTrue(VenueHours.hasActiveOverride(venue, T.MON_09))
    }

    @Test
    fun `un override vencido deja pasar el horario`() {
        val venue = T.venue(
            openingHours = T.onlyDay(0, "09:00", "18:00"),
            statusOverride = VenueStatus.CLOSED,
            statusOverrideUntil = "2026-10-19T14:00:00Z", // pasado respecto de MON_09
        )
        assertEquals(VenueStatus.OPEN, VenueHours.effectiveStatus(venue, T.MON_09))
        assertFalse(VenueHours.hasActiveOverride(venue, T.MON_09))
    }

    @Test
    fun `el corte del override es exclusivo`() {
        val venue = T.venue(
            openingHours = T.onlyDay(0, "09:00", "18:00"),
            statusOverride = VenueStatus.CLOSED,
            statusOverrideUntil = "2026-10-19T15:00:00Z", // exactamente MON_09
        )
        assertEquals(VenueStatus.OPEN, VenueHours.effectiveStatus(venue, T.MON_09))
    }

    @Test
    fun `un override sin fecha no aplica`() {
        val venue = T.venue(
            openingHours = T.onlyDay(0, "09:00", "18:00"),
            statusOverride = VenueStatus.CLOSED,
            statusOverrideUntil = null,
        )
        assertEquals(VenueStatus.OPEN, VenueHours.effectiveStatus(venue, T.MON_09))
    }

    @Test
    fun `una fecha de override basura no tumba el calculo`() {
        val venue = T.venue(
            openingHours = T.onlyDay(0, "09:00", "18:00"),
            statusOverride = VenueStatus.CLOSED,
            statusOverrideUntil = "mañana por la tarde",
        )
        assertEquals(VenueStatus.OPEN, VenueHours.effectiveStatus(venue, T.MON_09))
    }

    // ── Parseo y etiquetas ───────────────────────────────────────────────────

    @Test
    fun `toMinutes acepta formatos validos y rechaza el resto`() {
        assertEquals(0, VenueHours.toMinutes("00:00"))
        assertEquals(9 * 60, VenueHours.toMinutes("9:00"))
        assertEquals(23 * 60 + 59, VenueHours.toMinutes("23:59"))
        assertNull(VenueHours.toMinutes("24:00"))
        assertNull(VenueHours.toMinutes("09:60"))
        assertNull(VenueHours.toMinutes("9"))
        assertNull(VenueHours.toMinutes(""))
        assertNull(VenueHours.toMinutes(null))
    }

    @Test
    fun `sanitize rellena a siete dias y vacio da nulo`() {
        assertNull(VenueHours.sanitize(null))
        assertNull(VenueHours.sanitize(emptyList()))
        val short = VenueHours.sanitize(listOf(DayHours(false, "08:00", "20:00")))
        assertEquals(7, short?.size)
        assertEquals("08:00", short?.get(0)?.open)
        // Los días que no venían quedan cerrados, no abiertos por accidente.
        assertTrue(short?.get(1)?.closed == true)
    }

    @Test
    fun `la etiqueta de hoy usa el dia local`() {
        assertEquals("Hoy 09:00–18:00", VenueHours.todayHoursLabel(T.onlyDay(0, "09:00", "18:00"), T.MON_09))
        assertEquals("Cerrado hoy", VenueHours.todayHoursLabel(T.closedAllWeek(), T.MON_09))
        assertEquals("Cerrado hoy", VenueHours.todayHoursLabel(null, T.MON_09))
    }

    @Test
    fun `el ticker se alinea al borde del minuto`() {
        // 15:00:00Z → faltan 60 s completos.
        assertEquals(60_000L, VenueHours.millisUntilNextMinute(T.MON_09))
        // 15:00:25Z → faltan 35 s.
        assertEquals(35_000L, VenueHours.millisUntilNextMinute(Instant.parse("2026-10-19T15:00:25Z")))
    }
}
