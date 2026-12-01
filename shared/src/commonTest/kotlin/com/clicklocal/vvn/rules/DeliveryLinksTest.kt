package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueContact
import com.clicklocal.vvn.presentation.VenueDetailState
import kotlin.test.*

class DeliveryLinksTest {
    @Test fun normalizesCanonicalHostsAndPreservesQuery() {
        assertEquals("https://www.ubereats.com/store/a?campaign=x", DeliveryLinks.normalize("uber_eats", " http://www.ubereats.com/store/a?campaign=x "))
        assertEquals("https://rappi.onelink.me/a", DeliveryLinks.normalize("rappi", "rappi.onelink.me/a"))
        assertNotNull(DeliveryLinks.normalize("didi", "https://www.didifood.com.mx/store/a"))
    }
    @Test fun rejectsDifferentPlatformsCredentialsAndDeceptiveHosts() {
        for (url in listOf("https://ubereats.com.attacker.test/a", "https://fakeubereats.com/a", "https://user:pass@ubereats.com/a", "javascript:alert(1)", "https://rappi.com/a", "ftp://ubereats.com/a", "")) {
            assertNull(DeliveryLinks.normalize("uber_eats", url), url)
        }
    }
    @Test fun keepsWebOrderAndAllValidLinks() {
        val contact = VenueContact(rappiUrl = "https://rappi.com/a", didiUrl = "https://didiglobal.com/a", uberEatsUrl = "https://ubereats.app.link/a")
        assertEquals(listOf("rappi", "didi", "uber_eats"), DeliveryLinks.from(contact).map { it.platform })
        val venue = Venue("v", "V", contact = contact, fraccionamientoId = "zone")
        assertEquals(3, VenueDetailState(venue = venue, isPro = true).deliveryLinks.size)
        assertTrue(VenueDetailState(venue = venue, isPro = false).deliveryLinks.isEmpty())
        assertTrue(VenueDetailState(venue = venue.copy(fraccionamientoId = null), isPro = true).deliveryLinks.isEmpty())
    }
    @Test fun supportsDeliveryWithoutPhoneOrPrimaryAction() {
        val venue = Venue("v", "V", fraccionamientoId = "z", contact = VenueContact(uberEatsUrl = "https://ubereats.com/a"))
        assertEquals("Uber Eats", VenueDetailState(venue = venue, isPro = true).deliveryLinks.single().label)
        assertTrue(DeliveryLinks.from(VenueContact(uberEatsUrl = "https://invalid.example/a")).isEmpty())
    }
}
