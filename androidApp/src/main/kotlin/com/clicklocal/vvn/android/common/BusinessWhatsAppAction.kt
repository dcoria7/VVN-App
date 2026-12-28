package com.clicklocal.vvn.android.common

import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.clicklocal.vvn.android.VvnApplication
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.rules.WhatsAppPhone
import kotlinx.coroutines.launch

/** Keeps the native row/button presentation while resolving the brand contact on tap. */
@Composable
fun BusinessWhatsAppAction(
    venueName: String? = null,
    /** Replaces the default text when the contact is about something else. */
    message: String? = null,
    content: @Composable (onClick: () -> Unit, enabled: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    content({
        if (!busy) {
            busy = true
            scope.launch {
                try {
                    val config = (context.applicationContext as VvnApplication).repository.config().valueOrNull()
                    // Official VVN contact confirmed by the owner; API configuration may be absent.
                    val phone = WhatsAppPhone.normalize(config?.contact?.whatsapp)
                        ?: WhatsAppPhone.normalize("3314050169")
                    if (phone == null) {
                        failed = true
                    } else {
                        val text = message ?: venueName?.let { "Hola, quiero reclamar mi negocio \"$it\" en Vive Valle Norte." }
                            ?: "Hola, quiero información para impulsar la presencia de mi negocio en Vive Valle Norte."
                        val chat = Uri.parse("https://wa.me/$phone").buildUpon().appendQueryParameter("text", text).build()
                        val deep = Uri.parse("whatsapp://send").buildUpon()
                            .appendQueryParameter("phone", phone).appendQueryParameter("text", text).build()
                        ExternalActions.openWhatsApp(context, deep.toString(), chat.toString())
                    }
                } finally {
                    busy = false
                }
            }
        }
    }, !busy)
    if (failed) {
        AlertDialog(
            onDismissRequest = { failed = false },
            title = { Text("No pudimos abrir WhatsApp") },
            text = { Text("No pudimos obtener el contacto de VVN. Revisa tu conexión y vuelve a intentarlo.") },
            confirmButton = { TextButton(onClick = { failed = false }) { Text("Aceptar") } },
        )
    }
}
