package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.PlazaPayload
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueStatus
import com.clicklocal.vvn.repository.Outcome
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.Directions
import com.clicklocal.vvn.rules.VenueCategory
import com.clicklocal.vvn.rules.VenueHours
import com.clicklocal.vvn.rules.VenueRating
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** Business row inside a shopping center, matching the web list. */
data class PlazaVenueRow(
    val id: String,
    val name: String,
    /** Logo first, then cover. */
    val imageUrl: String?,
    /** Category, floor, unit number and note, such as "Cafetería · Planta alta · Local 4". */
    val detail: String?,
    val status: VenueStatus,
    val hasPromo: Boolean,
    /** `null` when there are too few votes to show the average. */
    val ratingAvgLabel: String?,
    val ratingCount: Int,
)

data class PlazaDetailState(
    val isLoading: Boolean = true,
    val error: VvnError? = null,
    val name: String = "",
    val coverUrl: String? = null,
    /** Zone and number of businesses. */
    val subtitle: String = "",
    val description: String? = null,
    val amenities: List<String> = emptyList(),
    val mapPin: VenueDetailState.MapPin? = null,
    val directions: VenueDetailState.DirectionLinks? = null,
    val venues: List<PlazaVenueRow> = emptyList(),
    /** Prefilled WhatsApp text for "¿Quieres rentar en esta plaza?". */
    val rentMessage: String = "",
)

/**
 * Shopping center detail. Keeps the API order (the same as the web) and recomputes opening
 * status every minute while visible.
 *
 * Returning from one of its businesses calls [load] again with the same ID. Loaded content
 * stays on screen while it refreshes, so the list keeps its scroll position.
 */
class PlazaDetailViewModel(
    private val repository: VvnRepository,
    private val clock: () -> Instant = { Clock.System.now() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val _state = MutableStateFlow(PlazaDetailState())
    val state: StateFlow<PlazaDetailState> = _state.asStateFlow()

    private var plazaId: String? = null
    private var payload: PlazaPayload? = null
    private var viewRecorded = false
    private var isVisible = false
    private var loadJob: Job? = null
    private var tickerJob: Job? = null

    fun load(id: String) {
        isVisible = true
        if (plazaId != id) {
            plazaId = id
            payload = null
            viewRecorded = false
        }
        if (payload == null) _state.value = PlazaDetailState() else startTicker()
        loadJob?.cancel()
        loadJob = scope.launch {
            when (val outcome = repository.plaza(id)) {
                // A failed refresh keeps the content that is already on screen.
                is Outcome.Failure -> if (payload == null) {
                    _state.value = PlazaDetailState(isLoading = false, error = outcome.error)
                }
                is Outcome.Success -> {
                    payload = outcome.value
                    project(clock())
                    if (!viewRecorded) {
                        viewRecorded = true
                        repository.analytics.plazaView(id)
                    }
                    if (isVisible) startTicker()
                }
            }
        }
    }

    fun retry() {
        plazaId?.let(::load)
    }

    fun recordRentTap() {
        val plaza = payload?.plaza ?: return
        repository.analytics.plazaRent(plaza.id, plaza.fraccionamientoId)
    }

    fun onDisappear() {
        isVisible = false
        tickerJob?.cancel()
        tickerJob = null
    }

    fun close() {
        onDisappear()
        scope.cancel()
    }

    private fun startTicker() {
        if (tickerJob != null) return
        tickerJob = scope.launch { minuteTicker(clock).collect { project(it) } }
    }

    private fun project(now: Instant) {
        val (plaza, venues) = payload ?: return
        val lat = plaza.lat
        val lng = plaza.lng
        val hasCoords = lat != null && lng != null && (lat != 0.0 || lng != 0.0)
        val count = if (venues.size == 1) "1 local" else "${venues.size} locales"
        _state.value = PlazaDetailState(
            isLoading = false,
            name = plaza.name,
            coverUrl = plaza.coverUrl,
            subtitle = listOfNotNull(plaza.zona?.takeIf { it.isNotBlank() }, count).joinToString(" · "),
            description = plaza.description?.trim()?.takeIf { it.isNotEmpty() },
            amenities = plaza.amenities.filter { it.isNotBlank() }.distinct(),
            mapPin = if (hasCoords) VenueDetailState.MapPin(lat, lng, plaza.name, count) else null,
            directions = if (hasCoords) {
                VenueDetailState.DirectionLinks(
                    appleMaps = Directions.appleMaps(lat, lng),
                    googleMaps = Directions.googleMaps(lat, lng),
                    geo = Directions.geo(lat, lng, plaza.name),
                    webFallback = Directions.webFallback(lat, lng),
                )
            } else {
                null
            },
            venues = venues.map { it.toRow(now) },
            rentMessage = "Hola, me interesa rentar un local en la plaza \"${plaza.name}\". " +
                "¿Me pueden dar informes?",
        )
    }

    private fun Venue.toRow(now: Instant): PlazaVenueRow {
        val rating = VenueRating.of(this)
        return PlazaVenueRow(
            id = id,
            name = name,
            imageUrl = media.logoUrl ?: media.coverUrl,
            detail = listOfNotNull(
                VenueCategory.label(category),
                floor,
                localNumber?.takeIf { it.isNotBlank() }?.let { "Local $it" },
                locationNote,
            ).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotEmpty() },
            status = VenueHours.effectiveStatus(this, now),
            hasPromo = hasPromo,
            ratingAvgLabel = if (rating.show) VenueRating.formatAvg(rating.avg) else null,
            ratingCount = rating.count,
        )
    }
}
