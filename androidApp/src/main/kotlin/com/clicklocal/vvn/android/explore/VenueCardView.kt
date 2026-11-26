package com.clicklocal.vvn.android.explore

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.clicklocal.vvn.android.common.PlazaChip
import com.clicklocal.vvn.android.common.PromoBadge
import com.clicklocal.vvn.android.common.RatingBadge
import com.clicklocal.vvn.android.common.StatusPill
import com.clicklocal.vvn.android.common.VenueCardSkeleton
import com.clicklocal.vvn.presentation.VenueCard

/**
 * Tarjeta de negocio: foto 3:4 con degradado y el texto encima, igual que en la
 * web. Un negocio cerrado va atenuado y en escala de grises.
 *
 * Toda la tarjeta es un solo objetivo táctil, muy por encima de los 48 dp, y
 * lleva una sola descripción accesible en lugar de que el lector de pantalla
 * recite foto, pastilla, plaza, nombre y referencia por separado.
 */
@Composable
fun VenueCardView(
    card: VenueCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = buildString {
        append(card.name)
        append(if (card.isOpen) ", abierto" else ", cerrado")
        card.plazaName?.let { append(", en $it") }
        card.ratingAvgLabel?.let { append(", calificación $it de 5") }
        if (card.hasPromo) append(", tiene oferta")
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clearAndSetSemantics { contentDescription = description },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Box(Modifier.fillMaxSize()) {
            if (card.imageUrl != null) {
                SubcomposeAsyncImage(
                    model = card.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (card.isOpen) 1f else 0.55f),
                    // Un negocio cerrado se ve en gris: el color se reserva para
                    // lo que el vecino puede visitar ahora.
                    colorFilter = if (card.isOpen) {
                        null
                    } else {
                        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                    },
                    loading = { VenueCardSkeleton() },
                    error = { VenuePlaceholderArt() },
                )
            } else {
                VenuePlaceholderArt()
            }

            // Degradado inferior: sin esto el texto blanco se pierde en fotos claras.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.48f to Color.Black.copy(alpha = 0.10f),
                            1f to Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
            )

            StatusPill(
                status = card.status,
                compact = true,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            )
            if (card.hasPromo) {
                PromoBadge(modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (card.plazaName != null || card.ratingAvgLabel != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        card.plazaName?.let {
                            PlazaChip(it, modifier = Modifier.weight(1f, fill = false))
                        }
                        RatingBadge(card.ratingAvgLabel, card.ratingCount)
                    }
                }
                Text(
                    text = card.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                )
                card.sub?.let {
                    Text(
                        text = it,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun VenuePlaceholderArt() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Storefront,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(32.dp),
        )
    }
}
