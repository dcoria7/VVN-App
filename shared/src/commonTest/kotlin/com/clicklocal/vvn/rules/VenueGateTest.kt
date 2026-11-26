package com.clicklocal.vvn.rules

import com.clicklocal.vvn.T
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VenueGateTest {

    @Test
    fun `la matriz de capado de las tres filas del SPEC`() {
        // ClickLocal general: no se capa (y no sale en estas apps).
        val general = T.venue(fraccionamientoId = null, plazaId = null)
        assertFalse(VenueGate.isVvn(general))
        assertFalse(VenueGate.isFichaLocked(general))
        assertTrue(VenueGate.isPro(general))

        // Suelto del coto (Oxxo, farmacia): NO se capa. Es la fila en la que las
        // dos reglas de la web divergían.
        val suelto = T.venue(fraccionamientoId = "f1", plazaId = null, isPremium = false)
        assertTrue(VenueGate.isVvn(suelto))
        assertFalse(VenueGate.isFichaLocked(suelto))
        assertTrue(VenueGate.isPro(suelto))

        // Local de plaza sin pagar: capado.
        val localCapado = T.venue(fraccionamientoId = "f1", plazaId = "p1", isPremium = false)
        assertTrue(VenueGate.isFichaLocked(localCapado))
        assertFalse(VenueGate.isPro(localCapado))

        // Local de plaza que ya paga: completo.
        val localPro = T.venue(fraccionamientoId = "f1", plazaId = "p1", isPremium = true)
        assertFalse(VenueGate.isFichaLocked(localPro))
        assertTrue(VenueGate.isPro(localPro))
    }

    @Test
    fun `is_pro del servidor manda sobre el calculo local`() {
        // La API resuelve la regla comercial para que cambiarla no exija publicar
        // una versión nueva de la app: si viene, se respeta tal cual.
        val capadoPeroServidorDicePro =
            T.venue(plazaId = "p1", isPremium = false, isPro = true)
        assertTrue(VenueGate.isPro(capadoPeroServidorDicePro))

        val sueltoPeroServidorDiceCapado =
            T.venue(plazaId = null, isPremium = false, isPro = false)
        assertFalse(VenueGate.isPro(sueltoPeroServidorDiceCapado))
    }
}
