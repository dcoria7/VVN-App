package com.clicklocal.vvn.android.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.android.common.ErrorState
import com.clicklocal.vvn.android.common.MinTouchTarget
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.android.venue.SectionCard
import com.clicklocal.vvn.presentation.MoreState

@Composable
fun MoreScreen(
    state: MoreState,
    onSelectFraccionamiento: (String) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Más", style = MaterialTheme.typography.headlineMedium) }
        item {
            SectionCard(Modifier.selectableGroup()) {
                Text("Fraccionamiento", style = MaterialTheme.typography.titleMedium)
                val error = state.error
                when {
                    state.isLoading -> Text("Cargando fraccionamientos…", Modifier.padding(top = 8.dp))
                    error != null -> ErrorState(error, onRetry)
                    state.fraccionamientos.isEmpty() ->
                        Text("No hay fraccionamientos disponibles.", Modifier.padding(top = 8.dp))
                    else -> for (zone in state.fraccionamientos) {
                        val selected = state.selectedSlug == zone.slug
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchTarget)
                                .selectable(selected, role = Role.RadioButton) { onSelectFraccionamiento(zone.slug) },
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Text(zone.name)
                        }
                    }
                }
            }
        }
        item {
            Text("Ayuda", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            WebRow("Preguntas frecuentes", Icons.AutoMirrored.Outlined.HelpOutline, state.questionsUrl)
            WebRow("Contacto", Icons.Outlined.Email, state.contactUrl, state.contactEmail)
            state.whatsappUrl?.let { WebRow("WhatsApp", Icons.AutoMirrored.Outlined.Chat, it) }
            WebRow("Aviso de privacidad", Icons.Outlined.Lock, state.privacyUrl)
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
