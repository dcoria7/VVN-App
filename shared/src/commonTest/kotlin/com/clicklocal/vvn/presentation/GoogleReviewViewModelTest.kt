package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.*
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.GoogleReviewLink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class GoogleReviewViewModelTest {
    private val url = "https://g.page/r/abc/review"
    private val pro = Venue("v", "V", fraccionamientoId = "zone", isPremium = true, googleReviewUrl = url)

    @Test fun buttonFollowsLatestProState() = runTest {
        var venue = pro
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun venueDetail(id: String) = VenueDetailPayload(venue)
        }
        val repository = VvnRepository(source, StandardTestDispatcher(testScheduler), analyticsEnabled = false)
        val model = VenueDetailViewModel(repository, scope = backgroundScope)
        assertNull(model.googleReviewOpened())
        model.load("v"); runCurrent()
        assertEquals(url, model.googleReviewOpened())
        venue = pro.copy(isPremium = false)
        model.retry(); runCurrent()
        assertNull(model.state.value.googleReviewUrl)
        assertNull(model.googleReviewOpened())
    }

    @Test fun onlyPremiumVvnVenuesShowTheButton() {
        assertEquals(url, GoogleReviewLink.of(pro))
        assertNull(GoogleReviewLink.of(pro.copy(googleReviewUrl = null)))
        assertNull(GoogleReviewLink.of(pro.copy(fraccionamientoId = null)))
        // A standalone venue is unrestricted (`is_pro`) without paying for Pro.
        assertNull(GoogleReviewLink.of(pro.copy(isPremium = false, isPro = true)))
    }

    @Test fun acceptsOnlyGoogleHttpsLinks() {
        for (ok in listOf(url, "https://maps.app.goo.gl/x", "https://search.google.com/local/writereview?placeid=a", "https://www.google.com/maps/place/x")) {
            assertEquals(ok, GoogleReviewLink.normalize(" $ok "))
        }
        for (bad in listOf(null, "", "g.page/r/a", "http://g.page/r/a", "https://g.page.attacker.test/a", "https://user:pass@g.page/a", "https://g.page:444/a", "javascript:alert(1)")) {
            assertNull(GoogleReviewLink.normalize(bad), "$bad")
        }
    }
}
