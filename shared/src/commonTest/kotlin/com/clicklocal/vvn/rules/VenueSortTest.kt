package com.clicklocal.vvn.rules

import com.clicklocal.vvn.T
import com.clicklocal.vvn.model.VenueStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class VenueSortTest {

    @Test
    fun `el orden de la fuente respeta la precedencia de la query`() {
        val venues = listOf(
            T.venue(id = "oxxo", name = "Oxxo", isDeprioritized = true, status = VenueStatus.OPEN),
            T.venue(id = "zeta", name = "Zeta", status = VenueStatus.OPEN),
            T.venue(id = "alfa", name = "Alfa", status = VenueStatus.CLOSED),
            T.venue(id = "star", name = "Star", isFeatured = true, status = VenueStatus.CLOSED),
            T.venue(id = "beta", name = "Beta", status = VenueStatus.OPEN),
        )
        // despriorizado al final · destacado primero · abiertos antes · nombre
        assertEquals(
            listOf("star", "beta", "zeta", "alfa", "oxxo"),
            VenueSort.sourceOrder(venues).map { it.id },
        )
    }

    @Test
    fun `el desempate por nombre ignora acentos`() {
        val venues = listOf(
            T.venue(id = "b", name = "Bravo"),
            T.venue(id = "a", name = "Ángel"),
        )
        // Con un lowercase() crudo, "Á" (U+00C1) ordenaría después de "b".
        assertEquals(listOf("a", "b"), VenueSort.sourceOrder(venues).map { it.id })
    }

    @Test
    fun `premium primero conservando el orden de entrada`() {
        // Esto es lo que exige un sort estable: dentro de cada nivel se conserva
        // el orden que ya trae la lista. Si no fuera estable, dos negocios no
        // premium podrían intercambiarse entre cargas y la lista "bailaría".
        val venues = listOf(
            T.venue(id = "n1"),
            T.venue(id = "p1", isPremium = true),
            T.venue(id = "n2"),
            T.venue(id = "p2", isPremium = true),
            T.venue(id = "n3"),
        )
        assertEquals(
            listOf("p1", "p2", "n1", "n2", "n3"),
            VenueSort.premiumFirst(venues).map { it.id },
        )
    }

    @Test
    fun `agrupa por estado efectivo y no por la columna cruda`() {
        // La columna dice "open" pero el horario dice que está cerrado: tiene que
        // caer en el grupo de cerrados.
        val mienteAbierto = T.venue(
            id = "miente",
            status = VenueStatus.OPEN,
            openingHours = T.onlyDay(0, "18:00", "20:00"),
        )
        // La columna dice "closed" pero el horario lo tiene abierto.
        val mienteCerrado = T.venue(
            id = "abierto",
            status = VenueStatus.CLOSED,
            openingHours = T.onlyDay(0, "08:00", "20:00"),
        )
        val groups = VenueSort.group(listOf(mienteAbierto, mienteCerrado), T.MON_09)
        assertEquals(listOf("abierto"), groups.open.map { it.id })
        assertEquals(listOf("miente"), groups.closed.map { it.id })
    }

    @Test
    fun `dentro de cada grupo los premium van primero`() {
        val hours = T.onlyDay(0, "08:00", "20:00")
        val venues = listOf(
            T.venue(id = "normal", openingHours = hours),
            T.venue(id = "pro", openingHours = hours, isPremium = true),
        )
        val groups = VenueSort.group(venues, T.MON_09)
        assertEquals(listOf("pro", "normal"), groups.open.map { it.id })
        assertEquals(0, groups.closed.size)
        assertEquals(2, groups.total)
    }

    @Test
    fun `una lista vacia da grupos vacios`() {
        val groups = VenueSort.group(emptyList(), T.MON_09)
        assertEquals(0, groups.total)
        assertEquals(true, groups.isEmpty)
    }
}
