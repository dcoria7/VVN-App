package com.clicklocal.vvn.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.nav.VvnApp
import com.clicklocal.vvn.android.theme.VvnTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge: el contenido llega hasta los bordes y los insets se
        // manejan por pantalla con WindowInsets, no con paddings fijos para la
        // barra de estado (que se rompen en cuanto cambia el dispositivo).
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as VvnApplication
        app.repository.analytics.appOpened()
        setContent {
            VvnTheme {
                VvnApp(
                    repository = app.repository,
                    preferences = app.preferences,
                    adminWhatsApp = BuildConfig.ADMIN_WHATSAPP.ifBlank { null },
                )
            }
        }
    }
}
