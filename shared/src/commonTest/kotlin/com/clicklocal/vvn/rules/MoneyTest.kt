package com.clicklocal.vvn.rules

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Match the web's `toLocaleString("es-MX")`: comma grouping, decimal point, and zero to
 * three decimal places. Fractional prices used to differ across the website, iOS and
 * Android.
 */
class MoneyTest {

    @Test
    fun `un entero va sin decimales`() {
        assertEquals("$129", Money.format(129.0))
        assertEquals("$0", Money.format(0.0))
        assertEquals("$45", Money.format(45.0))
    }

    @Test
    fun `los centavos no se truncan`() {
        // Android's old toLong() formatting dropped the 50 cents.
        assertEquals("$129.5", Money.format(129.5))
        assertEquals("$0.99", Money.format(0.99))
        assertEquals("$1.05", Money.format(1.05))
    }

    @Test
    fun `no se rellena con ceros a la derecha`() {
        // The old iOS currency NumberFormatter showed "$129.50".
        assertEquals("$129.5", Money.format(129.50))
        assertEquals("$7.1", Money.format(7.10))
    }

    @Test
    fun `los miles se agrupan con coma`() {
        assertEquals("$1,250", Money.format(1250.0))
        assertEquals("$12,500", Money.format(12_500.0))
        assertEquals("$1,234,567", Money.format(1_234_567.0))
        assertEquals("$1,250.5", Money.format(1250.5))
    }

    @Test
    fun `el error de coma flotante no se filtra al texto`() {
        // Truncating the binary floating-point value can render 129.5 as "$129.499".
        assertEquals("$129.5", Money.format(129.1 + 0.4))
        assertEquals("$0.3", Money.format(0.1 + 0.2))
    }

    @Test
    fun `se corta en tres decimales como toLocaleString`() {
        assertEquals("$1.235", Money.format(1.2345))
        assertEquals("$1.234", Money.format(1.2344))
    }

    @Test
    fun `un negativo no se descompone`() {
        // A price should not be negative. The old Android formatter reversed the sign along
        // with the digits, producing "-,129".
        assertEquals("-$129", Money.format(-129.0))
        assertEquals("-$1,250.5", Money.format(-1250.5))
    }
}
