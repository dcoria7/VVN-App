package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.DailyUpdate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class VenueFreshnessTest {
    private val now = Instant.parse("2026-11-27T18:00:00Z")
    @Test fun usesNewestInformationIncludingDailyUpdate() {
        val venue = Venue("v", "Venue", updatedAt = "2026-11-20T18:00:00Z", statusUpdatedAt = "2026-11-25T18:00:00Z",
            dailyUpdate = DailyUpdate(updatedAt = "2026-11-27T17:35:00Z"))
        assertEquals("Actualizado hace 25 min", venueUpdatedLabel(venue, now))
        assertEquals("Actualizado hace 2 d", venueUpdatedLabel(venue.copy(dailyUpdate = null), now))
    }
    @Test fun respectsHourAndDayBoundaries() {
        assertEquals("Actualizado hace 1 h", venueUpdatedLabel(Venue("v", "V", updatedAt = "2026-11-27T17:00:00Z"), now))
        assertEquals("Actualizado hace 1 d", venueUpdatedLabel(Venue("v", "V", updatedAt = "2026-11-26T18:00:00Z"), now))
    }
    @Test fun invalidDatesAreIgnoredAndFutureDoesNotProduceNegativeAge() {
        assertNull(venueUpdatedLabel(Venue("v", "V", updatedAt = "invalid"), now))
        assertEquals("Actualizado hace 0 min", venueUpdatedLabel(Venue("v", "V", updatedAt = "2026-11-28T18:00:00Z"), now))
    }
}
