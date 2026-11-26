package com.clicklocal.vvn.rules

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Precios en pesos. Puerto de `formatPrice` (`VenueDetail.tsx:194`), que es
 * `` `$${Number(v).toLocaleString("es-MX")}` ``.
 *
 * Vive en el núcleo porque las tres implementaciones habían divergido y daban
 * **tres precios distintos para el mismo platillo**: la web `$129.5`, iOS
 * `$129.50` (un `NumberFormatter` de moneda con `maximumFractionDigits`
 * forzado) y Android `$129` (un `toLong()` que se comía los centavos). Un
 * precio mal pintado es de los pocos errores que le cuestan dinero al negocio,
 * así que la decisión no puede vivir en dos capas de vista.
 *
 * Se replica el default de `toLocaleString("es-MX")` para números: agrupación de
 * miles con coma, punto decimal, mínimo 0 y **máximo 3** decimales, sin ceros de
 * relleno. No se usa un formateador de la plataforma a propósito: `NumberFormat`
 * de Java y `NumberFormatter` de Foundation no coinciden entre sí ni con el de
 * JavaScript, y además dependen del locale del dispositivo — un vecino con el
 * teléfono en inglés leería el precio con los separadores al revés.
 */
object Money {

    /** Máximo que emite `toLocaleString` por default para un número. */
    private const val MAX_FRACTION_DIGITS = 3

    /** "$1,234.5" · "$129" · "$0.99". */
    fun format(value: Double): String {
        val negative = value < 0
        val magnitude = abs(value)

        // Se redondea a milésimas sobre entero para no arrastrar el error de
        // coma flotante: 129.5 en Double es 129.49999…, y un truncado ingenuo
        // lo pinta como 129.499.
        var scaled = (magnitude * 1_000.0).roundToLong()
        var fraction = scaled % 1_000L
        val whole = scaled / 1_000L

        // Sin ceros de relleno: 129.500 → "129.5", 129.000 → "129".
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

    /** Agrupa de tres en tres desde la derecha: 1234567 → "1,234,567". */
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
