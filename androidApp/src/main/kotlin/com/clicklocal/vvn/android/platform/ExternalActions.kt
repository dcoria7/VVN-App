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
 * Opens system destinations. For directions, Android sends `ACTION_VIEW` with a `geo:` URI
 * and lets the user choose an installed map app. iOS opens Apple Maps directly. Links and
 * PDFs use Custom Tabs and return via system back.
 */
object ExternalActions {

    /** Opens a link in a Custom Tab with a brand-green toolbar. */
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
     * Directions prefer a `geo:` URI so the system can offer installed map apps. Fall back
     * to Google Maps on the web.
     */
    fun openDirections(context: Context, geoUri: String, webFallback: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri.toUri()))
        } catch (_: ActivityNotFoundException) {
            openExternally(context, webFallback)
        }
    }

    /**
     * Open the WhatsApp app first. Fall back to wa.me in the browser.
     */
    fun openWhatsApp(context: Context, deepLink: String, chatUrl: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, deepLink.toUri()))
        } catch (_: ActivityNotFoundException) {
            openExternally(context, chatUrl)
        }
    }

    /** Share using the system share sheet. */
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

    /** Copy to the clipboard. Returns false if the system blocks the operation. */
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
            // Ignore the action gracefully if no browser is installed.
        }
    }
}
