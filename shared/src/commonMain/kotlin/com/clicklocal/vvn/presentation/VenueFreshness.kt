package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.rules.parseInstantOrNull
import kotlin.time.Instant

/** Freshness of the business information, not time spent open or closed. */
internal fun venueUpdatedLabel(venue: Venue, now: Instant): String? {
    val latest = listOfNotNull(venue.updatedAt, venue.statusUpdatedAt, venue.dailyUpdate?.updatedAt)
        .mapNotNull { parseInstantOrNull(it) }.maxOrNull() ?: return null
    val minutes = (now - latest).inWholeMinutes.coerceAtLeast(0)
    return when {
        minutes < 60 -> "Actualizado hace $minutes min"
        minutes < 1440 -> "Actualizado hace ${minutes / 60} h"
        else -> "Actualizado hace ${minutes / 1440} d"
    }
}
