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
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge: el contenido llega hasta los bordes y los insets se
        // manejan por pantalla con WindowInsets, no con paddings fijos para la
        // barra de estado (que se rompen en cuanto cambia el dispositivo).
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as VvnApplication
        if (savedInstanceState == null) incomingLink.value = intent?.dataString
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
