package com.clicklocal.vvn.repository

import com.clicklocal.vvn.data.*
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.presentation.VenueDetailViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class VenueViewAnalyticsTest {
    @Test
    fun onlyVenueViewsAreEnabledWhileOtherGeneralEventsStayPaused() = runTest {
        val source = RecordingSource()
        val repository = VvnRepository(source, StandardTestDispatcher(testScheduler),
            analyticsEnabled = false, venueViewsEnabled = true)
        with(repository.analytics) {
            appOpened()
            tabSelected("hoy")
            search("café", "zona", false)
            venueContact("venue", "whatsapp")
            venueContact("venue", "website")
            deliveryOpened("venue", "uber_eats")
            googleReviewOpened("venue")
            promotionViews(listOf("promo"))
            promotionCopied("promo")
            featuredShown("placement", "venue")
            featuredOpened("placement", "venue")
            sponsoredShown("campaign")
            sponsoredDetailOpened("campaign")
            sponsoredClicked("campaign")
            venueView("venue")
        }
        runCurrent()
        assertEquals(listOf("venue:view:venue"), source.calls)
    }

    @Test
    fun sharedLinkAndInAppNavigationCountTheSameLoadedDetailWithoutExtraLinkEvent() = runTest {
        val source = RecordingSource()
        val repository = VvnRepository(source, StandardTestDispatcher(testScheduler),
            analyticsEnabled = false, venueViewsEnabled = true)
        val preferences = InMemoryPreferences()
        assertNull(repository.resolveVenueLink("https://www.vivevallenorte.com/venue/missing", preferences).valueOrNull())
        val id = repository.resolveVenueLink("https://www.vivevallenorte.com/venue/cafe?utm_source=vvn_ios", preferences).valueOrNull()
        assertNotNull(id)
        runCurrent()
        assertEquals(emptyList(), source.calls)

        val linked = VenueDetailViewModel(repository, scope = backgroundScope)
        linked.load(id)
        runCurrent()
        linked.onAppear()
        linked.retry()
        runCurrent()
        assertEquals(listOf("venue:view:venue"), source.calls)
        linked.onDisappear()

        val tapped = VenueDetailViewModel(repository, scope = backgroundScope)
        tapped.load("venue")
        runCurrent()
        assertEquals(listOf("venue:view:venue", "venue:view:venue"), source.calls)
        tapped.onDisappear()

        val failed = VenueDetailViewModel(repository, scope = backgroundScope)
        failed.load("missing")
        runCurrent()
        assertEquals(2, source.calls.size)
        failed.onDisappear()
    }

    private class RecordingSource : VvnDataSource by FakeVvnDataSource(FixtureReader { null }), VvnWriteDataSource {
        val calls = mutableListOf<String>()
        override suspend fun resolveVenue(path: String): ResolvedVenue? =
            if (path == "missing") null else ResolvedVenue("venue", "Café", "/venue/cafe")
        override suspend fun venueDetail(id: String): VenueDetailPayload? =
            if (id == "missing") null else VenueDetailPayload(Venue(id, "Café"))
        override suspend fun recordVenueStat(venueId: String, kind: String) { calls += "venue:$kind:$venueId" }
        override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) { calls += event }
        override suspend fun trackDelivery(venueId: String, platform: String) { calls += "delivery" }
        override suspend fun trackGoogleReview(venueId: String) { calls += "google" }
        override suspend fun recordPromotionStats(ids: List<String>, kind: String): PromotionStatsResult {
            calls += "promotions"
            return PromotionStatsResult(ids.size, ids.size, 0, 100)
        }
        override suspend fun trackDiscover(event: String, placementOrCampaignId: String, venueId: String?) { calls += event }
        override suspend fun rating(venueId: String): RatingSummary? = null
        override suspend fun submitRating(venueId: String, stars: Int): RatingSummary = error("No rating expected")
    }
}
