package com.clicklocal.vvn.android.venue

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.clicklocal.vvn.android.common.MinTouchTarget
import com.clicklocal.vvn.android.common.TextSkeleton
import com.clicklocal.vvn.android.map.VenueMap
import com.clicklocal.vvn.android.map.VenueMapFull
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.presentation.VenueDetailState

// Pieces shared by venue and plaza detail.

/**
 * The cover extends behind the status bar. Use light status icons while the detail is
 * visible so they contrast with the dark cover overlay, then restore the previous setting.
 */
@Composable
internal fun LightStatusBarIcons() {
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, it.window.decorView) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) controller.isAppearanceLightStatusBars = previous }
    }
}

@Composable
internal fun DetailLoading(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(16.dp).statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 11f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        TextSkeleton(0.4f)
        TextSkeleton(0.75f)
        TextSkeleton(0.9f)
    }
}

/** Venue tags and plaza amenities. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeywordTags(tags: List<String>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tags.forEach { tag ->
            Text(
                text = tag,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

/** Small map that opens the full-size sheet. */
@Composable
internal fun MapPreview(pin: VenueDetailState.MapPin, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        VenueMap(lat = pin.lat, lng = pin.lng, label = pin.label)
        Text(
            text = "Toca para ampliar",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun DirectionsButton(links: VenueDetailState.DirectionLinks, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    FilledTonalButton(
        onClick = { ExternalActions.openDirections(context, links.geo, links.webFallback) },
        modifier = modifier.fillMaxWidth().heightIn(min = MinTouchTarget),
    ) {
        Icon(Icons.Outlined.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Cómo llegar")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapSheet(
    title: String,
    pin: VenueDetailState.MapPin,
    directions: VenueDetailState.DirectionLinks?,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxSize()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Box(Modifier.weight(1f)) {
                VenueMapFull(lat = pin.lat, lng = pin.lng, label = pin.label)
            }
            directions?.let { DirectionsButton(it, Modifier.padding(20.dp).navigationBarsPadding()) }
        }
    }
}
