package com.clicklocal.vvn.android.more

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.VvnApplication
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.android.common.BusinessWhatsAppAction
import com.clicklocal.vvn.presentation.MoreState

@Composable
fun MoreScreen(
    state: MoreState,
    contentPadding: PaddingValues,
    onOwner: () -> Unit,
) {
    var privacyPresented by rememberSaveable { mutableStateOf(false) }
    if (privacyPresented) {
        PrivacySettings(state.privacyUrl, contentPadding, onBack = { privacyPresented = false })
        return
    }
    val context = LocalContext.current
    val pushAvailable = (context.applicationContext as VvnApplication).push.available
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item { Text("Más", style = MaterialTheme.typography.headlineMedium) }
        if (pushAvailable) item(key = "more-experience") { NotificationPreference() }
        item(key = "more-business") {
            MoreGroup("Para tu negocio") {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Administrar mi negocio", fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("Acceso para propietarios con dispositivo vinculado.") },
                    leadingContent = { Icon(Icons.Outlined.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                    modifier = Modifier.testTag("owner-entry").clickable(role = Role.Button, onClick = onOwner),
                )
                GroupDivider()
                BusinessWhatsAppAction { onClick, enabled ->
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Impulsa tu presencia", fontWeight = FontWeight.SemiBold) },
                        leadingContent = { Icon(Icons.Outlined.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        supportingContent = { Text("Conoce las opciones para aparecer en VVN.") },
                        modifier = Modifier.testTag("more-plans").clickable(enabled = enabled, role = Role.Button, onClick = onClick),
                    )
                }
            }
        }
        item(key = "more-about") {
            MoreGroup("Acerca de VVN") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Vive Valle Norte", style = MaterialTheme.typography.titleMedium)
                    Text("Negocios y servicios de Capital Norte y Valle Imperial.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Versión ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GroupDivider()
                WebRow("Abrir el directorio web", Icons.Outlined.Language, state.websiteUrl,
                    "vivevallenorte.com", "more-website")
            }
        }
        item(key = "more-help") {
            MoreGroup("Estamos para ayudarte") {
                WebRow("Cómo funciona VVN", Icons.AutoMirrored.Outlined.HelpOutline, state.questionsUrl,
                    identifier = "more-questions")
                GroupDivider()
                WebRow("Escríbenos", Icons.Outlined.Email, state.contactUrl, state.contactEmail, "more-contact")
                state.whatsappUrl?.let {
                    GroupDivider()
                    WebRow("Conversemos por WhatsApp", Icons.AutoMirrored.Outlined.Chat, it,
                        identifier = "more-whatsapp")
                }
            }
        }
        item(key = "more-trust") {
            MoreGroup("Información y confianza") {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Privacidad y datos", fontWeight = FontWeight.SemiBold) },
                    leadingContent = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                    modifier = Modifier.testTag("more-privacy").clickable(role = Role.Button) { privacyPresented = true },
                )
                GroupDivider()
                WebRow("Condiciones de uso", Icons.Outlined.Description, state.termsUrl, identifier = "more-terms")
            }
        }
    }
}

@Composable
private fun MoreGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp).semantics { heading() })
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun WebRow(title: String, icon: ImageVector, url: String, subtitle: String? = null, identifier: String) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.primary.toArgb()
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        supportingContent = subtitle?.let { { Text(it) } },
        modifier = Modifier.testTag(identifier).clickable(role = Role.Button) { ExternalActions.openLink(context, url, toolbarColor) },
    )
}

@Composable
private fun NotificationPreference() {
    val context = LocalContext.current
    val push = (context.applicationContext as VvnApplication).push
    if (!push.available) return
    val state by push.status.collectAsStateWithLifecycle()
    var activationPresented by rememberSaveable { mutableStateOf(false) }
    var pendingMeasurement by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val measureOpens = pendingMeasurement
        pendingMeasurement = false
        push.setEnabled(measureOpens = granted && measureOpens)
    }
    fun activate(measureOpens: Boolean) {
        activationPresented = false
        if (Build.VERSION.SDK_INT >= 33) {
            pendingMeasurement = measureOpens
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            push.setEnabled(measureOpens)
        }
    }
    if (activationPresented) {
        AlertDialog(
            onDismissRequest = { activationPresented = false },
            title = { Text("Activar notificaciones") },
            text = { Text("Puedes compartir qué notificaciones abres, una referencia de instalación, Android y la versión de VVN, sin tu nombre ni ubicación. Es opcional y puedes cambiarlo en Privacidad y datos.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { activate(true) }) { Text("Activar notificaciones y medir aperturas") }
                    TextButton(onClick = { activate(false) }) { Text("Solo recibir notificaciones") }
                }
            },
            dismissButton = {
                TextButton(onClick = { activationPresented = false }) { Text("Cancelar") }
            },
        )
    }
    MoreGroup("Notificaciones") {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = { Text("Novedades de la zona") },
            supportingContent = {
                Text("Recibe notificaciones y ofertas de los negocios de Vive Valle Norte.")
                state.message?.let { Text(it) }
            },
        )
        TextButton(enabled = !state.busy, onClick = {
            if (state.optedIn) push.disable() else activationPresented = true
        }) { Text(if (state.optedIn) "Desactivar" else "Activar") }
        if (state.message != null) {
            TextButton(enabled = !state.busy, onClick = push::sync) { Text("Reintentar") }
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                })
            }) { Text("Abrir Ajustes") }
        }
    }
}

@Composable
private fun PrivacySettings(privacyUrl: String, contentPadding: PaddingValues, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val push = (context.applicationContext as VvnApplication).push
    val state by push.status.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            Column {
                TextButton(onClick = onBack) { Text("Volver a Más") }
                Text("Privacidad y datos", style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() })
            }
        }
        if (push.available) item {
            MoreGroup("Medición de uso") {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Medir aperturas de notificaciones") },
                    trailingContent = {
                        Switch(
                            modifier = Modifier.testTag("privacy-push-opens").semantics { contentDescription = "Medir aperturas de notificaciones" },
                            checked = state.measurementEnabled,
                            onCheckedChange = push::setMeasurement,
                            enabled = state.optedIn && !state.busy,
                        )
                    },
                )
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Permite saber qué notificaciones abres. Comparte una referencia de instalación, Android y la versión de VVN, sin tu nombre ni ubicación.")
                    Text("Es opcional. Puedes desactivarlo sin dejar de recibir notificaciones. Al hacerlo, se eliminan las aperturas pendientes de envío; las ya enviadas se conservan.")
                    if (!state.optedIn || state.message != null) {
                        Text("Para habilitarlo, activa las notificaciones en Más y permite recibirlas en los Ajustes de Android.")
                    }
                }
            }
        }
        item {
            MoreGroup("Tus datos") {
                WebRow("Consultar aviso de privacidad", Icons.Outlined.Lock, privacyUrl, identifier = "privacy-notice")
            }
        }
    }
}
