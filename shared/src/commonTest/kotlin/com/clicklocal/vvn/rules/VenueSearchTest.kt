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
        // Es el motivo de usar una tabla propia y no el normalizador de cada SO:
        // Android e iOS tienen que dar exactamente el mismo texto.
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
        assertTrue(VenueSearch.matches("plaza imp", haystack))      // prefijos
        assertTrue(VenueSearch.matches("espiga plaza", haystack))   // orden libre
        assertFalse(VenueSearch.matches("espiga taqueria", haystack)) // AND, no OR
    }

    @Test
    fun `una busqueda vacia pasa todo`() {
        assertTrue(VenueSearch.matches("", "lo que sea"))
    }

    @Test
    fun `los sinonimos del giro hacen encontrable lo que la gente escribe`() {
        val cafe = T.venue(name = "Grano Norte", category = "cafeteria")
        val haystack = VenueSearch.haystackOf(cafe)
        // Ninguna de estas palabras está en el nombre ni en el label curado.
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
        // "gimnnasio" → "gimnasio": una inserción. Pasa el umbral con 0.8.
        assertEquals(0.8, VenueSearch.suggestionScore("gimnnasio", gym))
        assertTrue(VenueSearch.suggestionScore("gimnnasio", gym) >= VenueSearch.SUGGESTION_THRESHOLD)

        // Exacto: 1.0
        val haystack = VenueSearch.normalize("Oxxo Capital Norte")
        assertEquals(1.0, VenueSearch.suggestionScore("oxxo", haystack))
    }

    @Test
    fun `dos ediciones ya no se perdonan ni en la web`() {
        // El comentario de `venue-search.ts` pone "Ozzo"→"Oxxo" como ejemplo de
        // lo que el difuso rescata, pero no es cierto: son DOS sustituciones
        // (z→x dos veces) y el umbral es de una sola edición. El golden de la web
        // confirma 0. Esto queda fijado aquí para que el puerto no "arregle" por
        // su cuenta algo que la web no hace, y las dos superficies divergirían.
        val haystack = VenueSearch.normalize("Oxxo Capital Norte")
        assertEquals(0.0, VenueSearch.suggestionScore("ozzo", haystack))
    }

    @Test
    fun `los tokens cortos no entran al difuso`() {
        val haystack = VenueSearch.normalize("Oxxo Capital Norte")
        // "abc" tiene 3 letras: solo cuenta si pega exacto, y no pega.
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
