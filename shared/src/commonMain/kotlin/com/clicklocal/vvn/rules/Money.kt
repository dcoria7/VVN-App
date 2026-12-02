package com.clicklocal.vvn.rules

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Format prices in pesos like the web's `formatPrice` in VenueDetail.tsx. Match
 * `toLocaleString("es-MX")`: comma grouping, decimal point, zero to three decimal places
 * and no trailing zeros. The previous web, iOS and Android formatters displayed the same
 * 129.50 price as $129.5, $129.50 and $129. Keep formatting in the shared layer so platform
 * locale and formatter differences do not affect prices.
 */
object Money {

    /** Default maximum fraction digits for a number in `toLocaleString`. */
    private const val MAX_FRACTION_DIGITS = 3

    /** "$1,234.5" · "$129" · "$0.99". */
    fun format(value: Double): String {
        val negative = value < 0
        val magnitude = abs(value)

        // Round in integer thousandths to avoid exposing floating-point representation
        // errors when truncating.
        var scaled = (magnitude * 1_000.0).roundToLong()
        var fraction = scaled % 1_000L
        val whole = scaled / 1_000L

        // Drop trailing zeros: 129.500 becomes "129.5" and 129.000 becomes "129".
        var digits = MAX_FRACTION_DIGITS
        while (digits > 0 && fraction % 10L == 0L) {
            fraction /= 10L
            digits--
        }

        return buildString {
            if (negative) append('-')
            append('$')
            append(group(whole))
            if (digits > 0) {
                append('.')
                append(fraction.toString().padStart(digits, '0'))
            }
        }
    }

    /** Group digits in threes from the right: 1234567 becomes "1,234,567". */
    private fun group(whole: Long): String {
        val text = whole.toString()
        if (text.length <= 3) return text
        return buildString(text.length + text.length / 3) {
            val lead = text.length % 3
            if (lead > 0) append(text, 0, lead)
            var index = lead
            while (index < text.length) {
                if (isNotEmpty()) append(',')
                append(text, index, index + 3)
                index += 3
            }
        }
    }
}
