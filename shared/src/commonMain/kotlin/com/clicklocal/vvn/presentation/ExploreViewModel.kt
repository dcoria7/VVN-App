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

/** Chip de la fila de filtros. "Todos" y "Parques" no son giros. */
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

    /** Grupos ya ordenados y recortados a la página visible. */
    val openVenues: List<VenueCard> = emptyList(),
    val closedVenues: List<VenueCard> = emptyList(),
    val openTotal: Int = 0,
    val closedTotal: Int = 0,

    /** "¿Quizá buscabas…?" cuando la búsqueda no dio nada. */
    val suggestions: List<VenueCard> = emptyList(),
) {
    val showingParques: Boolean get() = selectedChip == FilterChip.PARQUES
    val hasMoreOpen: Boolean get() = openVenues.size < openTotal
    val hasMoreClosed: Boolean get() = closedVenues.size < closedTotal
    val isEmpty: Boolean get() = openTotal == 0 && closedTotal == 0
    val subtitle: String
        get() = "$venueCount negocios · ${plazas.size} plazas · ${parques.size} parques"
}

/**
 * Pantalla Explorar. Vive en el núcleo porque el filtrado, el orden, la
 * agrupación y la paginación tienen que dar exactamente lo mismo en las dos apps.
 *
 * Cada app la envuelve a su manera: en Android con un `ViewModel` de androidx,
 * en iOS consumiendo [state] como `AsyncSequence` vía SKIE.
 */
class ExploreViewModel(
    private val repository: VvnRepository,
    private val preferences: VvnPreferences,
    private val clock: () -> Instant = { Clock.System.now() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val _state = MutableStateFlow(ExploreState())
    val state: StateFlow<ExploreState> = _state.asStateFlow()


    /** Datos crudos de la última carga; la vista se deriva de aquí. */
    private var venues: List<Venue> = emptyList()
    private var plazasById: Map<String, Plaza> = emptyMap()
    private var hasLoaded = false
    private var openVisible = PAGE
    private var closedVisible = PAGE
    private var tickerJob: Job? = null
    private var searchTrackingJob: Job? = null
    private var pendingSearch: String? = null
    private val trackedSearches = mutableSetOf<Pair<String, String>>()

    /**
     * La carga en vuelo. Se cancela antes de empezar otra porque dos cargas
     * concurrentes se pisan: `selectFraccionamiento` vacía `venues` y arranca una
     * nueva, pero la anterior sigue viva y al terminar escribe los negocios del
     * coto **viejo** sobre el estado del nuevo. Se reproduce con dos toques
     * rápidos en el selector, y con pull-to-refresh sobre una carga lenta.
     */
    private var loadJob: Job? = null
    private var requestedPreference: String? = null

    /** Arranca la carga y el recálculo por minuto. Idempotente. */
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

    /** Suelta el ticker al salir de la pantalla. */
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

    /** Scroll infinito: una página más de abiertos. */
    fun loadMoreOpen() {
        openVisible += PAGE
        recompute(clock())
    }

    fun loadMoreClosed() {
        closedVisible += PAGE
        recompute(clock())
    }

    /** Cambia de fraccionamiento y lo **persiste** como preferencia. */
    fun selectFraccionamiento(slug: String) {
        if (preferences.fraccionamientoSlug == slug) return
        preferences.fraccionamientoSlug = slug
        reloadSelection()
    }

    private fun reloadSelection() {
        clearPendingSearch()
        venues = emptyList()
        plazasById = emptyMap()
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
            // Default: lo que el vecino eligió la última vez; si nunca eligió, el
            // primero de la lista (orden alfabético, el de la API).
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

            // Un filtro de giro puede ocultar un negocio que sí está en el catálogo.
            val hasResults = if (current.selectedChip == FilterChip.ALL) {
                !current.isEmpty
            } else {
                venues.any { VenueSearch.matches(query, VenueSearch.haystackOf(it, plazasById[it.plazaId]?.name)) }
            }
            repository.analytics.search(query, fraccionamiento.id, hasResults)
        }
    }

    /**
     * Rehace la vista desde los datos crudos. Se llama al cargar, al escribir en
     * el buscador, al cambiar de chip, al pedir más y **cada minuto**.
     */
    private fun recompute(now: Instant) {
        // Se mide "ya cargó" y no "hay negocios": un coto legítimamente vacío
        // dejaba en pantalla las tarjetas del coto anterior, porque el early
        // return conservaba el estado viejo en vez de vaciarlo.
        if (!hasLoaded) return

        // Solo los giros que tienen al menos un negocio, en el orden curado:
        // el orden de VENUE_CATEGORIES define el orden de los chips.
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
        // Si el chip activo era un giro que dejó de existir, cae a "Todos".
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
            byCategory.filter { venue ->
                VenueSearch.matches(
                    normalizedQuery,
                    VenueSearch.haystackOf(venue, venue.plazaId?.let { plazasById[it]?.name }),
                )
            }
        }

        val groups = VenueSort.group(matching, now)
        val suggestions = if (matching.isEmpty() && normalizedQuery.isNotEmpty()) {
            venues.map { venue ->
                venue to VenueSearch.suggestionScore(
                    normalizedQuery,
                    VenueSearch.haystackOf(venue, venue.plazaId?.let { plazasById[it]?.name }),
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
            )
        }
    }

    private companion object {
        /** 10 por grupo, igual que la web; en la app es scroll infinito. */
        const val PAGE = 10
        const val SUGGESTION_LIMIT = 6
        const val FALLBACK_SLUG = "capital-norte"
        const val MIN_TRACKED_QUERY_LENGTH = 3
        const val SEARCH_TRACKING_DELAY_MS = 900L
    }
}
