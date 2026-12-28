package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.RatingSummary
import com.clicklocal.vvn.data.SponsoredTarget
import com.clicklocal.vvn.data.VenuePlazaCard
import com.clicklocal.vvn.model.DailyUpdate
import com.clicklocal.vvn.model.MenuItem
import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.Service
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenuePhoto
import com.clicklocal.vvn.model.VenueStatus
import com.clicklocal.vvn.model.VenueType
import com.clicklocal.vvn.repository.Outcome
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.rules.DailyUpdateFreshness
import com.clicklocal.vvn.rules.Directions
import com.clicklocal.vvn.rules.ExternalLinks
import com.clicklocal.vvn.rules.Money
import com.clicklocal.vvn.rules.Promotions
import com.clicklocal.vvn.rules.VenueCategory
import com.clicklocal.vvn.rules.VenueGate
import com.clicklocal.vvn.rules.VenueHours
import com.clicklocal.vvn.rules.VenuePath
import com.clicklocal.vvn.rules.VenueRating
import com.clicklocal.vvn.rules.WhatsAppPhone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** Primary action for the fixed bottom button. */
sealed class PrimaryAction {
    data class WhatsApp(val chatUrl: String, val deepLink: String) : PrimaryAction()
    data class Website(val url: String) : PrimaryAction()
    /** No action if the venue is outside Pro or its contact data is unusable. */
    data object None : PrimaryAction()
}

/** Prepared hours row with today marked. */
data class HoursRow(
    val dayLabel: String,
    val valueLabel: String,
    val isToday: Boolean,
)

/**
 * Menu category and dishes with formatted prices. Grouping and formatting used to disagree
 * across Compose, SwiftUI and the web. An empty `category` means the section has no
 * heading.
 */
data class MenuGroup(
    val category: String,
    val rows: List<MenuRow>,
)

/** Menu or service row with a formatted price. */
data class MenuRow(
    val id: String,
    val name: String,
    val description: String?,
    /** If there is no price, the UI shows the muted "A consultar" label. */
    val priceLabel: String?,
    /** Service duration, such as "45 min". Dishes have `null`. */
    val meta: String?,
)

/** Promotion ready for display, including its formatted validity period. */
data class PromotionCard(
    val id: String,
    val title: String,
    val description: String?,
    val badgeLabel: String,
    val code: String?,
    val imageUrl: String?,
    val terms: String?,
    val isRedeemableCoupon: Boolean,
    val validityLabel: String?,
    val isEndingSoon: Boolean,
)

internal fun Promotion.toCard(now: Instant): PromotionCard {
    val validity = Promotions.formatValidity(endsAt, now)
    return PromotionCard(
        id = id,
        title = title,
        description = description,
        badgeLabel = Promotions.badgeLabel(this),
        code = code,
        // Only HTTPS images reach native UI, as with sponsored and entrepreneur images.
        imageUrl = imageUrl?.let { SponsoredTarget("url", url = it).safeUrl() },
        terms = terms,
        isRedeemableCoupon = Promotions.isRedeemableCoupon(this),
        validityLabel = validity,
        isEndingSoon = Promotions.isEndingSoon(validity),
    )
}

data class VenueVotingState(
    val isAvailable: Boolean = false,
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val isSaving: Boolean = false,
    /** Zero means the visitor has not voted yet. */
    val myStars: Int = 0,
    val error: VvnError? = null,
) {
    val canSubmit: Boolean get() = hasLoaded && !isSaving && error?.isRetryable != false
}

/** Detail state with visibility and Pro access already resolved. */
data class VenueDetailState(
    val isLoading: Boolean = true,
    val error: VvnError? = null,

    val venue: Venue? = null,
    val plaza: VenuePlazaCard? = null,

    // ── Always-visible information for residents ──────────────────────────────
    val coverUrl: String? = null,
    val name: String = "",
    val categoryLabel: String? = null,
    val status: VenueStatus = VenueStatus.CLOSED,
    val updatedLabel: String? = null,
    val description: String? = null,
    val ratingAvgLabel: String? = null,
    val ratingCount: Int = 0,
    val showRating: Boolean = false,
    val voting: VenueVotingState = VenueVotingState(),
    val hours: List<HoursRow> = emptyList(),
    val todayHoursLabel: String? = null,
    val locationLine: String? = null,
    val isAmbulatory: Boolean = false,
    val mapPin: MapPin? = null,
    val directions: DirectionLinks? = null,
    val shareUrl: String = "",
    val showClaimBanner: Boolean = false,
    val reportWhatsAppUrl: String? = null,

    // ── Pro-only content ─────────────────────────────────────────────────────
    val isPro: Boolean = false,
    val tags: List<String> = emptyList(),
    val instagramUrl: String? = null,
    val photos: List<VenuePhoto> = emptyList(),
    val promotions: List<PromotionCard> = emptyList(),
    val dailyUpdate: DailyUpdate? = null,
    val catalogUrl: String? = null,
    val catalogUpdatedLabel: String? = null,
    val menuItems: List<MenuItem> = emptyList(),
    val menuTitle: String = "Menú",
    val services: List<Service> = emptyList(),
    val primaryAction: PrimaryAction = PrimaryAction.None,

    /** Features that will appear after activation, shown in the locked grid. */
    val lockedFeatures: List<String> = emptyList(),
) {
    val deliveryLinks: List<com.clicklocal.vvn.rules.DeliveryLink> by lazy {
        venue?.takeIf { isPro && VenueGate.isVvn(it) }
            ?.let { com.clicklocal.vvn.rules.DeliveryLinks.from(it.contact) }.orEmpty()
    }

    /** "Calificar en Google Maps" link, only for Pro venues with the button turned on. */
    val googleReviewUrl: String? by lazy {
        venue?.let { com.clicklocal.vvn.rules.GoogleReviewLink.of(it) }
    }

    val showLockedBlock: Boolean get() = !isPro
    val showHours: Boolean get() = hours.isNotEmpty()
    val showMap: Boolean get() = mapPin != null
    val hasSecondaryContent: Boolean get() = menuItems.isNotEmpty() || services.isNotEmpty()

    /**
     * Group menu items by category while preserving `sortOrder`. The first occurrence sets
     * category order. `by lazy` keeps the Objective-C initializer short and groups once per
     * state instead of per render.
     */
    val menuGroups: List<MenuGroup> by lazy {
        // `groupBy` preserves insertion order in a LinkedHashMap, keeping the category
        // order intact.
        menuItems.groupBy { it.category }
            .map { (category, items) ->
                MenuGroup(
                    category = category,
                    rows = items.map { item ->
                        MenuRow(
                            id = item.id,
                            name = item.name,
                            description = item.description,
                            priceLabel = item.price?.let(Money::format),
                            meta = null,
                        )
                    },
                )
            }
    }

    /** Put all services in one uncategorized section. */
    val serviceRows: List<MenuRow> by lazy {
        services.map { service ->
            MenuRow(
                id = service.id,
                name = service.name,
                description = service.description,
                priceLabel = service.price?.let(Money::format),
                meta = service.duration?.let { "$it min" },
            )
        }
    }

    data class MapPin(val lat: Double, val lng: Double, val label: String, val sublabel: String?)

    data class DirectionLinks(
        val appleMaps: String,
        val googleMaps: String,
        val geo: String,
        val webFallback: String,
    )
}

/**
 * Recompute open or closed status and promotion validity every minute while venue detail is
 * visible, matching Explore.
 */
class VenueDetailViewModel(
    private val repository: VvnRepository,
    private val adminWhatsApp: String? = null,
    private val clock: () -> Instant = { Clock.System.now() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val _state = MutableStateFlow(VenueDetailState())
    val state: StateFlow<VenueDetailState> = _state.asStateFlow()


    private var payloadVenue: Venue? = null
    private var payloadPlaza: VenuePlazaCard? = null
    private var payloadMenu: List<MenuItem> = emptyList()
    private var payloadServices: List<Service> = emptyList()
    private var payloadPhotos: List<VenuePhoto> = emptyList()
    private var payloadPromotions: List<Promotion> = emptyList()
    private var venueId: String? = null
    private var voting = VenueVotingState()
    private var ratingTotals: VenueRating.Value? = null
    private var ratingUnavailable = false
    private var ratingJob: Job? = null
    private val countedVenues = mutableSetOf<String>()
    private val countedPromotions = mutableSetOf<String>()
    private var isVisible = false
    private var tickerJob: Job? = null

    /**
     * Keep track of the in-flight load. Retrying or re-entering the screen during a slow
     * request could let a stale response overwrite newer state.
     */
    private var loadJob: Job? = null

    fun load(id: String) {
        isVisible = true
        if (venueId != id) {
            ratingJob?.cancel()
            ratingTotals = null
            ratingUnavailable = false
            voting = VenueVotingState()
            payloadVenue = null
            _state.value = VenueDetailState()
        }
        venueId = id
        loadJob?.cancel()
        loadJob = scope.launch {
            // Coming back from the shopping center reloads this venue. Keep its content on
            // screen so the user does not lose their place.
            _state.update { it.copy(isLoading = payloadVenue == null, error = null) }
            when (val outcome = repository.venueDetail(id)) {
                is Outcome.Failure ->
                    if (payloadVenue == null) {
                        _state.update { it.copy(isLoading = false, error = outcome.error) }
                    } else if (isVisible) {
                        startTicker()
                    }

                is Outcome.Success -> {
                    val payload = outcome.value
                    payloadVenue = payload.venue
                    payloadPlaza = payload.plaza
                    payloadMenu = payload.menuItems.sortedBy { it.sortOrder }
                    payloadServices = payload.services.sortedBy { it.sortOrder }
                    payloadPhotos = payload.photos.sortedBy { it.sortOrder }.take(MAX_PHOTOS)
                    payloadPromotions = payload.promotions
                    project(clock())
                    if (isVisible) {
                        recordImpressions()
                        startTicker()
                    }
                }
            }
        }
    }

    fun retry() {
        venueId?.let { load(it) }
    }

    fun openRating() {
        val current = state.value
        val id = current.venue?.id ?: return
        if (!current.voting.isAvailable || voting.hasLoaded || voting.isLoading) return

        updateVoting(voting.copy(isOpen = true, isLoading = true, error = null))
        ratingJob = scope.launch { finishRating(repository.rating(id)) }
    }

    fun submitRating(stars: Int) {
        val current = state.value
        val id = current.venue?.id ?: return
        if (!current.voting.isAvailable || !voting.canSubmit || stars !in 1..5 || stars == voting.myStars) return

        updateVoting(voting.copy(isSaving = true, error = null))
        ratingJob = scope.launch { finishRating(repository.submitRating(id, stars)) }
    }

    private suspend fun finishRating(outcome: Outcome<RatingSummary>) {
        currentCoroutineContext().ensureActive()
        when (outcome) {
            is Outcome.Success -> {
                val summary = outcome.value
                if (summary.sum != null && summary.count != null) {
                    ratingTotals = VenueRating.build(summary.sum, summary.count)
                }
                voting = voting.copy(
                    isLoading = false,
                    hasLoaded = true,
                    isSaving = false,
                    myStars = summary.mine ?: 0,
                    error = null,
                )
                project(clock())
            }
            is Outcome.Failure -> {
                ratingUnavailable = outcome.error.kind == VvnError.Kind.NOT_FOUND
                updateVoting(voting.copy(isLoading = false, isSaving = false, error = outcome.error))
            }
        }
    }

    private fun updateVoting(next: VenueVotingState) {
        voting = next
        _state.update { it.copy(voting = next.copy(isAvailable = it.voting.isAvailable && !ratingUnavailable)) }
    }

    /** Resolve only currently available links; opening a picker is not a delivery tap. */
    fun deliveryOpened(platform: String): String? {
        val current = state.value
        val link = current.deliveryLinks.find { it.platform == platform } ?: return null
        val venue = current.venue ?: return null
        repository.analytics.deliveryOpened(venue.id, platform)
        return link.url
    }

    /** Returns the link to open and records the tap, or `null` when there is no button. */
    fun googleReviewOpened(): String? {
        val current = state.value
        val url = current.googleReviewUrl ?: return null
        val venue = current.venue ?: return null
        repository.analytics.googleReviewOpened(venue.id)
        return url
    }

    fun recordPrimaryAction() {
        val current = state.value
        val id = current.venue?.id ?: return
        when (current.primaryAction) {
            is PrimaryAction.WhatsApp -> repository.analytics.venueContact(id, "whatsapp")
            is PrimaryAction.Website -> repository.analytics.venueContact(id, "website")
            PrimaryAction.None -> Unit
        }
    }

    /**
     * Restart the minute ticker when the screen reappears. [onDisappear] stops it, so
     * restarting only from [load] left opening status frozen after foregrounding. This
     * operation is idempotent and uses data already in memory.
     */
    fun onAppear() {
        isVisible = true
        if (payloadVenue == null) return
        project(clock())
        recordImpressions()
        startTicker()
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
        tickerJob = scope.launch {
            minuteTicker(clock).collect { project(it) }
        }
    }

    private fun recordImpressions() {
        val current = state.value
        val id = current.venue?.id ?: return
        if (countedVenues.add(id)) repository.analytics.venueView(id)
        repository.analytics.promotionViews(
            current.promotions.map { it.id }.filter { countedPromotions.add(it) },
        )
    }

    private fun project(now: Instant) {
        val venue = payloadVenue ?: return
        val isPro = VenueGate.isPro(venue)
        val isVvn = VenueGate.isVvn(venue)
        val rating = ratingTotals ?: VenueRating.of(venue)

        val hasCoords = venue.location.lat != 0.0 || venue.location.lng != 0.0
        val showMap = isVvn && !venue.location.isClosedDoor && hasCoords
        val showDirections = !venue.location.isClosedDoor && hasCoords

        val liveDaily = DailyUpdateFreshness.liveUpdateOf(venue, now)
        val livePromos = Promotions.live(payloadPromotions, now)
        // Normalize the admin-entered catalog URL like website links.
        // SFSafariViewController and Custom Tabs need a usable HTTP or HTTPS URL.
        val catalog = if (isPro) ExternalLinks.websiteUrl(venue.catalogPdfUrl) else null

        val phone = venue.contact.phone?.trim()
        val websiteUrl = ExternalLinks.websiteUrl(venue.contact.websiteUrl)
        val whatsAppLink = ExternalLinks.whatsAppLink(venue.contact.websiteUrl)
        val primaryAction = when {
            !isPro -> PrimaryAction.None
            venue.contact.cta == com.clicklocal.vvn.model.VenueContactCta.WHATSAPP -> {
                val chat = WhatsAppPhone.chatUrl(phone)
                val deep = WhatsAppPhone.deepLink(phone)
                if (chat != null && deep != null) PrimaryAction.WhatsApp(chat, deep)
                else PrimaryAction.None
            }
            // Open the business's own link as is to keep its prefilled message. The system
            // hands `wa.me` to WhatsApp when installed and to the browser otherwise.
            whatsAppLink != null -> PrimaryAction.WhatsApp(whatsAppLink, whatsAppLink)
            websiteUrl != null -> PrimaryAction.Website(websiteUrl)
            else -> PrimaryAction.None
        }

        _state.update {
            VenueDetailState(
                isLoading = false,
                error = null,
                venue = venue,
                plaza = payloadPlaza,
                coverUrl = venue.media.coverUrl ?: venue.media.logoUrl,
                name = venue.name,
                categoryLabel = VenueCategory.label(venue.category) ?: typeLabel(venue.type),
                status = VenueHours.effectiveStatus(venue, now),
                updatedLabel = venueUpdatedLabel(venue, now),
                description = venue.description.takeIf { d -> d.isNotBlank() },
                ratingAvgLabel = if (rating.show) VenueRating.formatAvg(rating.avg) else null,
                ratingCount = rating.count,
                showRating = isVvn,
                voting = voting.copy(isAvailable = isVvn && repository.supportsRatings && !ratingUnavailable),
                hours = hoursRows(venue, now),
                todayHoursLabel = venue.openingHours
                    ?.let { hours -> VenueHours.todayHoursLabel(hours, now) },
                locationLine = venue.location.address?.takeIf { a -> a.isNotBlank() }
                    ?: venue.location.reference.takeIf { r -> r.isNotBlank() },
                isAmbulatory = venue.location.isAmbulatory,
                mapPin = if (showMap) {
                    VenueDetailState.MapPin(
                        lat = venue.location.lat,
                        lng = venue.location.lng,
                        label = venue.name,
                        sublabel = venue.location.reference.takeIf { r -> r.isNotBlank() },
                    )
                } else {
                    null
                },
                directions = if (showDirections) {
                    VenueDetailState.DirectionLinks(
                        appleMaps = Directions.appleMaps(venue.location.lat, venue.location.lng),
                        googleMaps = Directions.googleMaps(venue.location.lat, venue.location.lng),
                        geo = Directions.geo(venue.location.lat, venue.location.lng, venue.name),
                        webFallback = Directions.webFallback(venue.location.lat, venue.location.lng),
                    )
                } else {
                    null
                },
                shareUrl = VenuePath.shareUrl(venue.id, venue.name),
                // A Pro venue is already managed by its owner, so hide the claim action.
                showClaimBanner = !venue.isPremium,
                reportWhatsAppUrl = adminWhatsApp?.let { admin ->
                    val text = "Hola, quiero reportar algo sobre el negocio " +
                        "\"${venue.name}\" en Vive Valle Norte: "
                    "https://wa.me/$admin?text=${urlEncode(text)}"
                },

                isPro = isPro,
                tags = if (isPro) venue.tags else emptyList(),
                instagramUrl = if (isPro) ExternalLinks.instagramProfileUrl(venue.contact.instagram) else null,
                photos = if (isPro) payloadPhotos else emptyList(),
                promotions = if (isPro) livePromos.map { promo -> promo.toCard(now) } else emptyList(),
                dailyUpdate = if (isPro) liveDaily else null,
                catalogUrl = catalog,
                catalogUpdatedLabel = if (catalog != null) formatCatalogDate(venue.catalogUpdatedOn) else null,
                menuItems = if (isPro) payloadMenu else emptyList(),
                menuTitle = if (venue.type == VenueType.PRODUCT) "Productos" else "Menú",
                services = if (isPro) payloadServices else emptyList(),
                primaryAction = primaryAction,
                lockedFeatures = if (isPro) emptyList() else lockedFeatures(venue.type),
            )
        }
    }

    private fun hoursRows(venue: Venue, now: Instant): List<HoursRow> {
        val hours = venue.openingHours ?: return emptyList()
        if (hours.isEmpty()) return emptyList()
        val today = VenueHours.nowInGuadalajara(now).day
        return hours.mapIndexed { index, day ->
            HoursRow(
                dayLabel = VenueHours.DAY_LABELS.getOrElse(index) { "" },
                valueLabel = if (day.closed) "Cerrado" else day.intervals?.joinToString(" / ") { "${it.open}–${it.close}" } ?: "${day.open}–${day.close}",
                isToday = index == today,
            )
        }
    }

    private fun typeLabel(type: VenueType): String = when (type) {
        VenueType.FOOD -> "Comida"
        VenueType.SERVICE -> "Servicios"
        VenueType.PRODUCT -> "Productos"
        VenueType.BOTH -> "Mixto"
    }

    /**
     * Preview the features available after activation. Match `VenueLockedSections.tsx` so a
     * limited listing communicates what the plan includes.
     */
    private fun lockedFeatures(type: VenueType): List<String> = buildList {
        add("Fotos")
        add(
            when (type) {
                VenueType.PRODUCT -> "Productos"
                VenueType.SERVICE -> "Servicios"
                else -> "Menú"
            },
        )
        add("Ofertas")
        add("Avisos del día")
        add("WhatsApp")
        add("Sitio web")
        add("Instagram")
        add("Etiquetas")
        if (type == VenueType.PRODUCT || type == VenueType.BOTH) add("Catálogo PDF")
    }

    private fun formatCatalogDate(raw: String?): String? {
        val parts = raw?.split("-") ?: return null
        if (parts.size < 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        val months = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio",
            "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
        )
        return "$day de ${months[month - 1]} de $year"
    }

    private fun urlEncode(text: String): String = buildString {
        for (byte in text.encodeToByteArray()) {
            val value = byte.toInt() and 0xFF
            val char = value.toChar()
            if (char.isLetterOrDigit() && value < 128 || char in "-_.~") {
                append(char)
            } else {
                append('%').append(HEX[value shr 4]).append(HEX[value and 0x0F])
            }
        }
    }

    private companion object {
        const val MAX_PHOTOS = 10
        val HEX = "0123456789ABCDEF".toCharArray()
    }
}
