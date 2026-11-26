package com.clicklocal.vvn.android.venue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.android.common.MinTouchTarget
import com.clicklocal.vvn.presentation.VenueVotingState

@Composable
internal fun VenueRatingControls(state: VenueVotingState, onOpen: () -> Unit, onSubmit: (Int) -> Unit) {
    if (!state.isAvailable) return
    if (!state.isOpen) {
        TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = MinTouchTarget)) {
            Text("Calificar negocio")
        }
        return
    }

    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (state.hasLoaded) {
            val mine = state.myStars
            Text(
                if (mine > 0) "Tu calificación: $mine de 5" else "Califica este negocio",
                style = MaterialTheme.typography.titleSmall,
            )
            Row {
                for (stars in 1..5) {
                    val filled = stars <= mine
                    IconButton(
                        onClick = { onSubmit(stars) },
                        enabled = state.canSubmit,
                        modifier = Modifier.size(MinTouchTarget).semantics { selected = stars == mine },
                    ) {
                        Icon(
                            if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (stars == 1) "1 estrella" else "$stars estrellas",
                            tint = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (state.isLoading || state.isSaving) {
            Text(
                if (state.isSaving) "Guardando calificación…" else "Consultando tu calificación…",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        state.error?.let { error ->
            Text(error.message, style = MaterialTheme.typography.bodySmall)
            if (!state.hasLoaded && error.isRetryable) {
                TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                    Text("Reintentar")
                }
            }
        }
    }
}
