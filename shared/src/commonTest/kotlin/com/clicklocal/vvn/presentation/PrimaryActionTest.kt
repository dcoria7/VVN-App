package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.*
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueContact
import com.clicklocal.vvn.model.VenueContactCta
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class PrimaryActionTest {
    private val link = "https://wa.me/523328107239?text=Hola%2C%20los%20vi%20en%20Vive%20Valle%20Norte"

    private fun TestScope.actionFor(contact: VenueContact, isPro: Boolean = true): PrimaryAction {
        val venue = Venue("v", "V", fraccionamientoId = "zone", isPro = isPro, contact = contact)
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun venueDetail(id: String) = VenueDetailPayload(venue)
        }
        val repository = VvnRepository(source, StandardTestDispatcher(testScheduler), analyticsEnabled = false)
        val model = VenueDetailViewModel(repository, scope = backgroundScope)
        model.load("v"); runCurrent()
        return model.state.value.primaryAction
    }

    @Test fun businessWhatsAppLinkOpensUnchanged() = runTest {
        val contact = VenueContact(phone = "+523328107239", cta = VenueContactCta.WEBSITE, websiteUrl = link)
        assertEquals(PrimaryAction.WhatsApp(link, link), actionFor(contact))
        assertEquals(PrimaryAction.None, actionFor(contact, isPro = false))
    }

    @Test fun regularWebsiteAndPhoneKeepTheirActions() = runTest {
        assertEquals(
            PrimaryAction.Website("https://www.aurahomemx.com"),
            actionFor(VenueContact(cta = VenueContactCta.WEBSITE, websiteUrl = "https://www.aurahomemx.com")),
        )
        assertEquals(
            PrimaryAction.WhatsApp("https://wa.me/523328107239", "whatsapp://send?phone=523328107239"),
            actionFor(VenueContact(phone = "3328107239", cta = VenueContactCta.WHATSAPP, websiteUrl = link)),
        )
    }
}
