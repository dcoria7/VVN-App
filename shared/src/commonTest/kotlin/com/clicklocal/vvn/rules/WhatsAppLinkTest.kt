package com.clicklocal.vvn.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class WhatsAppLinkTest {
    @Test fun keepsBusinessLinkAndMessageUnchanged() {
        val link = "https://wa.me/523328107239?text=Hola%2C%20los%20vi%20en%20Vive%20Valle%20Norte"
        assertEquals(link, ExternalLinks.whatsAppLink(link))
    }

    @Test fun recognizesWhatsAppHosts() {
        listOf(
            "wa.me/523328107239",
            "https://WA.me/523328107239",
            "https://api.whatsapp.com/send?phone=523328107239&text=Hola",
            "https://wa.link/abc123",
        ).forEach { assertNotNull(ExternalLinks.whatsAppLink(it), it) }
    }

    @Test fun rejectsRegularSitesAndLookalikes() {
        listOf(
            null,
            "",
            "https://www.aurahomemx.com",
            "https://wa.me.ejemplo.com/523328107239",
            "https://ejemplo.com/?u=https://wa.me/523328107239",
            "http://wa.me/523328107239",
            "https://wa.me@ejemplo.com/",
        ).forEach { assertNull(ExternalLinks.whatsAppLink(it), it) }
    }
}
