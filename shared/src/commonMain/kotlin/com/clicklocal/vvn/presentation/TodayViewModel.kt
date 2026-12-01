package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.BlogPost
import com.clicklocal.vvn.data.BlogReadingBlock
import com.clicklocal.vvn.data.readingBlocks
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.data.CouponGroup
import com.clicklocal.vvn.data.DiscoverPayload
import com.clicklocal.vvn.model.VvnAnnouncement
import com.clicklocal.vvn.repository.Outcome
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.DailyUpdateFreshness
import com.clicklocal.vvn.rules.Promotions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.Duration.Companion.hours

data class TodayUpdate(
    val venueId: String,
    val venueName: String,
    val text: String?,
    val imageUrl: String?,
    val updatedAt: String? = null,
)

data class TodayStory(
    val id: String,
    val venueId: String,
    val venueName: String,
    val imageUrl: String,
    val text: String?,
    val expiresAtMillis: Long,
)

object StoryPlayback {
    val durationSeconds: Double = 8.0
}

data class TodayState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: VvnError? = null,
    val announcements: List<VvnAnnouncement> = emptyList(),
    val updates: List<TodayUpdate> = emptyList(),
    val offers: List<TodayOffer> = emptyList(),
    val isOffersLoading: Boolean = true,
    val offersError: VvnError? = null,
    val posts: List<BlogPost> = emptyList(),
    val isPostsLoading: Boolean = true,
    val postsError: VvnError? = null,
    val article: BlogPost? = null,
    val articleBlocks: List<BlogReadingBlock> = emptyList(),
    val isArticleLoading: Boolean = false,
    val articleError: VvnError? = null,
    val discovery: DiscoveryState = DiscoveryState(),
) {
    /** Reuse the day update: one photo per business, never text-only stories. */
    val stories: List<TodayStory> get() = updates.mapNotNull { update ->
        val image = update.imageUrl?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val published = update.updatedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
            ?: return@mapNotNull null
        TodayStory("${update.venueId}:${update.updatedAt}", update.venueId, update.venueName,
            image, update.text, (published + 24.hours).toEpochMilliseconds())
    }
}

data class TodayOffer(val venueId: String, val venueName: String, val promotion: PromotionCard)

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
    private var offersJob: Job? = null
    private var offerGroups = emptyList<CouponGroup>()
    private var offersLoaded = false
    private var postsJob: Job? = null
    private var postsLoaded = false
    private var articleJob: Job? = null
    private var articleSlug: String? = null
    private val countedOffers = mutableSetOf<String>()
    private var discoveryPayload = DiscoverPayload()
    private var discoveryJob: Job? = null
    private var discoveryExpiryJob: Job? = null
    private val countedFeatured = mutableSetOf<String>()
    private val countedSponsored = mutableSetOf<String>()

    fun onAppear() {
        countedFeatured.clear()
        countedSponsored.clear()
        updateDiscovery(clock())
        scheduleDiscoveryExpiry()
        if (discoveryJob?.isActive != true) retryDiscovery()
        // Returning from Mi negocio must fetch newly published stories. The
        // ticker only expires local updates; it cannot discover new ones.
        if (loadJob?.isActive != true) load(cursor = null)
        if (!offersLoaded && offersJob?.isActive != true) retryOffers()
        if (!postsLoaded && postsJob?.isActive != true) retryPosts()
        if (tickerJob?.isActive != true) {
            tickerJob = scope.launch {
                minuteTicker(clock).collect { now ->
                    mutableState.update { it.copy(updates = visibleUpdates(now), offers = visibleOffers(now), discovery = discoveryPayload.project(it.discovery, now)) }
                }
            }
        }
    }

    fun onDisappear() {
        tickerJob?.cancel()
        discoveryExpiryJob?.cancel()
    }

    fun reload() {
        load(cursor = null)
        retryOffers()
        retryPosts()
        retryDiscovery()
    }

    fun retryDiscovery() = loadDiscovery(null)
    fun loadMoreFeatured() {
        if (discoveryJob?.isActive != true && mutableState.value.discovery.hasMoreFeatured) discoveryPayload.featuredVenues.nextCursor?.let { loadDiscovery("featured", it) }
    }
    fun loadMoreSponsored() {
        if (discoveryJob?.isActive != true && mutableState.value.discovery.hasMoreSponsored) discoveryPayload.sponsored.nextCursor?.let { loadDiscovery("sponsored", it) }
    }

    fun loadMoreEntrepreneurs() {
        if (discoveryJob?.isActive != true && mutableState.value.discovery.hasMoreEntrepreneurs) discoveryPayload.entrepreneurs.nextCursor?.let { loadDiscovery("entrepreneurs", it) }
    }

    fun entrepreneurOpened(id: String): com.clicklocal.vvn.data.Entrepreneur? {
        updateDiscovery(clock())
        return mutableState.value.discovery.entrepreneurs.find { it.id == id }
    }

    private fun loadDiscovery(lane: String?, cursor: String? = null) {
        discoveryJob?.cancel()
        mutableState.update { it.copy(discovery = it.discovery.copy(
            isLoading = lane == null, isLoadingMoreFeatured = lane == "featured", isLoadingMoreSponsored = lane == "sponsored",
            isLoadingMoreEntrepreneurs = lane == "entrepreneurs",
            error = null, featuredError = if (lane == null || lane == "featured") null else it.discovery.featuredError,
            sponsoredError = if (lane == null || lane == "sponsored") null else it.discovery.sponsoredError,
            entrepreneursError = if (lane == null || lane == "entrepreneurs") null else it.discovery.entrepreneursError,
        )) }
        discoveryJob = scope.launch {
            val result = repository.discover(if (lane == "featured") cursor else null, if (lane == "sponsored") cursor else null, if (lane == "entrepreneurs") cursor else null)
            ensureActive()
            when (result) {
                is Outcome.Success -> {
                    val page = result.value
                    discoveryPayload = when (lane) {
                        "featured" -> discoveryPayload.copy(
                            featuredVenues = page.featuredVenues.copy(
                                items = if (!page.featuredVenues.visible) emptyList() else
                                    (discoveryPayload.featuredVenues.items + page.featuredVenues.items).distinctBy { it.placementId },
                                nextCursor = page.featuredVenues.nextCursor?.takeUnless { it == cursor },
                            ),
                            plazas = (discoveryPayload.plazas + page.plazas).distinctBy { it.id },
                        )
                        "sponsored" -> discoveryPayload.copy(sponsored = page.sponsored.copy(
                            items = if (!page.sponsored.visible) emptyList() else
                                (discoveryPayload.sponsored.items + page.sponsored.items).distinctBy { it.id },
                            nextCursor = page.sponsored.nextCursor?.takeUnless { it == cursor },
                        ))
                        "entrepreneurs" -> discoveryPayload.copy(entrepreneurs = page.entrepreneurs.copy(
                            items = if (!page.entrepreneurs.visible) emptyList() else
                                (discoveryPayload.entrepreneurs.items + page.entrepreneurs.items).distinctBy { it.id },
                            nextCursor = page.entrepreneurs.nextCursor?.takeUnless { it == cursor },
                        ))
                        else -> page
                    }
                    mutableState.update { it.copy(discovery = discoveryPayload.project(it.discovery.copy(
                        isLoading = false, isLoadingMoreFeatured = false, isLoadingMoreSponsored = false, isLoadingMoreEntrepreneurs = false,
                        error = null,
                        featuredError = if (lane == null || lane == "featured") null else it.discovery.featuredError,
                        sponsoredError = if (lane == null || lane == "sponsored") null else it.discovery.sponsoredError,
                        entrepreneursError = if (lane == null || lane == "entrepreneurs") null else it.discovery.entrepreneursError,
                    ), clock())) }
                    scheduleDiscoveryExpiry()
                }
                is Outcome.Failure -> mutableState.update { it.copy(discovery = it.discovery.copy(
                    isLoading = false, isLoadingMoreFeatured = false, isLoadingMoreSponsored = false, isLoadingMoreEntrepreneurs = false,
                    error = if (lane == null) result.error else null,
                    featuredError = if (lane == "featured") result.error else it.discovery.featuredError,
                    sponsoredError = if (lane == "sponsored") result.error else it.discovery.sponsoredError,
                    entrepreneursError = if (lane == "entrepreneurs") result.error else it.discovery.entrepreneursError,
                )) }
            }
        }
    }

    private fun updateDiscovery(now: Instant) {
        mutableState.update { it.copy(discovery = discoveryPayload.project(it.discovery, now)) }
    }

    /** Exact local expiry, including while the public payload remains cached. */
    private fun scheduleDiscoveryExpiry() {
        discoveryExpiryJob?.cancel()
        discoveryExpiryJob = scope.launch {
            while (true) {
                val now = clock()
                val dates = discoveryPayload.featuredVenues.items.flatMap { listOfNotNull(it.startsAt, it.endsAt) } +
                    discoveryPayload.sponsored.items.flatMap { listOfNotNull(it.startsAt, it.endsAt) } +
                    discoveryPayload.entrepreneurs.items.flatMap { listOfNotNull(it.startsAt, it.endsAt) }
                val next = dates.mapNotNull { com.clicklocal.vvn.rules.parseInstantOrNull(it) }.filter { it > now }.minOrNull() ?: break
                delay((next - now).inWholeMilliseconds.coerceAtLeast(1))
                updateDiscovery(clock())
            }
        }
    }

    fun featuredShown(placementId: String) {
        updateDiscovery(clock())
        mutableState.value.discovery.featured.find { it.placementId == placementId }?.let {
            if (countedFeatured.add(placementId)) repository.analytics.featuredShown(placementId, it.card.id)
        }
    }
    fun featuredOpened(placementId: String): String? {
        updateDiscovery(clock())
        val item = mutableState.value.discovery.featured.find { it.placementId == placementId } ?: return null
        repository.analytics.featuredOpened(placementId, item.card.id)
        return item.card.id
    }
    fun sponsoredShown(campaignId: String) {
        updateDiscovery(clock())
        if (mutableState.value.discovery.sponsored.any { it.id == campaignId } && countedSponsored.add(campaignId)) {
            repository.analytics.sponsoredShown(campaignId)
        }
    }
    fun sponsoredDetailOpened(campaignId: String): com.clicklocal.vvn.data.SponsoredCampaign? {
        updateDiscovery(clock())
        val item = mutableState.value.discovery.sponsored.find { it.id == campaignId } ?: return null
        repository.analytics.sponsoredDetailOpened(campaignId)
        return item
    }

    fun sponsoredOpened(campaignId: String): com.clicklocal.vvn.data.SponsoredTarget? {
        updateDiscovery(clock())
        val item = mutableState.value.discovery.sponsored.find { it.id == campaignId } ?: return null
        repository.analytics.sponsoredClicked(campaignId)
        return item.target
    }

    fun retryOffers() {
        offersJob?.cancel()
        mutableState.update { it.copy(isOffersLoading = true, offersError = null) }
        offersJob = scope.launch {
            val result = repository.coupons(null, null)
            ensureActive()
            when (result) {
                is Outcome.Success -> {
                    offerGroups = result.value.groups.distinctBy { it.venueId }
                    offersLoaded = true
                    mutableState.update { it.copy(offers = visibleOffers(clock()), isOffersLoading = false, offersError = null) }
                }
                is Outcome.Failure -> mutableState.update {
                    it.copy(isOffersLoading = false, offersError = result.error)
                }
            }
        }
    }

    fun retryPosts() {
        postsJob?.cancel()
        mutableState.update { it.copy(isPostsLoading = true, postsError = null) }
        postsJob = scope.launch {
            val result = repository.blog()
            ensureActive()
            when (result) {
                is Outcome.Success -> {
                    postsLoaded = true
                    mutableState.update { it.copy(
                        posts = result.value.posts.distinctBy { post -> post.id }.take(6),
                        isPostsLoading = false, postsError = null,
                    ) }
                }
                is Outcome.Failure -> mutableState.update { it.copy(isPostsLoading = false, postsError = result.error) }
            }
        }
    }

    fun openPost(slug: String) {
        articleJob?.cancel()
        articleSlug = slug
        mutableState.update { it.copy(article = null, articleBlocks = emptyList(), isArticleLoading = true, articleError = null) }
        articleJob = scope.launch {
            val result = repository.blogPost(slug)
            ensureActive()
            when (result) {
                is Outcome.Success -> mutableState.update { it.copy(
                    article = result.value.post, articleBlocks = result.value.readingBlocks(),
                    isArticleLoading = false, articleError = null,
                ) }
                is Outcome.Failure -> mutableState.update { it.copy(isArticleLoading = false, articleError = result.error) }
            }
        }
    }

    fun retryArticle() { articleSlug?.let(::openPost) }
    fun closeArticle() {
        articleJob?.cancel()
        articleSlug = null
        mutableState.update { it.copy(article = null, articleBlocks = emptyList(), isArticleLoading = false, articleError = null) }
    }

    /** Count only cards rendered by the UI, once per screen instance. */
    fun offerShown(id: String) {
        if (mutableState.value.offers.any { it.promotion.id == id } && countedOffers.add(id)) {
            repository.analytics.promotionViews(listOf(id))
        }
    }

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
                    mutableState.update { it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        hasMore = nextCursor != null,
                        error = null,
                        announcements = if (cursor == null) page.announcements.filter { it.isActive }
                            else it.announcements,
                        updates = visibleUpdates(clock()),
                    ) }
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

    // One current offer per business, at most three; the complete list lives in Cupones.
    private fun visibleOffers(now: Instant): List<TodayOffer> = offerGroups.mapNotNull { group ->
        val promotion = Promotions.live(group.promotions, now).firstOrNull() ?: return@mapNotNull null
        TodayOffer(group.venueId, group.venueName, promotion.toCard(now))
    }.distinctBy { it.promotion.id }.take(3)

    private fun visibleUpdates(now: Instant): List<TodayUpdate> = venues.mapNotNull { venue ->
        val update = DailyUpdateFreshness.liveUpdateOf(venue, now) ?: return@mapNotNull null
        TodayUpdate(
            venue.id,
            venue.name,
            update.text?.takeUnless { it.isBlank() },
            update.imageUrl?.takeUnless { it.isBlank() },
            update.updatedAt,
        )
    }
}
