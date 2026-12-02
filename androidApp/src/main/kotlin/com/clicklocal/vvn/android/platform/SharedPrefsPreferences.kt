package com.clicklocal.vvn.android.platform

import android.content.Context
import com.clicklocal.vvn.repository.VvnPreferences

/**
 * Persist the chosen neighborhood. `SharedPreferences` keeps access synchronous for this
 * single startup value.
 */
class SharedPrefsPreferences(context: Context) : VvnPreferences {

    private val prefs = context.getSharedPreferences("vvn", Context.MODE_PRIVATE)

    override var firstIncomingLink: String?
        get() = prefs.getString("first_incoming_link", null)
        set(value) = prefs.edit().putString("first_incoming_link", value).apply()
    override var latestIncomingLink: String?
        get() = prefs.getString("latest_incoming_link", null)
        set(value) = prefs.edit().putString("latest_incoming_link", value).apply()

    override var fraccionamientoSlug: String?
        get() = prefs.getString(KEY_FRACC, null)
        set(value) = prefs.edit().putString(KEY_FRACC, value).apply()

    private companion object {
        const val KEY_FRACC = "fraccionamiento_slug"
    }
}
