package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * Las actualizaciones del día caducan a las **24 horas** de publicarse (ventana
 * rodante desde `updated_at`). No se borran en la DB: dejan de exponerse, y una
 * publicación nueva reinicia la ventana.
 *
 * Puerto de `src/lib/daily-update-fresh.ts`. Importa porque la API puede servir
 * una respuesta cacheada 300 s: si la app confiara en que el servidor ya filtró,
 * mostraría el menú de ayer.
 */
object DailyUpdateFreshness {

    val TTL = 24.hours

    /** `true` si la actualización sigue vigente. Sin fecha ⇒ no vigente. */
    fun isFresh(updatedAt: String?, now: Instant = Clock.System.now()): Boolean {
        val timestamp = parseInstantOrNull(updatedAt) ?: return false
        return now - timestamp < TTL
    }

    /**
     * La actualización del día del negocio, o `null` si caducó. Úsalo en vez de
     * leer `venue.dailyUpdate` directo.
     */
    fun liveUpdateOf(venue: Venue, now: Instant = Clock.System.now()) =
        venue.dailyUpdate?.takeIf { update ->
            isFresh(update.updatedAt, now) && (
                !update.text.isNullOrBlank() || !update.imageUrl.isNullOrBlank()
                )
        }
}
