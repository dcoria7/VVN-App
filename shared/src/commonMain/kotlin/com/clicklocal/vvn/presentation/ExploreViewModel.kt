package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.model.Fraccionamiento
import com.clicklocal.vvn.model.Parque
import com.clicklocal.vvn.model.Plaza
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VvnAnnouncement
import com.clicklocal.vvn.repository.Outcome
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.VenueCategory
import com.clicklocal.vvn.rules.VenueSearch
import com.clicklocal.vvn.rules.VenueSort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** Filter chip. "Todos" and "Parques" are special filters outside the categories. */
data class FilterChip(
    val value: String,
    val label: String,
    val isSelected: Boolean,
) {
    companion object {
        const val ALL = "__all__"
        const val PARQUES = "__parques__"
    }
}

data class ExploreState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: VvnError? = null,

    val fraccionamiento: Fraccionamiento? = null,
    val availableFraccionamientos: List<Fraccionamiento> = emptyList(),
    val plazas: List<Plaza> = emptyList(),
    val parques: List<Parque> = emptyList(),
    val announcements: List<VvnAnnouncement> = emptyList(),
    val venueCount: Int = 0,

    val query: String = "",
    val chips: List<FilterChip> = emptyList(),
    val selectedChip: String = FilterChip.ALL,

    /** Groups sorted and limited to the visible page. */
    val openVenues: List<VenueCard> = emptyList(),
    val closedVenues: List<VenueCard> = emptyList(),
    val openTotal: Int = 0,
    val closedTotal: Int = 0,

    /** Search suggestions when the query returns no results. */
    val suggestions: List<VenueCard> = emptyList(),
    val visibleParques: List<Parque> = emptyList(),
) {
    val showingParques: Boolean get() = selectedChip == FilterChip.PARQUES
    val hasMoreOpen: Boolean get() = openVenues.size < openTotal
    val hasMoreClosed: Boolean get() = closedVenues.size < closedTotal
    val isEmpty: Boolean get() = openTotal == 0 && closedTotal == 0
    val subtitle: String
        get() = "$venueCount negocios · ${plazas.size} plazas · ${parques.size} parques"
}

/**
 * Shared Explore view model so both apps agree on filtering, sorting, grouping and
 * pagination. Android wraps it in an AndroidX `ViewModel`. iOS consumes [state] as an
 * `AsyncSequence` through SKIE.
 */
class ExploreViewModel(
    private val repository: VvnRepository,
    private val preferences: VvnPreferences,
    private val clock: () -> Instant = { Clock.System.now() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val _state = MutableStateFlow(ExploreState())
    val state: StateFlow<ExploreState> = _state.asStateFlow()


    /** Raw data from the latest load. The visible state derives from this snapshot. */
    private var venues: List<Venue> = emptyList()
    private var plazasById: Map<String, Plaza> = emptyMap()
    private var venueSearchText: Map<String, String> = emptyMap()
    private var parqueSearchText: Map<String, String> = emptyMap()
    private var hasLoaded = false
    private var openVisible = PAGE
    private var closedVisible = PAGE
    private var tickerJob: Job? = null
    private var searchTrackingJob: Job? = null
    private var pendingSearch: String? = null
    private val trackedSearches = mutableSetOf<Pair<String, String>>()

    /**
     * Cancel the in-flight load before starting another. With rapid neighborhood changes or
     * refresh during a slow load, the old request could overwrite the new neighborhood's
     * state.
     */
    private var loadJob: Job? = null
    private var requestedPreference: String? = null

    /** Start loading and the minute ticker. Safe to call more than once. */
    fun onAppear() {
        if (tickerJob == null) {
            tickerJob = scope.launch {
                minuteTicker(clock).collect { recompute(it) }
            }
        }
        if (preferences.fraccionamientoSlug != requestedPreference) {
            reloadSelection()
        } else if (!hasLoaded && _state.value.error == null && loadJob?.isActive != true) {
            load(isRefresh = false)
        }
    }

    /** Stop the ticker when leaving the screen. */
    fun onDisappear() {
        tickerJob?.cancel()
        tickerJob = null
        clearPendingSearch()
    }

    fun refresh() = load(isRefresh = true)

    fun retry() = load(isRefresh = false)

    fun onQueryChange(query: String) {
        val changed = _state.value.query != query
        openVisible = PAGE
        closedVisible = PAGE
        _state.update { it.copy(query = query) }
        recompute(clock())
        if (changed) {
            clearPendingSearch()
            pendingSearch = VenueSearch.normalize(query).takeIf { it.length >= MIN_TRACKED_QUERY_LENGTH }
            scheduleSearchTracking()
        }
    }

    fun onChipSelect(value: String) {
        openVisible = PAGE
        closedVisible = PAGE
        _state.update { it.copy(selectedChip = value) }
        recompute(clock())
    }

    fun clearQuery() = onQueryChange("")

    /** Infinite scroll loads another page of open venues. */
    fun loadMoreOpen() {
        openVisible += PAGE
        recompute(clock())
    }

    fun loadMoreClosed() {
        closedVisible += PAGE
        recompute(clock())
    }

    /** Switch neighborhoods and persist the selection. */
    fun selectFraccionamiento(slug: String) {
        if (preferences.fraccionamientoSlug == slug) return
        preferences.fraccionamientoSlug = slug
        reloadSelection()
    }

    private fun reloadSelection() {
        clearPendingSearch()
        venues = emptyList()
        plazasById = emptyMap()
        venueSearchText = emptyMap()
        parqueSearchText = emptyMap()
        hasLoaded = false
        openVisible = PAGE
        closedVisible = PAGE
        _state.update {
            ExploreState(
                fraccionamiento = it.availableFraccionamientos.firstOrNull { zone -> zone.slug == preferences.fraccionamientoSlug },
                availableFraccionamientos = it.availableFraccionamientos,
                query = it.query,
                selectedChip = it.selectedChip,
            )
        }
        load(isRefresh = false)
    }

    fun close() {
        onDisappear()
        scope.cancel()
    }

    private fun load(isRefresh: Boolean) {
        loadJob?.cancel()
        val preferredSlug = preferences.fraccionamientoSlug
        requestedPreference = preferredSlug
        loadJob = scope.launch {
            _state.update {
                it.copy(isLoading = !isRefresh, isRefreshing = isRefresh, error = null)
            }

            val available = repository.fraccionamientos().valueOrNull().orEmpty()
            // Default to the previous choice. On first launch, use the first neighborhood
            // in the API's alphabetical order.
            val slug = preferredSlug?.takeIf { preferred ->
                available.isEmpty() || available.any { it.slug == preferred }
            }
                ?: available.firstOrNull()?.slug
                ?: FALLBACK_SLUG

            val outcome = repository.fraccionamiento(slug)
            ensureActive()
            if (preferences.fraccionamientoSlug != preferredSlug) return@launch
            when (outcome) {
                is Outcome.Failure -> _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = outcome.error,
                        availableFraccionamientos = available,
                    )
                }

                is Outcome.Success -> {
                    val payload = outcome.value
                    venues = payload.venues
                    plazasById = payload.plazas.associateBy { it.id }
                    venueSearchText = venues.associate { venue ->
                        venue.id to (payload.searchIndex.venues[venue.id]
                            ?: VenueSearch.haystackOf(venue, plazasById[venue.plazaId]?.name))
                    }
                    parqueSearchText = payload.parques.associate { parque ->
                        parque.id to (payload.searchIndex.parques[parque.id]
                            ?: VenueSearch.haystackOfParque(
                                parque.name,
                                parque.amenities.joinToString(" · ").ifEmpty { "Parque" },
                            ))
                    }
                    hasLoaded = true
                    requestedPreference = payload.fraccionamiento.slug
                    preferences.fraccionamientoSlug = payload.fraccionamiento.slug
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = null,
                            fraccionamiento = payload.fraccionamiento,
                            availableFraccionamientos = available,
                            plazas = payload.plazas,
                            parques = payload.parques,
                            announcements = payload.announcements.filter { a -> a.isActive },
                            venueCount = payload.venues.size,
                        )
                    }
                    recompute(clock())
                    scheduleSearchTracking()
                }
            }
        }
    }

    private fun clearPendingSearch() {
        searchTrackingJob?.cancel()
        searchTrackingJob = null
        pendingSearch = null
    }

    private fun scheduleSearchTracking() {
        val query = pendingSearch ?: return
        if (!hasLoaded || searchTrackingJob?.isActive == true) return
        searchTrackingJob = scope.launch {
            delay(SEARCH_TRACKING_DELAY_MS)
            val current = _state.value
            val fraccionamiento = current.fraccionamiento ?: return@launch
            if (current.isLoading || current.isRefreshing || current.error != null) return@launch
            pendingSearch = null
            if (current.showingParques || !trackedSearches.add(fraccionamiento.id to query)) return@launch

            // A category filter can hide a venue that is present in the catalog.
            val hasResults = if (current.selectedChip == FilterChip.ALL) {
                !current.isEmpty
            } else {
                venues.any { VenueSearch.matches(query, venueSearchText.getValue(it.id)) }
            }
            repository.analytics.search(query, fraccionamiento.id, hasResults)
        }
    }

    /**
     * Rebuild visible state from raw data on load, query edits, filter changes, pagination
     * and every minute.
     */
    private fun recompute(now: Instant) {
        // Check whether loading finished independently of whether results exist. Returning
        // early for an empty neighborhood left cards from the previous one on screen.
        if (!hasLoaded) return

        // Show only categories with a venue and use VENUE_CATEGORIES to order the filter
        // chips.
        val present = VenueCategory.ALL.filter { option ->
            venues.any { it.category == option.value }
        }
        val chips = buildList {
            add(FilterChip(FilterChip.ALL, "Todos", false))
            present.forEach { add(FilterChip(it.value, it.label, false)) }
            if (_state.value.parques.isNotEmpty()) {
                add(FilterChip(FilterChip.PARQUES, "Parques", false))
            }
        }
        // Fall back to "Todos" if the active category disappears.
        val selected = if (chips.any { it.value == _state.value.selectedChip }) {
            _state.value.selectedChip
        } else {
            FilterChip.ALL
        }

        val normalizedQuery = VenueSearch.normalize(_state.value.query)
        val byCategory = when (selected) {
            FilterChip.ALL, FilterChip.PARQUES -> venues
            else -> venues.filter { it.category == selected }
        }
        val matching = if (selected == FilterChip.PARQUES) {
            emptyList()
        } else {
            byCategory.filter { VenueSearch.matches(normalizedQuery, venueSearchText.getValue(it.id)) }
        }
        val visibleParques = if (selected == FilterChip.PARQUES) {
            _state.value.parques.filter { VenueSearch.matches(normalizedQuery, parqueSearchText.getValue(it.id)) }
        } else {
            emptyList()
        }
        val noResults = if (selected == FilterChip.PARQUES) visibleParques.isEmpty() else matching.isEmpty()

        val groups = VenueSort.group(matching, now)
        val suggestions = if (noResults && normalizedQuery.isNotEmpty()) {
            venues.map { venue ->
                venue to VenueSearch.suggestionScore(
                    normalizedQuery,
                    venueSearchText.getValue(venue.id),
                )
            }
                .filter { (_, score) -> score >= VenueSearch.SUGGESTION_THRESHOLD }
                .sortedByDescending { (_, score) -> score }
                .take(SUGGESTION_LIMIT)
                .map { (venue, _) -> VenueCard.of(venue, plazasById, now) }
        } else {
            emptyList()
        }

        _state.update { current ->
            current.copy(
                chips = chips.map { it.copy(isSelected = it.value == selected) },
                selectedChip = selected,
                openVenues = groups.open.take(openVisible)
                    .map { VenueCard.of(it, plazasById, now) },
                closedVenues = groups.closed.take(closedVisible)
                    .map { VenueCard.of(it, plazasById, now) },
                openTotal = groups.open.size,
                closedTotal = groups.closed.size,
                suggestions = suggestions,
                visibleParques = visibleParques,
            )
        }
    }

    private companion object {
        /** Load ten per group, matching the web. Mobile uses infinite scrolling. */
        const val PAGE = 10
        const val SUGGESTION_LIMIT = 3
        const val FALLBACK_SLUG = "capital-norte"
        const val MIN_TRACKED_QUERY_LENGTH = 3
        const val SEARCH_TRACKING_DELAY_MS = 900L
    }
}
