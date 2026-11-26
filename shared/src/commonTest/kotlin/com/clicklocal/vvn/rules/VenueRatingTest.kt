package com.clicklocal.vvn.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VenueRatingTest {

    @Test
    fun `el promedio se oculta debajo de tres votos pero el conteo no`() {
        assertEquals(3, VenueRating.MIN_RATINGS_TO_SHOW)

        val dos = VenueRating.build(sum = 10, count = 2)
        assertFalse(dos.show)
        assertEquals(2, dos.count)      // el conteo sí se expone
        assertEquals(5.0, dos.avg)      // el promedio existe, pero no se muestra

        val tres = VenueRating.build(sum = 12, count = 3)
        assertTrue(tres.show)
        assertEquals(4.0, tres.avg)
    }

    @Test
    fun `sin votos no hay division por cero`() {
        val cero = VenueRating.build(sum = 0, count = 0)
        assertEquals(0.0, cero.avg)
        assertFalse(cero.show)
    }

    @Test
    fun `los valores negativos se sanean`() {
        val raro = VenueRating.build(sum = -5, count = -2)
        assertEquals(0.0, raro.avg)
        assertEquals(0, raro.count)
    }

    @Test
    fun `el promedio se formatea con un decimal`() {
        assertEquals("4.6", VenueRating.formatAvg(4.6333))
        assertEquals("5.0", VenueRating.formatAvg(5.0))
        assertEquals("4.7", VenueRating.formatAvg(4.666))
        assertEquals("0.0", VenueRating.formatAvg(0.0))
    }
}
