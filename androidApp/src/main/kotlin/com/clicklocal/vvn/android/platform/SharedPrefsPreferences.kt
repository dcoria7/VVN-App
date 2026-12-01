package com.clicklocal.vvn.android.platform

import android.content.Context
import com.clicklocal.vvn.repository.VvnPreferences

/**
 * Preferencia persistente del fraccionamiento elegido.
 *
 * Se usa `SharedPreferences` y no DataStore a propósito: es un solo String que
 * se lee una vez al arrancar, y DataStore obligaría a volver toda la cadena
 * suspendida para no ganar nada.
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
