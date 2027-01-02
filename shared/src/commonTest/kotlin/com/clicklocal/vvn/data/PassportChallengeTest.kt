package com.clicklocal.vvn.data

import kotlin.test.Test
import kotlin.test.assertEquals

class PassportChallengeTest {
    private fun challenge(venueId: String?, target: Int, progress: Int, venues: List<PassportVenue> = emptyList()) =
        PassportChallenge(
            id = "reto", venueId = venueId, title = "Reto", condition = "Compra", reward = "Premio",
            target = target, endsOn = "2026-12-31", rewardVenue = "Negocio", progress = progress,
            redeemed = false, venues = venues,
        )

    @Test
    fun generalPassportStampsVenues() {
        val venues = listOf(PassportVenue("a", "A", true), PassportVenue("b", "B", false))
        assertEquals(venues, challenge(null, target = 2, progress = 1, venues = venues).coverStamps)
    }

    @Test
    fun compactRowDrawsDotsUpToFiveStamps() {
        assertEquals(true, challenge(null, target = 5, progress = 1).showsProgressDots)
        assertEquals(false, challenge(null, target = 6, progress = 1).showsProgressDots)
    }

    @Test
    fun businessPassportStampsPurchases() {
        val stamps = challenge("negocio", target = 3, progress = 2,
            venues = listOf(PassportVenue("negocio", "Negocio", false))).coverStamps
        assertEquals(listOf("Compra 1", "Compra 2", "Compra 3"), stamps.map { it.name })
        assertEquals(listOf(true, true, false), stamps.map { it.stamped })
        assertEquals(3, stamps.map { it.id }.toSet().size)
    }
}
