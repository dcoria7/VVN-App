package com.clicklocal.vvn.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WhatsAppPhoneTest {

    @Test
    fun `las siete ramas de formato mexicano`() {
        // 1. MX local de 10 dígitos → +52
        assertEquals("523312345678", WhatsAppPhone.normalize("3312345678"))
        // 2. MX con marcado nacional (1 + 10) → +52
        assertEquals("523312345678", WhatsAppPhone.normalize("13312345678"))
        // 3. MX legado de WhatsApp (+521…) → +52
        assertEquals("523312345678", WhatsAppPhone.normalize("5213312345678"))
        // 4. Ya viene bien: 52 + 10 dígitos
        assertEquals("523312345678", WhatsAppPhone.normalize("523312345678"))
        // 5. Captura manual de 12 dígitos sin 52: se toman los primeros 10
        assertEquals("528712659594", WhatsAppPhone.normalize("871265959442"))
        // 6. Otro país con formato internacional (España: 11 dígitos, no empieza con 1)
        assertEquals("34911223344", WhatsAppPhone.normalize("34911223344"))
        // 7. Prefijo internacional 00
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
        assertNull(WhatsAppPhone.normalize("331234567"))   // 9 dígitos
        assertNull(WhatsAppPhone.normalize("12345"))
    }

    @Test
    fun `un numero de EEUU se convierte en mexicano igual que en la web`() {
        // +1 415 555 2671 son 11 dígitos que empiezan con "1", así que cae en la
        // rama de "marcado nacional mexicano" ANTES que en la de otros países y
        // sale como +52 415 555 2671, que es otro número.
        //
        // Es un bug de la web, portado a propósito: si el núcleo lo "arreglara",
        // la app y el sitio abrirían chats distintos para el mismo negocio. Hoy
        // no estorba porque todos los negocios de VVN son mexicanos. El arreglo
        // va en la web primero, y de ahí baja por el golden.
        assertEquals("524155552671", WhatsAppPhone.normalize("14155552671"))
    }

    @Test
    fun `arma las dos urls que necesita la ficha`() {
        assertEquals("https://wa.me/523312345678", WhatsAppPhone.chatUrl("3312345678"))
        assertEquals("whatsapp://send?phone=523312345678", WhatsAppPhone.deepLink("3312345678"))
        assertNull(WhatsAppPhone.chatUrl("nada"))
    }
}
