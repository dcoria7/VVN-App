package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import kotlin.math.min

/**
 * Buscador. Puerto de `src/lib/venue-search.ts`.
 *
 * El matching es **AND por token**: cada palabra del query debe pegar como
 * subcadena de alguna palabra del haystack. El haystack se arma una vez por
 * negocio e incluye **sinónimos del giro**, porque la gente busca "coffee" y el
 * label curado dice "Cafetería".
 *
 * Para el estado vacío hay un score difuso (Levenshtein sobre el prefijo) que
 * alimenta el "¿Quizá buscabas…?".
 *
 * Nota: el prompt de arranque decía que la búsqueda "no normaliza acentos". El
 * código de la web **sí** los normaliza (NFD + quita diacríticos), y es el código
 * el que manda. Aquí se normaliza igual, con [TextFold].
 */
object VenueSearch {

    /**
     * Sinónimos por giro: palabras que la gente usa y no están en el label.
     * La fuente son las búsquedas reales del tracking de la web.
     */
    private val CATEGORY_ALIASES: Map<String, String> = mapOf(
        "cafeteria" to "cafe coffee desayuno",
        "restaurante" to "comida gastro comida rapida antojitos",
        "tienda" to "mercado abarrotes miscelanea corner",
        "super" to "conveniencia 24 horas",
        "carniceria" to "carne res cerdo pollo",
        "panaderia" to "pan dulce pasteles torta reposteria",
        "belleza" to "salon uñas pestañas cabello maquillaje",
        "salud" to "farmacia doctor medico clinica consultorio",
        "hogar" to "madera metal electricidad limpieza mudanza",
        "gimnasio" to "gym deporte ejercicio fitness crossfit",
        "servicios" to "servicio reparacion lavanderia tintoreria",
        "mascotas" to "vet veterinaria perro gato pet grooming",
    )

    /** Umbral mínimo para proponer algo como sugerencia. */
    const val SUGGESTION_THRESHOLD: Double = 0.55

    private val WHITESPACE = Regex("""\s+""")
    private val NON_ALNUM = Regex("""[^a-z0-9]+""")

    /** Minúsculas, sin acentos, espacios colapsados. */
    fun normalize(text: String): String =
        TextFold.fold(text).replace(WHITESPACE, " ").trim()

    /**
     * Texto buscable a partir de campos sueltos.
     *
     * El **orden de las partes** reproduce exactamente el de `venueSearchText`
     * en la web (nombre, plaza, sub, etiqueta del giro, descripción, dirección,
     * sinónimos, etiquetas). No es cosmético: el golden test compara la cadena
     * resultante carácter por carácter contra la que produce el TypeScript.
     */
    fun haystackOfFields(
        name: String,
        plazaName: String? = null,
        sub: String? = null,
        category: String? = null,
        categoryLabel: String? = null,
        description: String? = null,
        address: String? = null,
        tags: List<String> = emptyList(),
    ): String {
        val parts = mutableListOf<String?>(name, plazaName, sub, categoryLabel, description, address)
        category?.let { CATEGORY_ALIASES[it] }?.let { parts.add(it) }
        if (tags.isNotEmpty()) parts.add(tags.joinToString(" "))
        return normalize(parts.filter { !it.isNullOrBlank() }.joinToString(" "))
    }

    /** Texto buscable de un negocio, ya normalizado, con sinónimos del giro. */
    fun haystackOf(venue: Venue, plazaName: String? = null): String = haystackOfFields(
        name = venue.name,
        plazaName = plazaName,
        // La web manda un solo campo `sub`; aquí se prefiere la nota de ubicación
        // dentro de la plaza ("frente al food court") y si no, la referencia.
        sub = venue.locationNote?.takeIf { it.isNotBlank() }
            ?: venue.location.reference.takeIf { it.isNotBlank() },
        category = venue.category,
        categoryLabel = VenueCategory.label(venue.category),
        description = venue.description,
        address = venue.location.address,
        tags = venue.tags,
    )

    /** Texto buscable de un parque (nombre + amenidades). */
    fun haystackOfParque(name: String, sub: String? = null): String =
        normalize(listOfNotNull(name, sub?.takeIf { it.isNotBlank() }).joinToString(" "))

    /**
     * Cada token del query debe aparecer como subcadena de alguna palabra del
     * haystack. "plaza imp" pega en "plaza imperio"; "cafe" pega en
     * "cafeteria cafe coffee…" gracias a la normalización y los sinónimos.
     */
    fun matches(queryNormalized: String, haystack: String): Boolean {
        if (queryNormalized.isEmpty()) return true
        val words = haystack.split(NON_ALNUM).filter { it.isNotEmpty() }
        return queryNormalized.split(" ").filter { it.isNotEmpty() }
            .all { token -> words.any { it.contains(token) } }
    }

    /**
     * Qué tan cerca está el query del haystack (0–1): fracción de tokens con
     * match exacto o casi. Un token de ≥4 letras tolera 1 edición sobre el
     * prefijo, que es lo que parece un error de tecla ("Ozzo"→"Oxxo",
     * "gimnnasio"→"gimnasio"). Los tokens de <4 letras son demasiado ambiguos
     * para difuso y solo cuentan si pegan exacto.
     */
    fun suggestionScore(queryNormalized: String, haystack: String): Double {
        val tokens = queryNormalized.split(" ").filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return 0.0
        val words = haystack.split(NON_ALNUM).filter { it.isNotEmpty() }

        var total = 0.0
        for (token in tokens) {
            var score = 0.0
            for (word in words) {
                if (word.contains(token)) {
                    score = 1.0
                    break
                }
                if (token.length >= 4) {
                    val prefix = word.take(token.length)
                    if (levenshtein(token, prefix) <= 1) score = maxOf(score, 0.8)
                }
            }
            total += score
        }
        return total / tokens.size
    }

    /** Levenshtein clásico con una sola fila; suficiente para tokens cortos. */
    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = min(min(previous[j] + 1, current[j - 1] + 1), substitution)
            }
            previous = current
        }
        return previous[b.length]
    }
}
