package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue

/**
 * Central rule for limiting venue listings. The web had conflicting behavior for standalone
 * venues in `VenueDetail.tsx` and `isFichaLocked` in services/venues.ts. Use
 * `isFichaLocked`, documented in spec sections 5.7 and 17.3: general ClickLocal and
 * standalone VVN venues are unrestricted, and shopping center venues require `is_premium`.
 * The API supplies `is_pro`; compute locally when older responses or fixtures omit it.
 */
object VenueGate {

    /** Is this a Vive Valle Norte venue? */
    fun isVvn(venue: Venue): Boolean = venue.fraccionamientoId != null

    /** Central rules for limiting listings. */
    fun isFichaLocked(venue: Venue): Boolean = venue.plazaId != null && !venue.isPremium

    /**
     * Use the server's `is_pro` when present. Otherwise apply the local rules.
     */
    fun isPro(venue: Venue): Boolean = venue.isPro ?: !isFichaLocked(venue)
}
