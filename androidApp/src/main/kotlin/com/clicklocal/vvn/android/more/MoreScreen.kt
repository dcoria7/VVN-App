package com.clicklocal.vvn.android.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.presentation.MoreState

@Composable
fun MoreScreen(
    state: MoreState,
    contentPadding: PaddingValues,
    onOwner: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Más", style = MaterialTheme.typography.headlineMedium) }
        item {
            ListItem(headlineContent = { Text("Mi negocio") }, supportingContent = { Text("Acceso exclusivo para propietarios Pro") }, modifier = Modifier.clickable(role = Role.Button, onClick = onOwner))
        }
        item {
            Text("Ayuda", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            WebRow("Preguntas frecuentes", Icons.AutoMirrored.Outlined.HelpOutline, state.questionsUrl)
            WebRow("Aviso de privacidad", Icons.Outlined.Lock, state.privacyUrl)
            WebRow("Contacto", Icons.Outlined.Email, state.contactUrl, state.contactEmail)
            state.whatsappUrl?.let { WebRow("WhatsApp", Icons.AutoMirrored.Outlined.Chat, it) }
        }
        item {
            Text(
                text = "Versión ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WebRow(title: String, icon: ImageVector, url: String, subtitle: String? = null) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.primary.toArgb()
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
        supportingContent = subtitle?.let { { Text(it) } },
        modifier = Modifier.clickable(role = Role.Button) { ExternalActions.openLink(context, url, toolbarColor) },
    )
}
