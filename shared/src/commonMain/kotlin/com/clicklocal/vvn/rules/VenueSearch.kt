package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import kotlin.math.min

/**
 * Search ported from `src/lib/venue-search.ts`. Every query token must be a substring of a
 * word in the indexed text. Build it once per venue and include category synonyms so
 * "coffee" can find "Cafetería". Use Levenshtein prefix scoring for empty-result
 * suggestions and [TextFold] for accent folding to match the web's NFD normalization.
 */
object VenueSearch {

    /**
     * Category synonyms based on actual website searches.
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

    /** Minimum score for a suggestion. */
    const val SUGGESTION_THRESHOLD: Double = 0.55

    // Matches JavaScript's \s character set, including non-breaking spaces.
    private val WHITESPACE = Regex("[\u0009-\u000d \u00a0\u1680\u2000-\u200a\u2028\u2029\u202f\u205f\u3000\ufeff]+")
    private val COMBINING_MARKS = Regex("[\u0300-\u036f]")
    private val NON_ALNUM = Regex("""[^a-z0-9]+""")

    /** Lowercase, remove accents and collapse whitespace. */
    fun normalize(text: String): String =
        TextFold.fold(text).replace(COMBINING_MARKS, "").replace(WHITESPACE, " ").trim(' ')

    /**
     * Build searchable text from individual fields. Match the web's `venueSearchText`
     * order: name, shopping center, subtitle, category label, description, address,
     * synonyms and tags. The golden test compares the result character by character with
     * TypeScript.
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

    /** Normalized venue search text with category synonyms. */
    fun haystackOf(venue: Venue, plazaName: String? = null): String = haystackOfFields(
        name = venue.name,
        plazaName = plazaName,
        sub = venue.location.reference,
        category = venue.category,
        categoryLabel = VenueCategory.label(venue.category),
        description = venue.description,
        address = venue.location.address,
        tags = venue.tags,
    )

    /** Searchable park text from name and amenities. */
    fun haystackOfParque(name: String, sub: String? = null): String =
        normalize(listOfNotNull(name, sub?.takeIf { it.isNotBlank() }).joinToString(" "))

    /**
     * Every query token must match a substring of an indexed word. For example, "plaza imp"
     * matches "plaza imperio" and "cafe" matches "cafeteria cafe coffee" through accent
     * folding and synonyms.
     */
    fun matches(queryNormalized: String, haystack: String): Boolean {
        if (queryNormalized.isEmpty()) return true
        val words = haystack.split(NON_ALNUM).filter { it.isNotEmpty() }
        return queryNormalized.split(" ").filter { it.isNotEmpty() }
            .all { token -> words.any { it.contains(token) } }
    }

    /**
     * Similarity from 0 to 1 based on the fraction of exact or near matches. Tokens of four
     * letters or more allow one prefix edit, such as the extra character in "gimnnasio".
     * Shorter tokens must match exactly.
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

    /** Single-row Levenshtein distance for short tokens. */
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
