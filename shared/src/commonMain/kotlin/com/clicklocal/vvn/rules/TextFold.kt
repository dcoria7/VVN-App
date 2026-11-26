package com.clicklocal.vvn.rules

/**
 * Pliegue de acentos y mayúsculas, compartido por el buscador y el slug.
 *
 * Se usa una tabla explícita en vez de la normalización Unicode de cada
 * plataforma (`java.text.Normalizer` en Android, `decomposedStringWithCanonicalMapping`
 * en iOS) **a propósito**: una tabla da exactamente el mismo resultado en las dos
 * apps y es testeable contra el JSON de la web. Dos normalizadores distintos
 * serían dos buscadores ligeramente distintos, y eso es justo lo que un núcleo
 * compartido existe para evitar.
 *
 * Cubre Latin-1 y la parte de Latin Extended-A que aparece en nombres de negocio.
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

    /** Minúsculas, sin acentos. No toca espacios ni puntuación. */
    fun fold(input: String): String = buildString(input.length) {
        for (char in input.lowercase()) {
            append(FOLD[char] ?: char)
        }
    }
}
