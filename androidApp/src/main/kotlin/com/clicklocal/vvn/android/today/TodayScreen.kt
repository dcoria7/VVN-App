package com.clicklocal.vvn.android.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.clicklocal.vvn.android.common.ErrorState
import com.clicklocal.vvn.android.common.SectionShape
import com.clicklocal.vvn.android.venue.SectionCard
import com.clicklocal.vvn.presentation.TodayState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayState,
    onVenueClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    contentPadding: PaddingValues,
) {
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize().padding(contentPadding),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Hoy en Valle Norte", style = MaterialTheme.typography.headlineMedium)
            }
            items(state.announcements, key = { "notice:${it.id}" }) { notice ->
                SectionCard {
                    Text(notice.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(notice.text, modifier = Modifier.padding(top = 6.dp))
                }
            }
            items(state.updates, key = { "update:${it.venueId}" }) { update ->
                SectionCard(
                    Modifier.clip(SectionShape).clickable(role = Role.Button) { onVenueClick(update.venueId) },
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(update.venueName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                    }
                    update.text?.let { Text(it, modifier = Modifier.padding(top = 6.dp)) }
                    update.imageUrl?.let { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = "Imagen de la novedad",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.padding(top = 10.dp).fillMaxWidth().aspectRatio(1.6f)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                }
            }
            item {
                val error = state.error
                when {
                    error != null -> ErrorState(error, onRetry)
                    state.isLoading || state.isLoadingMore -> {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.hasMore && !state.isRefreshing -> {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(onClick = onLoadMore) { Text("Cargar más") }
                        }
                    }
                    state.announcements.isEmpty() && state.updates.isEmpty() && !state.isRefreshing -> {
                        Column(Modifier.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Sin novedades por ahora", style = MaterialTheme.typography.titleMedium)
                            Text("Aquí aparecerán las actualizaciones de los negocios y los avisos de la zona.")
                        }
                    }
                }
            }
        }
    }
}
