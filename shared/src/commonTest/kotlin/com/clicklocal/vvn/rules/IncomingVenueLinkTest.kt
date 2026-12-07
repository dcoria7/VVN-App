package com.clicklocal.vvn.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class IncomingVenueLinkTest {
    @Test fun parsesCampaignWithoutKeepingOtherParameters() {
        val link = IncomingVenueLink.parse("https://vivevallenorte.com/venue/cafe/?utm_source=instagram&utm_campaign=apertura&utm_medium=social&secret=private#promo")!!
        assertEquals("/venue/cafe", link.path)
        assertEquals("instagram", link.source)
        assertEquals("apertura", link.campaign)
        assertFalse(link.encode().contains("private"))
        assertNull(IncomingVenueLink.parse("https://vivevallenorte.com/venue/cafe")!!.source)
    }

    @Test fun acceptsCanonicalAndPreviouslySharedHosts() {
        for (host in listOf("www.vivevallenorte.com", "vivevallenorte.com")) {
            val link = IncomingVenueLink.parse("https://$host/venue/cafe?utm_source=vvn_ios&promo=x#menu")!!
            assertEquals("/venue/cafe", link.path)
            assertEquals("vvn_ios", link.source)
            assertFalse(link.encode().contains("promo"))
        }
    }

    @Test fun rejectsUntrustedOrAmbiguousLinks() {
        for (url in listOf(
            "https://evil.com/venue/cafe", "http://vivevallenorte.com/venue/cafe",
            "http://www.vivevallenorte.com/venue/cafe", "https://www.vivevallenorte.com.evil.com/venue/cafe",
            "https://www.vivevallenorte.com@evil.com/venue/cafe", "https://user@www.vivevallenorte.com/venue/cafe",
            "https://www.vivevallenorte.com:444/venue/cafe", "https://www.vivevallenorte.com/venue/%2Fadmin",
            "https://vivevallenorte.com.evil.com/venue/cafe", "https://user@vivevallenorte.com/venue/cafe",
            "https://vivevallenorte.com:444/venue/cafe", "https://vivevallenorte.com/venue/",
            "https://vivevallenorte.com/venue/cafe/extra", "https://vivevallenorte.com/venue/%2Fadmin",
            "https://vivevallenorte.com/venue/..", "https://vivevallenorte.com/contacto",
        )) assertNull(IncomingVenueLink.parse(url), url)
    }
}
