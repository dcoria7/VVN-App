package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VvnAnnouncement
import com.clicklocal.vvn.repository.Outcome
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.DailyUpdateFreshness
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

data class TodayUpdate(
    val venueId: String,
    val venueName: String,
    val text: String?,
    val imageUrl: String?,
)

data class TodayState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: VvnError? = null,
    val announcements: List<VvnAnnouncement> = emptyList(),
    val updates: List<TodayUpdate> = emptyList(),
)

/** Feed de toda la zona. Los avisos aparecen únicamente en la primera página. */
class TodayViewModel(
    private val repository: VvnRepository,
    private val clock: () -> Instant = { Clock.System.now() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val mutableState = MutableStateFlow(TodayState())
    val state = mutableState.asStateFlow()

    private var venues = emptyList<Venue>()
    private var hasLoaded = false
    private var nextCursor: String? = null
    private var failedCursor: String? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null

    fun onAppear() {
        if (!hasLoaded && loadJob?.isActive != true) reload()
        if (tickerJob?.isActive != true) {
            tickerJob = scope.launch {
                minuteTicker(clock).collect { now ->
                    mutableState.update { it.copy(updates = visibleUpdates(now)) }
                }
            }
        }
    }

    fun onDisappear() {
        tickerJob?.cancel()
    }

    fun reload() = load(cursor = null)

    fun loadMore() {
        if (loadJob?.isActive != true) nextCursor?.let(::load)
    }

    fun retry() {
        if (failedCursor == null) reload() else loadMore()
    }

    private fun load(cursor: String?) {
        loadJob?.cancel()
        mutableState.update {
            it.copy(
                isLoading = cursor == null && !hasLoaded,
                isRefreshing = cursor == null && hasLoaded,
                isLoadingMore = cursor != null,
                error = null,
            )
        }
        loadJob = scope.launch {
            val outcome = repository.feed(cursor)
            ensureActive()
            when (outcome) {
                is Outcome.Success -> {
                    val page = outcome.value
                    venues = if (cursor == null) page.venues.distinctBy { it.id } else {
                        (venues + page.venues).distinctBy { it.id }
                    }
                    nextCursor = page.nextCursor?.takeUnless { it == cursor }
                    hasLoaded = true
                    failedCursor = null
                    mutableState.value = TodayState(
                        isLoading = false,
                        hasMore = nextCursor != null,
                        announcements = if (cursor == null) page.announcements.filter { it.isActive }
                            else mutableState.value.announcements,
                        updates = visibleUpdates(clock()),
                    )
                }
                is Outcome.Failure -> {
                    failedCursor = cursor
                    mutableState.update {
                        it.copy(isLoading = false, isRefreshing = false, isLoadingMore = false, error = outcome.error)
                    }
                }
            }
        }
    }

    private fun visibleUpdates(now: Instant): List<TodayUpdate> = venues.mapNotNull { venue ->
        val update = DailyUpdateFreshness.liveUpdateOf(venue, now) ?: return@mapNotNull null
        TodayUpdate(
            venue.id,
            venue.name,
            update.text?.takeUnless { it.isBlank() },
            update.imageUrl?.takeUnless { it.isBlank() },
        )
    }
}
