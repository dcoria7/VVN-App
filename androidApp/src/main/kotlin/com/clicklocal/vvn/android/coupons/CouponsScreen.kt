package com.clicklocal.vvn.android.coupons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.android.common.ErrorState
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.android.venue.PromotionTicket
import com.clicklocal.vvn.presentation.CouponsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CouponsScreen(
    state: CouponsState,
    onPromotionCopied: (String) -> Unit,
    onVenueClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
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
                Text("Cupones de la zona", style = MaterialTheme.typography.headlineMedium)
            }
            items(state.venues, key = { it.id }) { venue ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onVenueClick(venue.id) }) {
                        Text(venue.name, style = MaterialTheme.typography.titleMedium)
                    }
                    for (promo in venue.promotions) {
                        key(promo.id) {
                            PromotionTicket(
                                promo = promo,
                                onCopyCode = {
                                    ExternalActions.copyToClipboard(context, "Código de cupón", it).also { copied ->
                                        if (copied) onPromotionCopied(promo.id)
                                    }
                                },
                                onShare = {
                                    val code = promo.code?.let { " Código: $it." }.orEmpty()
                                    val url = ExternalActions.shareUrl(venue.shareUrl, promotion = true)
                                    ExternalActions.share(context, "${promo.title}$code — ${venue.name}\n$url", promo.title)
                                },
                            )
                        }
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
                    state.hasMore -> {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(onClick = onLoadMore) { Text("Cargar más") }
                        }
                    }
                    state.venues.isEmpty() && !state.isRefreshing -> {
                        Column(Modifier.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Sin cupones vigentes", style = MaterialTheme.typography.titleMedium)
                            Text("Las ofertas y cupones de tu zona aparecerán aquí.")
                        }
                    }
                }
            }
        }
    }
}
