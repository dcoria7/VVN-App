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
        // Deprioritized last, featured first, open first, then by name.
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
        // Raw lowercase sorting would put "Á" (U+00C1) after "b".
        assertEquals(listOf("a", "b"), VenueSort.sourceOrder(venues).map { it.id })
    }

    @Test
    fun `premium primero conservando el orden de entrada`() {
        // Stable sorting preserves input order within each tier so non-Pro listings cannot
        // swap places between loads.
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
        // The raw status says open, but the schedule puts this venue in the closed group.
        val mienteAbierto = T.venue(
            id = "miente",
            status = VenueStatus.OPEN,
            openingHours = T.onlyDay(0, "18:00", "20:00"),
        )
        // The raw status says closed, but the schedule says the venue is open.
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
