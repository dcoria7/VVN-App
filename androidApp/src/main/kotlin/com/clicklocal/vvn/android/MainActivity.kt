package com.clicklocal.vvn.android

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.nav.VvnApp
import com.clicklocal.vvn.android.theme.VvnTheme

class MainActivity : ComponentActivity() {
    private val incomingLink = mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingLink.value = intent.dataString
        consumePushOpen(intent)
    }

    private fun consumePushOpen(intent: Intent?) {
        val campaign = intent?.getStringExtra("vvn_campaign_id") ?: return
        val receipt = intent.getStringExtra("vvn_open_receipt") ?: return
        val environment = intent.getStringExtra("vvn_environment") ?: return
        // Clear the consumed extras so activity recreation never looks like another tap.
        intent.removeExtra("vvn_campaign_id"); intent.removeExtra("vvn_open_receipt"); intent.removeExtra("vvn_environment")
        (application as VvnApplication).push.recordOpen(campaign, receipt, environment)
    }

    override fun onResume() {
        super.onResume()
        (application as VvnApplication).push.sync()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge draws to the bounds of the display. Handle insets per screen with
        // WindowInsets so status-bar spacing adapts to each device.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as VvnApplication
        if (savedInstanceState == null) { incomingLink.value = intent?.dataString; consumePushOpen(intent) }
        app.repository.analytics.appOpened()
        setContent {
            VvnTheme {
                VvnApp(
                    repository = app.repository,
                    preferences = app.preferences,
                    adminWhatsApp = BuildConfig.ADMIN_WHATSAPP.ifBlank { null },
                    incomingLink = incomingLink.value,
                    onLinkConsumed = { incomingLink.value = null },
                )
            }
        }
    }
}
