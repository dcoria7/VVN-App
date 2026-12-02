package com.clicklocal.vvn.repository

/**
 * Preferences retained across launches. The mobile neighborhood choice persists
 * independently of any screen. Platform implementations own storage so the shared layer
 * needs no storage dependency for a single string.
 */
interface VvnPreferences {
    /** Selected neighborhood slug. `null` before the first selection. */
    var fraccionamientoSlug: String?

    /** Sanitized incoming link context; no raw URLs or visitor identifiers. */
    var firstIncomingLink: String?
    var latestIncomingLink: String?
}

/** Used by tests and previews. */
class InMemoryPreferences(
    override var fraccionamientoSlug: String? = null,
    override var firstIncomingLink: String? = null,
    override var latestIncomingLink: String? = null,
) : VvnPreferences
