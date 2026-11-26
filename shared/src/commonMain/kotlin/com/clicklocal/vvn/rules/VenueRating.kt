package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue

/**
 * Calificaciones (estrellas 1–5). Solo aplica a negocios de Vive Valle Norte.
 * Puerto de `src/lib/venue-rating.ts`.
 */
object VenueRating {

    /**
     * Votos mínimos para mostrar el promedio. Con uno o dos votos el número no
     * dice nada y puede marcar a un negocio de por vida, así que debajo del
     * umbral se invita a calificar en vez de mostrar una cifra. El **conteo** sí
     * se muestra siempre.
     */
    const val MIN_RATINGS_TO_SHOW: Int = 3

    data class Value(
        val avg: Double,
        val count: Int,
        /** `true` si ya hay votos suficientes para mostrar el promedio en público. */
        val show: Boolean,
    )

    fun build(sum: Int, count: Int): Value {
        val n = count.coerceAtLeast(0)
        val s = sum.coerceAtLeast(0)
        return Value(
            avg = if (n > 0) s.toDouble() / n else 0.0,
            count = n,
            show = n >= MIN_RATINGS_TO_SHOW,
        )
    }

    fun of(venue: Venue): Value = build(venue.stats.ratingSum, venue.stats.ratingCount)

    /** Promedio con un decimal: 4.6. */
    fun formatAvg(avg: Double): String {
        val tenths = kotlin.math.round(avg * 10).toInt()
        return "${tenths / 10}.${tenths % 10}"
    }
}
