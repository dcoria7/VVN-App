package com.clicklocal.vvn.rules

/**
 * Normalización de teléfono para WhatsApp. Puerto literal de
 * `normalizeWhatsAppPhone` (`VenueDetail.tsx:88`) — **siete ramas**, varias de
 * ellas nacidas de capturas manuales reales en el admin. El orden de las ramas
 * es parte de la regla: no reordenar.
 */
object WhatsAppPhone {

    private val NON_DIGIT = Regex("""\D""")

    /** Devuelve los dígitos listos para `wa.me/...`, o `null` si no sirve. */
    fun normalize(raw: String?): String? {
        var digits = NON_DIGIT.replace(raw.orEmpty(), "")
        if (digits.isEmpty()) return null

        // Prefijo internacional 00XX…
        if (digits.startsWith("00")) digits = digits.substring(2)

        return when {
            // MX local (10 dígitos) → +52
            digits.length == 10 -> "52$digits"
            // MX marcado nacional (1 + 10) → +52
            digits.length == 11 && digits.startsWith("1") -> "52${digits.substring(1)}"
            // MX legado de WhatsApp (+521…) → +52
            digits.length == 13 && digits.startsWith("521") -> "52${digits.substring(3)}"
            // Ya viene como 52 + 10 dígitos: se deja
            digits.length == 12 && digits.startsWith("52") -> digits
            // Captura manual: 12 dígitos sin 52 (ej. 871265959442). Se toman los
            // primeros 10 como número local MX.
            digits.length == 12 -> "52${digits.take(10)}"
            // Otros países con formato internacional válido
            digits.length >= 11 -> digits
            else -> null
        }
    }

    /** URL de chat, o `null` si el teléfono no sirve. */
    fun chatUrl(raw: String?): String? = normalize(raw)?.let { "https://wa.me/$it" }

    /** Deep link a la app instalada. */
    fun deepLink(raw: String?): String? = normalize(raw)?.let { "whatsapp://send?phone=$it" }
}
