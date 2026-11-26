package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.rules.VenueHours
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Emite "ahora" al principio y después **en el borde de cada minuto** en hora de
 * Guadalajara.
 *
 * Esto es una mejora real sobre la web, que calcula el estado abierto/cerrado en
 * cada render y por tanto lo congela hasta la próxima navegación: una ficha
 * abierta a las 19:59 sigue diciendo "Abierto" a las 20:05. Aquí se recalcula
 * mientras la pantalla está visible.
 *
 * Se alinea al borde del minuto en vez de esperar 60 s a secas, porque si no, el
 * cambio se vería hasta 59 s tarde y además iría a la deriva.
 */
fun minuteTicker(clock: () -> Instant = { Clock.System.now() }): Flow<Instant> = flow {
    while (true) {
        val now = clock()
        emit(now)
        delay(VenueHours.millisUntilNextMinute(now))
    }
}
