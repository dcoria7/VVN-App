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
    androidx.compose.runtime.LaunchedEffect(state.isAvailable) { onOpen() }

    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        run {
            val mine = state.myStars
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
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
        if (!state.isLoading && !state.isSaving) Text(
            if (state.myStars > 0) "Tu calificación: ${state.myStars} de 5. Toca otra estrella para cambiarla." else "Toca una estrella para calificar.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
