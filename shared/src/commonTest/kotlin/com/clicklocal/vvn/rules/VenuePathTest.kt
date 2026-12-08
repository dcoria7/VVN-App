package com.clicklocal.vvn.rules

import io.ktor.http.Url
import io.ktor.http.encodedPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VenuePathTest {

    @Test
    fun `el slug quita acentos y colapsa separadores`() {
        assertEquals("panaderia-la-espiga", VenuePath.slugify("Panadería La Espiga"))
        assertEquals("cafe-nunez", VenuePath.slugify("Café Núñez"))
        assertEquals("don-pepe", VenuePath.slugify("  Don   Pepe  "))
        assertEquals("tacos-el-guero", VenuePath.slugify("Tacos “El Güero”"))
        assertEquals("24-7", VenuePath.slugify("24/7"))
    }

    @Test
    fun `un nombre sin letras ni numeros da slug vacio`() {
        assertEquals("", VenuePath.slugify("¡!¿?"))
        assertEquals("", VenuePath.slugify("   "))
    }

    @Test
    fun `la ruta web cae al id cuando no hay slug usable`() {
        assertEquals("/venue/panaderia-la-espiga", VenuePath.webPath("abc-123", "Panadería La Espiga"))
        assertEquals("/venue/abc-123", VenuePath.webPath("abc-123", null))
        assertEquals("/venue/abc-123", VenuePath.webPath("abc-123", "   "))
        assertEquals("/venue/abc-123", VenuePath.webPath("abc-123", "¡!"))
    }

    @Test
    fun `la url de compartir usa el dominio de VVN`() {
        assertEquals(
            "https://www.vivevallenorte.com/venue/don-pepe",
            VenuePath.shareUrl("abc", "Don Pepe"),
        )
    }

    @Test
    fun `compartir distingue plataforma ambiente y contenido`() {
        val original = "https://vivevallenorte.com/venue/don-pepe?utm_source=anterior&ref=x%2By#ofertas"
        val ios = Url(VenuePath.attributedShareUrl(original, "ios", staging = false, promotion = false))
        val android = Url(VenuePath.attributedShareUrl(original, "android", staging = true, promotion = true))

        assertEquals("www.vivevallenorte.com", ios.host)
        assertEquals("www.vivevallenorte.com", android.host)
        assertEquals("/venue/don-pepe", ios.encodedPath)
        assertEquals("x+y", ios.parameters["ref"])
        assertEquals("ofertas", ios.fragment)
        assertEquals(listOf("vvn_ios"), ios.parameters.getAll("utm_source"))
        assertEquals("share", ios.parameters["utm_medium"])
        assertEquals("venue", ios.parameters["utm_content"])
        assertEquals("vvn_android_staging", android.parameters["utm_source"])
        assertEquals("promotion", android.parameters["utm_content"])
    }

    @Test
    fun `solo se etiquetan enlaces de fichas de VVN`() {
        for (url in listOf("", "https://ejemplo.com/venue/cafe", "https://vivevallenorte.com/contacto",
            "https://www.vivevallenorte.com.evil.com/venue/cafe", "https://user@www.vivevallenorte.com/venue/cafe",
            "http://www.vivevallenorte.com/venue/cafe", "https://www.vivevallenorte.com:444/venue/cafe")) {
            assertEquals(url, VenuePath.attributedShareUrl(url, "ios", staging = false, promotion = true))
        }
    }

    @Test
    fun `el dominio canonico tambien conserva parametros de compartir`() {
        val url = Url(VenuePath.attributedShareUrl(
            "https://www.vivevallenorte.com/venue/cafe?ref=x&promo=oferta#menu",
            "ios", staging = false, promotion = true))
        assertEquals("www.vivevallenorte.com", url.host)
        assertEquals("x", url.parameters["ref"])
        assertEquals("oferta", url.parameters["promo"])
        assertEquals("menu", url.fragment)
        assertEquals("promotion", url.parameters["utm_content"])
    }

    @Test
    fun `reconoce uuids`() {
        assertTrue(VenuePath.isUuid("61a3a25e-76f2-43d3-86b6-5d014a98935d"))
        assertFalse(VenuePath.isUuid("no-soy-un-uuid"))
        assertFalse(VenuePath.isUuid("panaderia-la-espiga"))
    }

    @Test
    fun `extrae el id corto de un segmento cuando lo trae`() {
        assertEquals("1a2b3c4d", VenuePath.parseShortId("panaderia-1a2b3c4d"))
        assertNull(VenuePath.parseShortId("panaderia-la-espiga"))
    }
}
