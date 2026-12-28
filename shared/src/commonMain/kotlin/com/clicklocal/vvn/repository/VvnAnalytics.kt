package com.clicklocal.vvn.repository

import com.clicklocal.vvn.data.VvnWriteDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Installation events. The queue is independent of screens and navigation. */
class VvnAnalytics internal constructor(
    writer: VvnWriteDataSource?,
    scope: CoroutineScope,
    private val generalEventsEnabled: Boolean = true,
    private val venueViewsEnabled: Boolean = generalEventsEnabled,
) {
    private val opened = MutableStateFlow(false)
    private val queue = writer?.takeIf { generalEventsEnabled || venueViewsEnabled }?.let {
        Channel<suspend (VvnWriteDataSource) -> Unit>(64, BufferOverflow.DROP_OLDEST)
    }

    init {
        if (writer != null && queue != null) {
            scope.launch {
                for (event in queue) {
                    try {
                        event(writer)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // A write may have reached the server. Avoid duplicating it on
                        // retry.
                    }
                }
            }
        }
    }

    fun appOpened() {
        if (opened.compareAndSet(false, true)) enqueue { it.track("app_open", emptyMap()) }
    }

    fun tabSelected(tab: String) {
        enqueue { it.track("tab_select", mapOf("tab" to tab)) }
    }

    internal fun search(query: String, fraccionamientoId: String, hasResults: Boolean) {
        val meta = mapOf("q" to query)
        enqueue { it.track("search", meta, fraccionamientoId) }
        if (!hasResults) enqueue { it.track("search_no_results", meta, fraccionamientoId) }
    }

    internal fun venueView(id: String) {
        enqueue(enabled = venueViewsEnabled) { it.recordVenueStat(id, "view") }
    }

    internal fun plazaView(id: String) {
        enqueue { it.recordVvnStat(id, "plaza") }
    }

    internal fun plazaRent(plazaId: String, fraccionamientoId: String) {
        enqueue { it.trackPlazaRent(plazaId, fraccionamientoId) }
    }

    internal fun deliveryOpened(venueId: String, platform: String) {
        enqueue { it.trackDelivery(venueId, platform) }
    }

    internal fun googleReviewOpened(venueId: String) {
        enqueue { it.trackGoogleReview(venueId) }
    }

    internal fun venueContact(id: String, kind: String) {
        enqueue { it.recordVenueStat(id, kind) }
    }

    internal fun promotionViews(ids: List<String>) {
        ids.distinct().chunked(100).forEach { batch ->
            enqueue { it.recordPromotionStats(batch, "view") }
        }
    }

    fun promotionCopied(id: String) {
        enqueue { it.recordPromotionStats(listOf(id), "tap") }
    }

    internal fun featuredShown(placementId: String, venueId: String) {
        enqueue { it.trackDiscover("featured_impression", placementId, venueId) }
    }
    internal fun featuredOpened(placementId: String, venueId: String) {
        enqueue { it.trackDiscover("featured_open", placementId, venueId) }
    }
    internal fun sponsoredShown(campaignId: String) {
        enqueue { it.trackDiscover("sponsored_impression", campaignId) }
    }
    internal fun sponsoredDetailOpened(campaignId: String) {
        enqueue { it.trackDiscover("sponsored_detail_open", campaignId) }
    }
    internal fun sponsoredClicked(campaignId: String) {
        enqueue { it.trackDiscover("sponsored_click", campaignId) }
    }

    private fun enqueue(enabled: Boolean = generalEventsEnabled, event: suspend (VvnWriteDataSource) -> Unit) {
        if (enabled) queue?.trySend(event)
    }
}
