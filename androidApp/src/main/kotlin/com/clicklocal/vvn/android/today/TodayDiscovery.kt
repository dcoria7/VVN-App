package com.clicklocal.vvn.android.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.android.explore.VenueCardView
import com.clicklocal.vvn.presentation.DiscoveryState
import com.clicklocal.vvn.repository.VvnError

/** Layout coordinates exclude prefetched cards outside the visible viewport. */
@Composable
private fun exposure(id: String, viewport: Rect, shown: (String) -> Unit): Modifier {
    var bounds by remember(id) { mutableStateOf(Rect.Zero) }
    val visible by remember(viewport) { derivedStateOf { viewport.width > 0 && bounds.width > 0 && bounds.overlaps(viewport) } }
    val currentShown by rememberUpdatedState(shown)
    LaunchedEffect(visible, id) { if (visible) currentShown(id) }
    return Modifier.onGloballyPositioned { bounds = it.boundsInWindow() }
}

@Composable
fun TodayFeaturedLane(state: DiscoveryState, viewport: Rect, onShown: (String) -> Unit,
    onOpen: (String) -> Unit, onMore: () -> Unit, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.error?.let { DiscoveryError(it, onRetry) }
        if (state.featured.isNotEmpty()) {
            DiscoveryHeading("Negocios destacados")
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Same two columns, outer margins and gap as Explore.
                val cardWidth = ((maxWidth - 44.dp) / 2).coerceAtLeast(1.dp)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.featured, key = { it.placementId }) { item ->
                        VenueCardView(item.card, onClick = { onOpen(item.placementId) },
                            modifier = Modifier.width(cardWidth).then(exposure(item.placementId, viewport, onShown)))
                    }
                    if (state.hasMoreFeatured) item("more") {
                        TextButton(onClick = onMore, enabled = !state.isLoading && !state.isLoadingMoreFeatured && !state.isLoadingMoreSponsored && !state.isLoadingMoreEntrepreneurs,
                            modifier = Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Ver más") }
                    }
                }
            }
            if (state.isLoadingMoreFeatured) TodayLoadingSkeleton(TodaySkeletonKind.Featured, "Cargando destacados")
            state.featuredError?.let { DiscoveryError(it, onMore) }
        }
    }
}

@Composable
fun TodaySponsoredLane(state: DiscoveryState, viewport: Rect, onShown: (String) -> Unit,
    onOpen: (String) -> Unit, onMore: () -> Unit) {
    if (state.sponsored.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(state.sponsored, key = { it.id }) { campaign ->
                Card(onClick = { onOpen(campaign.id) }, modifier = Modifier.width(241.2.dp).then(exposure(campaign.id, viewport, onShown)),
                    shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    TodayEditorialCover(campaign.imageUrl, aspectRatio = 5f / 3f)
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Patrocinado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(campaign.title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurface, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
            if (state.hasMoreSponsored) item("more") {
                TextButton(onClick = onMore, enabled = !state.isLoading && !state.isLoadingMoreFeatured && !state.isLoadingMoreSponsored && !state.isLoadingMoreEntrepreneurs,
                    modifier = Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Ver más") }
            }
        }
        if (state.isLoadingMoreSponsored) TodayLoadingSkeleton(TodaySkeletonKind.Sponsored, "Cargando patrocinados")
        state.sponsoredError?.let { DiscoveryError(it, onMore) }
    }
}

@Composable
private fun DiscoveryHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() })
}

@Composable
private fun DiscoveryError(error: VvnError, retry: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(error.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = retry, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
            Text("Reintentar destacados y patrocinados")
        }
    }
}

@Composable
fun TodayEntrepreneursLane(state: DiscoveryState, onOpen: (String) -> Unit, onMore: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DiscoveryHeading("Zona emprendedores")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = ((maxWidth - 44.dp) / 2).coerceAtLeast(1.dp)
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(state.entrepreneurs, key = { it.id }) { entry ->
                    Column(Modifier.width(cardWidth)
                        .clickable(role = Role.Button, onClick = { onOpen(entry.id) })
                        .semantics { contentDescription = "Ver ${entry.name}, Zona emprendedores" },
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)) {
                            coil3.compose.SubcomposeAsyncImage(model = entry.safeImageUrl(), contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                                loading = { com.clicklocal.vvn.android.common.VenueCardSkeleton() },
                                error = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) })
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.body, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (state.hasMoreEntrepreneurs) item("more") {
                    TextButton(onClick = onMore, enabled = !state.isLoading && !state.isLoadingMoreFeatured && !state.isLoadingMoreSponsored && !state.isLoadingMoreEntrepreneurs,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text("Ver más") }
                }
            }
        }
        if (state.isLoadingMoreEntrepreneurs) TodayLoadingSkeleton(TodaySkeletonKind.Featured, "Cargando emprendedores")
        state.entrepreneursError?.let { error ->
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(error.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onMore) { Text("Reintentar emprendedores") }
            }
        }
    }
}
