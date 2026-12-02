package com.clicklocal.vvn.rules

/**
 * Port of `normalizeWhatsAppPhone` from VenueDetail.tsx. The seven branches include real
 * admin entry patterns and must stay in this order.
 */
object WhatsAppPhone {

    private val NON_DIGIT = Regex("""\D""")

    /** Returns digits for `wa.me/...`, or `null` if unusable. */
    fun normalize(raw: String?): String? {
        var digits = NON_DIGIT.replace(raw.orEmpty(), "")
        if (digits.isEmpty()) return null

        // International 00 prefix.
        if (digits.startsWith("00")) digits = digits.substring(2)

        return when {
            // Local Mexican number (10 digits) becomes +52.
            digits.length == 10 -> "52$digits"
            // Mexican domestic dialing (1 + 10 digits) becomes +52.
            digits.length == 11 && digits.startsWith("1") -> "52${digits.substring(1)}"
            // Legacy Mexican WhatsApp prefix (+521) becomes +52.
            digits.length == 13 && digits.startsWith("521") -> "52${digits.substring(3)}"
            // Keep numbers already in the 52 + 10 digit format.
            digits.length == 12 && digits.startsWith("52") -> digits
            // For a manually entered 12-digit number without the 52 prefix, use the first
            // 10 as a local Mexican number.
            digits.length == 12 -> "52${digits.take(10)}"
            // Other countries with valid international formatting.
            digits.length >= 11 -> digits
            else -> null
        }
    }

    /** Chat URL, or `null` for an unusable phone number. */
    fun chatUrl(raw: String?): String? = normalize(raw)?.let { "https://wa.me/$it" }

    /** Deep link to the installed app. */
    fun deepLink(raw: String?): String? = normalize(raw)?.let { "whatsapp://send?phone=$it" }
}
