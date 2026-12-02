package com.clicklocal.vvn.android.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clicklocal.vvn.android.theme.Brand
import com.clicklocal.vvn.android.theme.vvn
import com.clicklocal.vvn.model.VenueStatus

/**
 * Open or closed status badge. An accessible text label communicates status to screen
 * readers and to people who cannot distinguish green from gray.
 */
@Composable
fun StatusPill(
    status: VenueStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val isOpen = status == VenueStatus.OPEN
    val label = if (isOpen) "Abierto" else "Cerrado"
    val background = if (isOpen) {
        Brand.Green
    } else {
        Color(0xFF6B7280)
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp)
            .clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = if (compact) 11.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Amber "Oferta" badge, matching the website. */
@Composable
fun PromoBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Brand.OfferPill)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = "Tiene oferta vigente" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.LocalOffer,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(11.dp),
        )
        Text(
            text = "Oferta",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Average rating. The shared layer supplies a null `avgLabel` below three votes, so the
 * badge is hidden.
 */
@Composable
fun RatingBadge(
    avgLabel: String?,
    count: Int,
    modifier: Modifier = Modifier,
    onSurface: Boolean = false,
) {
    if (avgLabel == null) return
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (onSurface) MaterialTheme.vvn.greenWash else Color.White.copy(alpha = 0.92f))
            .padding(horizontal = 7.dp, vertical = 3.dp)
            .clearAndSetSemantics {
                contentDescription = "Calificación $avgLabel de 5, $count votos"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = Brand.Green,
            modifier = Modifier.size(11.dp),
        )
        Text(
            text = avgLabel,
            color = Brand.Green,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Shopping center label over the card photo. */
@Composable
fun PlazaChip(name: String, modifier: Modifier = Modifier) {
    Text(
        text = name,
        color = Brand.Green,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Business category pill with a colored dot, used on the detail screen. */
@Composable
fun CategoryPill(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Hairline divider matching the website. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.outlineVariant)
            .then(Modifier.size(width = 0.dp, height = 1.dp)),
    )
}

/** Rounded section container matching the white surface on the website. */
val SectionShape = RoundedCornerShape(20.dp)
