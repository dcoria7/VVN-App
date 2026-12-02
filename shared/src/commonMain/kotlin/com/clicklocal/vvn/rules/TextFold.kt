package com.clicklocal.vvn.rules

/**
 * Fold accents and case for search and slugs. An explicit table gives Android and iOS
 * identical results and supports parity tests against the web JSON. Covers Latin-1 and the
 * Latin Extended-A characters used in venue names.
 */
internal object TextFold {

    private val FOLD: Map<Char, Char> = buildMap {
        fun put(chars: String, replacement: Char) {
            chars.forEach { put(it, replacement) }
        }
        put("àáâãäåāăą", 'a')
        put("çćĉċč", 'c')
        put("ďđ", 'd')
        put("èéêëēĕėęě", 'e')
        put("ĝğġģ", 'g')
        put("ĥħ", 'h')
        put("ìíîïĩīĭįı", 'i')
        put("ĵ", 'j')
        put("ķ", 'k')
        put("ĺļľŀł", 'l')
        put("ñńņňŉ", 'n')
        put("òóôõöøōŏő", 'o')
        put("ŕŗř", 'r')
        put("śŝşš", 's')
        put("ţťŧ", 't')
        put("ùúûüũūŭůűų", 'u')
        put("ŵ", 'w')
        put("ýÿŷ", 'y')
        put("źżž", 'z')
    }

    /** Lowercase and remove accents while keeping spaces and punctuation. */
    fun fold(input: String): String = buildString(input.length) {
        for (char in input.lowercase()) {
            append(FOLD[char] ?: char)
        }
    }
}
