package com.clicklocal.vvn.android.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.app.ShareCompat
import androidx.core.net.toUri
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.rules.VenuePath

/**
 * Salidas de la app hacia el sistema.
 *
 * Divergen de iOS a propósito:
 *  - **Cómo llegar** lanza `ACTION_VIEW` con `geo:` y deja que **el sistema**
 *    ofrezca el selector de apps (Google Maps, Waze, lo que el vecino tenga).
 *    Aquí el selector sí es lo nativo; en iOS no, y allá se abre Apple Maps
 *    directo. El diálogo propio de la web no se porta a ninguna de las dos.
 *  - **Enlaces y PDF** abren en Custom Tabs, no en el navegador externo: el
 *    vecino no sale de la app y regresa con el back del sistema.
 */
object ExternalActions {

    /** Abre un enlace en Custom Tabs, con el verde de la marca en la barra. */
    fun openLink(context: Context, url: String, toolbarArgb: Int) {
        val intent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setDefaultColorSchemeParams(
                androidx.browser.customtabs.CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(toolbarArgb)
                    .build(),
            )
            .build()
        try {
            intent.launchUrl(context, url.toUri())
        } catch (_: ActivityNotFoundException) {
            openExternally(context, url)
        }
    }

    /**
     * Cómo llegar. Se intenta `geo:` para que salga el selector del sistema; si
     * no hay ninguna app de mapas instalada, se cae a Google Maps en web.
     */
    fun openDirections(context: Context, geoUri: String, webFallback: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri.toUri()))
        } catch (_: ActivityNotFoundException) {
            openExternally(context, webFallback)
        }
    }

    /**
     * WhatsApp: primero el deep link a la app, y si no está instalada, wa.me en
     * el navegador. Nada de abrir Custom Tabs aquí: el vecino quiere su WhatsApp.
     */
    fun openWhatsApp(context: Context, deepLink: String, chatUrl: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, deepLink.toUri()))
        } catch (_: ActivityNotFoundException) {
            openExternally(context, chatUrl)
        }
    }

    /** Compartir con el share sheet del sistema. */
    fun share(context: Context, text: String, subject: String) {
        ShareCompat.IntentBuilder(context)
            .setType("text/plain")
            .setSubject(subject)
            .setText(text)
            .setChooserTitle("Compartir $subject")
            .startChooser()
    }

    fun shareUrl(url: String, promotion: Boolean = false): String =
        VenuePath.attributedShareUrl(url, "android", BuildConfig.VVN_ENVIRONMENT == "staging", promotion)

    /** Copiar al portapapeles. Devuelve false si el sistema lo bloquea. */
    fun copyToClipboard(context: Context, label: String, value: String): Boolean {
        val manager = context.getSystemService(android.content.ClipboardManager::class.java)
            ?: return false
        manager.setPrimaryClip(android.content.ClipData.newPlainText(label, value))
        return true
    }

    private fun openExternally(context: Context, url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            // Sin navegador instalado no hay nada que hacer; no se tumba la app.
        }
    }
}
