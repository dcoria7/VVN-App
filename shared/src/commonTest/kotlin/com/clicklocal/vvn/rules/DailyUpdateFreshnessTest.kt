package com.clicklocal.vvn.rules

import com.clicklocal.vvn.T
import com.clicklocal.vvn.model.DailyUpdate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class DailyUpdateFreshnessTest {

    private val now = Instant.parse("2026-10-19T15:00:00Z")

    @Test
    fun `la ventana es de 24 horas exactas`() {
        // Still valid after 23 hours and 59 minutes.
        assertTrue(DailyUpdateFreshness.isFresh("2026-10-18T15:01:00Z", now))
        // Exactly 24 hours is outside the strict validity window.
        assertFalse(DailyUpdateFreshness.isFresh("2026-10-18T15:00:00Z", now))
        // Expired after 25 hours.
        assertFalse(DailyUpdateFreshness.isFresh("2026-10-18T14:00:00Z", now))
    }

    @Test
    fun `sin fecha o con fecha basura no es vigente`() {
        assertFalse(DailyUpdateFreshness.isFresh(null, now))
        assertFalse(DailyUpdateFreshness.isFresh("", now))
        assertFalse(DailyUpdateFreshness.isFresh("ayer", now))
    }

    @Test
    fun `una actualizacion caducada se trata como inexistente aunque traiga datos`() {
        // The API may cache a response for 300 seconds, so the client also checks expiry.
        val vieja = T.venue().copy(
            dailyUpdate = DailyUpdate(
                text = "El menú de ayer",
                imageUrl = null,
                updatedAt = "2026-10-18T10:00:00Z",
            ),
        )
        assertNull(DailyUpdateFreshness.liveUpdateOf(vieja, now))
    }

    @Test
    fun `una actualizacion vigente con texto si se expone`() {
        val fresca = T.venue().copy(
            dailyUpdate = DailyUpdate(
                text = "Hoy hay barbacoa",
                imageUrl = null,
                updatedAt = "2026-10-19T13:00:00Z",
            ),
        )
        assertNotNull(DailyUpdateFreshness.liveUpdateOf(fresca, now))
    }

    @Test
    fun `una actualizacion vigente pero vacia no se expone`() {
        val vacia = T.venue().copy(
            dailyUpdate = DailyUpdate(text = "  ", imageUrl = null, updatedAt = "2026-10-19T13:00:00Z"),
        )
        assertNull(DailyUpdateFreshness.liveUpdateOf(vacia, now))
    }

    @Test
    fun `una actualizacion de solo imagen si cuenta`() {
        val soloFoto = T.venue().copy(
            dailyUpdate = DailyUpdate(
                text = null,
                imageUrl = "https://example.com/a.jpg",
                updatedAt = "2026-10-19T13:00:00Z",
            ),
        )
        assertNotNull(DailyUpdateFreshness.liveUpdateOf(soloFoto, now))
    }
}
