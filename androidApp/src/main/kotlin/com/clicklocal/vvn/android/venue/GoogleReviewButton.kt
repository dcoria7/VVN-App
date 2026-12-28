package com.clicklocal.vvn.android.venue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Opens the business on Google Maps to leave a review. Shown only for Pro venues. */
@Composable
internal fun GoogleReviewButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = CircleShape,
        border = BorderStroke(1.5.dp, ink),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = ink),
    ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFF5A800), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text("Calificar en Google Maps", textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Outlined.ArrowOutward, contentDescription = null, modifier = Modifier.size(16.dp))
    }
}
