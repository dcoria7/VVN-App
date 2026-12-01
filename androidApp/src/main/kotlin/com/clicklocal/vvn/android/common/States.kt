package com.clicklocal.vvn.android.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.repository.VvnError

/** Altura mínima de cualquier cosa tocable. Regla táctil no negociable. */
val MinTouchTarget = 48.dp

/**
 * Error con mensaje y reintento. **Nunca una pantalla muerta**: el texto ya
 * viene del núcleo en español y el botón solo aparece si el error es reintentable.
 */
@Composable
fun ErrorState(
    error: VvnError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Text(
            text = error.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (error.isRetryable) {
            Button(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = MinTouchTarget),
            ) {
                Text("Reintentar")
            }
        }
    }
}

/** Estado vacío de la búsqueda, con salida. */
@Composable
fun NoResultsState(
    query: String,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
    suggestions: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(36.dp),
        )
        Text(
            text = "No encontramos nada para “$query”.",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (suggestions != null) {
            Text(
                text = "¿Quizá buscabas alguno de estos?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            suggestions()
        }
        OutlinedButton(
            onClick = onClearQuery,
            modifier = Modifier.heightIn(min = MinTouchTarget),
        ) {
            Text("Limpiar búsqueda")
        }
    }
}

/**
 * Esqueleto de tarjeta. Es un bloque estático y no un spinner genérico: así se
 * ve la forma de lo que viene y respeta `prefers-reduced-motion` sin esfuerzo.
 */
@Composable
fun VenueCardSkeleton(modifier: Modifier = Modifier, aspectRatio: Float = 4f / 3f) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
fun TextSkeleton(widthFraction: Float = 1f, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
fun FullScreenSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextSkeleton(0.55f)
        Spacer(Modifier.height(4.dp))
        repeat(3) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VenueCardSkeleton(Modifier.weight(1f))
                VenueCardSkeleton(Modifier.weight(1f))
            }
        }
    }
}
