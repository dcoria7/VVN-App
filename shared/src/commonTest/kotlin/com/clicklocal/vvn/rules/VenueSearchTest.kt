package com.clicklocal.vvn.rules

import com.clicklocal.vvn.T
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VenueSearchTest {

    @Test
    fun `normaliza acentos mayusculas y espacios`() {
        assertEquals("cafeteria", VenueSearch.normalize("Cafetería"))
        assertEquals("panaderia la espiga", VenueSearch.normalize("  Panadería   La  Espiga  "))
        assertEquals("nunez", VenueSearch.normalize("NÚÑEZ"))
        assertEquals("angel", VenueSearch.normalize("Ángel"))
    }

    @Test
    fun `el pliegue de acentos no depende de la plataforma`() {
        // The explicit folding table gives Android and iOS identical search text.
        assertEquals("aeiou", VenueSearch.normalize("áéíóú"))
        assertEquals("aeiou", VenueSearch.normalize("àèìòù"))
        assertEquals("aeiou", VenueSearch.normalize("äëïöü"))
        assertEquals("n", VenueSearch.normalize("Ñ"))
        assertEquals("c", VenueSearch.normalize("Ç"))
    }

    @Test
    fun `el match es AND por token y por subcadena`() {
        val haystack = VenueSearch.normalize("Panadería La Espiga Plaza Imperio")
        assertTrue(VenueSearch.matches("espiga", haystack))
        assertTrue(VenueSearch.matches("plaza imp", haystack))      // Prefix matching
        assertTrue(VenueSearch.matches("espiga plaza", haystack))   // Tokens in any order
        assertFalse(VenueSearch.matches("espiga taqueria", haystack)) // Require every token.
    }

    @Test
    fun `una busqueda vacia pasa todo`() {
        assertTrue(VenueSearch.matches("", "lo que sea"))
    }

    @Test
    fun `los sinonimos del giro hacen encontrable lo que la gente escribe`() {
        val cafe = T.venue(name = "Grano Norte", category = "cafeteria")
        val haystack = VenueSearch.haystackOf(cafe)
        // None of these words appears in the name or curated label.
        assertTrue(VenueSearch.matches("coffee", haystack))
        assertTrue(VenueSearch.matches("desayuno", haystack))

        val vet = T.venue(name = "Huellitas", category = "mascotas")
        assertTrue(VenueSearch.matches("vet", VenueSearch.haystackOf(vet)))

        val gym = T.venue(name = "Fuerza 24", category = "gimnasio")
        assertTrue(VenueSearch.matches("gym", VenueSearch.haystackOf(gym)))
    }

    @Test
    fun `el haystack incluye plaza etiquetas y descripcion`() {
        val venue = T.venue(name = "Don Pepe", tags = listOf("pizza", "sushi"))
            .copy(description = "Hacemos pedidos a domicilio")
        val haystack = VenueSearch.haystackOf(venue, plazaName = "Plaza Imperio")
        assertTrue(VenueSearch.matches("pizza", haystack))
        assertTrue(VenueSearch.matches("imperio", haystack))
        assertTrue(VenueSearch.matches("domicilio", haystack))
    }

    @Test
    fun `el score difuso perdona UNA edicion en tokens largos`() {
        val gym = VenueSearch.normalize("Gimnasio Fuerza")
        // "gimnnasio" to "gimnasio" requires one edit. A 0.8 score clears the threshold.
        assertEquals(0.8, VenueSearch.suggestionScore("gimnnasio", gym))
        assertTrue(VenueSearch.suggestionScore("gimnnasio", gym) >= VenueSearch.SUGGESTION_THRESHOLD)

        // Exact match: 1.0.
        val haystack = VenueSearch.normalize("Oxxo Capital Norte")
        assertEquals(1.0, VenueSearch.suggestionScore("oxxo", haystack))
    }

    @Test
    fun `dos ediciones ya no se perdonan ni en la web`() {
        // The example "Ozzo" to "Oxxo" in venue-search.ts actually requires two
        // substitutions. The threshold allows one, and the website golden confirms a score
        // of zero. Preserve parity.
        val haystack = VenueSearch.normalize("Oxxo Capital Norte")
        assertEquals(0.0, VenueSearch.suggestionScore("ozzo", haystack))
    }

    @Test
    fun `los tokens cortos no entran al difuso`() {
        val haystack = VenueSearch.normalize("Oxxo Capital Norte")
        // "abc" has three letters and counts only as an exact match. It does not match
        // here.
        assertEquals(0.0, VenueSearch.suggestionScore("abc", haystack))
    }

    @Test
    fun `un query sin nada que ver puntua cero`() {
        assertEquals(0.0, VenueSearch.suggestionScore("ferreteria", VenueSearch.normalize("Café Luna")))
    }

    @Test
    fun `levenshtein cuenta las ediciones de siempre`() {
        assertEquals(0, VenueSearch.levenshtein("oxxo", "oxxo"))
        assertEquals(1, VenueSearch.levenshtein("ozzo", "oxzo"))
        assertEquals(4, VenueSearch.levenshtein("", "oxxo"))
        assertEquals(3, VenueSearch.levenshtein("kitten", "sitting"))
    }
}
