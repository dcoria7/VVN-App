package com.clicklocal.vvn.rules

/**
 * Normalización de los enlaces que la ficha saca de la DB, donde se capturan a
 * mano y llegan de todas las formas. Puerto de `instagram-url.ts` y
 * `venue-website-url.ts`.
 */
object ExternalLinks {

    private val HANDLE_JUNK = Regex("""[^A-Za-z0-9._]""")

    /**
     * Perfil de Instagram desde un handle ("@pan.dulce"), una URL completa o algo
     * intermedio. `null` si no queda nada usable.
     */
    fun instagramProfileUrl(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null

        // Si viene una URL, nos queda el primer segmento del path.
        val withoutScheme = value.removePrefix("https://").removePrefix("http://")
        if (withoutScheme.startsWith("instagram.com", ignoreCase = true) ||
            withoutScheme.startsWith("www.instagram.com", ignoreCase = true)
        ) {
            value = withoutScheme.substringAfter('/', "").substringBefore('/').substringBefore('?')
        }

        val handle = HANDLE_JUNK.replace(value.removePrefix("@"), "")
        if (handle.isEmpty()) return null
        return "https://instagram.com/$handle"
    }

    /** Sitio web con esquema garantizado. `null` si está vacío o no tiene host. */
    fun websiteUrl(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val withScheme = when {
            value.startsWith("http://", ignoreCase = true) -> value
            value.startsWith("https://", ignoreCase = true) -> value
            else -> "https://$value"
        }
        // Debe quedar un host con punto; "foo" solo no es un sitio.
        val host = withScheme.substringAfter("://").substringBefore('/')
        if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
        return withScheme
    }
}
