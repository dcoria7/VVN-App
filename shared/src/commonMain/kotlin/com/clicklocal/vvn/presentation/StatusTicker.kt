package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.rules.VenueHours
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Emit the current time immediately and at each minute boundary in Guadalajara. Recomputing
 * while visible prevents an earlier render from freezing opening status. Align with the
 * minute boundary so transitions are timely and do not drift.
 */
fun minuteTicker(clock: () -> Instant = { Clock.System.now() }): Flow<Instant> = flow {
    while (true) {
        val now = clock()
        emit(now)
        delay(VenueHours.millisUntilNextMinute(now))
    }
}
