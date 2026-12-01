package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.*
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueContact
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class DeliveryViewModelTest {
    @Test fun opensOnlyConfiguredProvidersAndRespectsLatestProGate() = runTest {
        var venue = Venue("v", "V", fraccionamientoId = "zone", isPro = true,
            contact = VenueContact(didiUrl = "https://oia.didiglobal.com/test"))
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun venueDetail(id: String) = VenueDetailPayload(venue)
        }
        val repository = VvnRepository(source, StandardTestDispatcher(testScheduler), analyticsEnabled = false)
        val model = VenueDetailViewModel(repository, scope = backgroundScope)
        model.load("v"); runCurrent()
        assertEquals("https://oia.didiglobal.com/test", model.deliveryOpened("didi"))
        assertNull(model.deliveryOpened("rappi"))
        venue = venue.copy(isPro = false)
        model.retry(); runCurrent()
        assertNull(model.deliveryOpened("didi"))
    }
}
