package com.clicklocal.vvn.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WhatsAppPhoneTest {

    @Test
    fun `las siete ramas de formato mexicano`() {
        // 1. Local Mexican number (10 digits) becomes +52
        assertEquals("523312345678", WhatsAppPhone.normalize("3312345678"))
        // 2. Mexican domestic dialing (1 + 10 digits) becomes +52
        assertEquals("523312345678", WhatsAppPhone.normalize("13312345678"))
        // 3. Legacy Mexican WhatsApp prefix (+521) becomes +52
        assertEquals("523312345678", WhatsAppPhone.normalize("5213312345678"))
        // 4. Already formatted as 52 + 10 digits
        assertEquals("523312345678", WhatsAppPhone.normalize("523312345678"))
        // 5. For 12 manually entered digits without 52, keep the first 10
        assertEquals("528712659594", WhatsAppPhone.normalize("871265959442"))
        // 6. Another country's international format (Spain: 11 digits, does not start with
        // 1)
        assertEquals("34911223344", WhatsAppPhone.normalize("34911223344"))
        // 7. International 00 prefix
        assertEquals("523312345678", WhatsAppPhone.normalize("00523312345678"))
    }

    @Test
    fun `la puntuacion y los espacios de la captura no estorban`() {
        assertEquals("523312345678", WhatsAppPhone.normalize("(33) 1234-5678"))
        assertEquals("523312345678", WhatsAppPhone.normalize("+52 33 1234 5678"))
        assertEquals("523312345678", WhatsAppPhone.normalize(" 33.1234.5678 "))
    }

    @Test
    fun `lo que no alcanza para un numero da nulo`() {
        assertNull(WhatsAppPhone.normalize(null))
        assertNull(WhatsAppPhone.normalize(""))
        assertNull(WhatsAppPhone.normalize("   "))
        assertNull(WhatsAppPhone.normalize("sin teléfono"))
        assertNull(WhatsAppPhone.normalize("331234567"))   // Nine digits
        assertNull(WhatsAppPhone.normalize("12345"))
    }

    @Test
    fun `un numero de EEUU se convierte en mexicano igual que en la web`() {
        // +1 415 555 2671 is 11 digits starting with 1. The Mexican domestic branch runs
        // first and returns +52 415 555 2671, a different number.
        //
        // Preserve this known web behavior so both clients open the same chat. It does not
        // affect VVN's Mexican venues. Fix the web implementation first and then update the
        // golden fixtures.
        assertEquals("524155552671", WhatsAppPhone.normalize("14155552671"))
    }

    @Test
    fun `arma las dos urls que necesita la ficha`() {
        assertEquals("https://wa.me/523312345678", WhatsAppPhone.chatUrl("3312345678"))
        assertEquals("whatsapp://send?phone=523312345678", WhatsAppPhone.deepLink("3312345678"))
        assertNull(WhatsAppPhone.chatUrl("nada"))
    }
}
