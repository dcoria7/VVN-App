package com.clicklocal.vvn.rules

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * El contrato es `` `$${Number(v).toLocaleString("es-MX")}` `` de la web:
 * agrupación con coma, punto decimal, mínimo 0 y máximo 3 decimales.
 *
 * Los casos con centavos son los que importan: cada cliente los pintaba distinto
 * (la web `$129.5`, iOS `$129.50`, Android `$129`), y estos tests son lo que
 * evita que vuelvan a separarse.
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
        // El bug de Android: toLong() se comía los 50 centavos.
        assertEquals("$129.5", Money.format(129.5))
        assertEquals("$0.99", Money.format(0.99))
        assertEquals("$1.05", Money.format(1.05))
    }

    @Test
    fun `no se rellena con ceros a la derecha`() {
        // El bug de iOS: el NumberFormatter de moneda pintaba "$129.50".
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
        // 129.5 en Double es 129.4999…; un truncado ingenuo da "$129.499".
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
        // No debería llegar un precio negativo, pero el formateador anterior de
        // Android producía "-,129" al invertir el string con el signo dentro.
        assertEquals("-$129", Money.format(-129.0))
        assertEquals("-$1,250.5", Money.format(-1250.5))
    }
}
