package com.clicklocal.vvn.rules

import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.FixtureReader
import com.clicklocal.vvn.data.ResolvedVenue
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.repository.InMemoryPreferences
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VenueLinkResolutionTest {
    @Test fun keepsFirstLinkAndUpdatesLatestOnlyAfterSuccessfulResolution() = runTest {
        var calls = 0
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun resolveVenue(path: String): ResolvedVenue? {
                calls++
                return if (path == "missing") null else ResolvedVenue("venue-id", "Café", "/venue/$path")
            }
        }
        val repo = VvnRepository(source, StandardTestDispatcher(testScheduler))
        val prefs = InMemoryPreferences()
        assertNull(repo.resolveVenueLink("https://evil.com/venue/cafe", prefs).valueOrNull())
        assertEquals(0, calls)
        assertEquals("venue-id", repo.resolveVenueLink("https://vivevallenorte.com/venue/cafe?utm_source=instagram", prefs).valueOrNull())
        val first = prefs.firstIncomingLink
        repo.resolveVenueLink("https://www.vivevallenorte.com/venue/cafe?utm_source=vvn_ios", prefs)
        val latest = prefs.latestIncomingLink
        assertEquals("instagram", kotlinx.serialization.json.Json.decodeFromString<IncomingVenueLink>(first!!).source)
        assertEquals("vvn_ios", kotlinx.serialization.json.Json.decodeFromString<IncomingVenueLink>(latest!!).source)
        repo.resolveVenueLink("https://vivevallenorte.com/venue/missing", prefs)
        assertEquals(first, prefs.firstIncomingLink)
        assertEquals(latest, prefs.latestIncomingLink)
    }
}
