package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.CouponGroup
import com.clicklocal.vvn.repository.Outcome
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.Promotions
import com.clicklocal.vvn.rules.VenuePath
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

data class CouponVenue(
    val id: String,
    val name: String,
    val shareUrl: String,
    val promotions: List<PromotionCard>,
)

data class CouponsState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: VvnError? = null,
    val venues: List<CouponVenue> = emptyList(),
)

class CouponsViewModel(
    private val repository: VvnRepository,
    private val preferences: VvnPreferences,
    private val clock: () -> Instant = { Clock.System.now() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val mutableState = MutableStateFlow(CouponsState())
    val state = mutableState.asStateFlow()

    private var zone: String? = null
    private var hasLoaded = false
    private val countedPromotions = mutableSetOf<String>()
    private var isVisible = false
    private var groups = emptyList<CouponGroup>()
    private var nextCursor: String? = null
    private var failedCursor: String? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null

    fun onAppear() {
        isVisible = true
        if (zone != preferences.fraccionamientoSlug || (!hasLoaded && loadJob?.isActive != true)) {
            reload()
        } else {
            recordImpressions(visibleVenues(clock()))
        }
        if (tickerJob?.isActive != true) {
            tickerJob = scope.launch { minuteTicker(clock).collect(::project) }
        }
    }

    fun onDisappear() {
        isVisible = false
        tickerJob?.cancel()
    }

    fun reload() {
        val selected = preferences.fraccionamientoSlug
        if (zone != selected) {
            groups = emptyList()
            nextCursor = null
            hasLoaded = false
            mutableState.value = CouponsState()
            zone = selected
        }
        load(cursor = null)
    }

    fun retry() {
        if (failedCursor == null) reload() else loadMore()
    }

    fun loadMore() {
        if (loadJob?.isActive == true) return
        nextCursor?.let(::load)
    }

    private fun load(cursor: String?) {
        loadJob?.cancel()
        val requestedZone = zone
        val initial = cursor == null && groups.isEmpty()
        mutableState.update {
            it.copy(
                isLoading = initial,
                isRefreshing = cursor == null && !initial,
                isLoadingMore = cursor != null,
                error = null,
            )
        }
        loadJob = scope.launch {
            val outcome = repository.coupons(requestedZone, cursor)
            ensureActive()
            val error = when (outcome) {
                is Outcome.Success -> {
                    val page = outcome.value
                    groups = if (cursor == null) page.groups else {
                        (groups + page.groups).distinctBy { it.venueId }
                    }
                    nextCursor = page.nextCursor?.takeUnless { it == cursor }
                    hasLoaded = true
                    failedCursor = null
                    null
                }
                is Outcome.Failure -> {
                    failedCursor = cursor
                    outcome.error
                }
            }
            val venues = visibleVenues(clock())
            if (outcome is Outcome.Success && isVisible) {
                recordImpressions(venues)
            }
            mutableState.value = CouponsState(
                isLoading = false,
                hasMore = nextCursor != null,
                error = error,
                venues = venues,
            )
        }
    }

    private fun project(now: Instant) {
        mutableState.update { it.copy(venues = visibleVenues(now)) }
    }

    private fun recordImpressions(venues: List<CouponVenue>) {
        repository.analytics.promotionViews(
            venues.flatMap { it.promotions }.map { it.id }.filter { countedPromotions.add(it) },
        )
    }

    private fun visibleVenues(now: Instant): List<CouponVenue> = groups.mapNotNull { group ->
        val promotions = Promotions.live(group.promotions, now).map { it.toCard(now) }
        if (promotions.isEmpty()) return@mapNotNull null
        CouponVenue(group.venueId, group.venueName, VenuePath.DEFAULT_ORIGIN + group.venueWebPath, promotions)
    }
}
