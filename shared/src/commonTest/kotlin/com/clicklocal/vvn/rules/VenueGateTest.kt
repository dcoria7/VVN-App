package com.clicklocal.vvn.rules

import com.clicklocal.vvn.T
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VenueGateTest {

    @Test
    fun `la matriz de capado de las tres filas del SPEC`() {
        // General ClickLocal listings are unrestricted and do not appear in these apps.
        val general = T.venue(fraccionamientoId = null, plazaId = null)
        assertFalse(VenueGate.isVvn(general))
        assertFalse(VenueGate.isFichaLocked(general))
        assertTrue(VenueGate.isPro(general))

        // A standalone venue, such as an Oxxo or a pharmacy, is unrestricted. The two web
        // rules disagreed on this case.
        val suelto = T.venue(fraccionamientoId = "f1", plazaId = null, isPremium = false)
        assertTrue(VenueGate.isVvn(suelto))
        assertFalse(VenueGate.isFichaLocked(suelto))
        assertTrue(VenueGate.isPro(suelto))

        // An unpaid shopping center venue has a limited listing.
        val localCapado = T.venue(fraccionamientoId = "f1", plazaId = "p1", isPremium = false)
        assertTrue(VenueGate.isFichaLocked(localCapado))
        assertFalse(VenueGate.isPro(localCapado))

        // A paying shopping center venue has a full listing.
        val localPro = T.venue(fraccionamientoId = "f1", plazaId = "p1", isPremium = true)
        assertFalse(VenueGate.isFichaLocked(localPro))
        assertTrue(VenueGate.isPro(localPro))
    }

    @Test
    fun `is_pro del servidor manda sobre el calculo local`() {
        // Honor the API value when supplied so the business rule can change independently
        // of app releases.
        val capadoPeroServidorDicePro =
            T.venue(plazaId = "p1", isPremium = false, isPro = true)
        assertTrue(VenueGate.isPro(capadoPeroServidorDicePro))

        val sueltoPeroServidorDiceCapado =
            T.venue(plazaId = null, isPremium = false, isPro = false)
        assertFalse(VenueGate.isPro(sueltoPeroServidorDiceCapado))
    }
}
