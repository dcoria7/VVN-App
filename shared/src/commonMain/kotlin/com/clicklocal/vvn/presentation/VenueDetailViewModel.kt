package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.RatingSummary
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

/** Acción principal del botón fijo inferior. */
sealed class PrimaryAction {
    data class WhatsApp(val chatUrl: String, val deepLink: String) : PrimaryAction()
    data class Website(val url: String) : PrimaryAction()
    /** Sin acción: no es Pro, o el dato capturado no sirve. */
    data object None : PrimaryAction()
}

/** Fila de "Horario" ya resuelta, con el día de hoy marcado. */
data class HoursRow(
    val dayLabel: String,
    val valueLabel: String,
    val isToday: Boolean,
)

/**
 * Un bloque del menú: la categoría y sus platillos, con el precio ya formateado.
 *
 * Existe porque el agrupado estaba escrito **dos veces en las dos capas de UI**
 * (un `groupBy` en Compose y un bucle a mano en SwiftUI) y el precio estaba
 * escrito **tres** veces, con tres resultados distintos. Agrupar y formatear son
 * decisiones, no pintura: van aquí. `category` vacía = el negocio no clasificó
 * sus platillos y el bloque va sin encabezado.
 */
data class MenuGroup(
    val category: String,
    val rows: List<MenuRow>,
)

/** Una fila del menú o de servicios, con el precio ya resuelto a texto. */
data class MenuRow(
    val id: String,
    val name: String,
    val description: String?,
    /** `null` = sin precio capturado; la UI pinta "A consultar" atenuado. */
    val priceLabel: String?,
    /** Duración del servicio ("45 min"); `null` en un platillo. */
    val meta: String?,
)

/** Una promoción lista para pintar, con la vigencia ya en texto. */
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
        imageUrl = imageUrl,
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
    /** Cero significa que el visitante aún no ha emitido un voto. */
    val myStars: Int = 0,
    val error: VvnError? = null,
) {
    val canSubmit: Boolean get() = hasLoaded && !isSaving && error?.isRetryable != false
}

/** Estado de la ficha, con visibilidad y acceso Pro ya resueltos. */
data class VenueDetailState(
    val isLoading: Boolean = true,
    val error: VvnError? = null,

    val venue: Venue? = null,
    val plaza: VenuePlazaCard? = null,

    // ── Siempre visible: le sirve al vecino, no es beneficio de pago ──────────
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

    // ── Bajo el gate Pro ─────────────────────────────────────────────────────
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

    /** Secciones que tendrá la ficha al activarse (rejilla de candados). */
    val lockedFeatures: List<String> = emptyList(),
) {
    val deliveryLinks: List<com.clicklocal.vvn.rules.DeliveryLink> by lazy {
        venue?.takeIf { isPro && VenueGate.isVvn(it) }
            ?.let { com.clicklocal.vvn.rules.DeliveryLinks.from(it.contact) }.orEmpty()
    }

    val showLockedBlock: Boolean get() = !isPro
    val showHours: Boolean get() = hours.isNotEmpty()
    val showMap: Boolean get() = mapPin != null
    val hasSecondaryContent: Boolean get() = menuItems.isNotEmpty() || services.isNotEmpty()

    /**
     * El menú agrupado por categoría, **conservando el orden** que ya fijó
     * `sortOrder`: la primera aparición de cada categoría define su posición.
     *
     * Es `by lazy` y no un parámetro del constructor para no alargar el
     * inicializador que Objective-C expone a Swift, y para que agrupar cueste
     * una sola vez por estado en vez de una por recomposición.
     */
    val menuGroups: List<MenuGroup> by lazy {
        // `groupBy` conserva el orden de inserción (LinkedHashMap), que es justo
        // lo que se necesita: no se reordenan las categorías.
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

    /** Servicios en un solo bloque: no se clasifican por categoría. */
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
 * Ficha de negocio. Igual que Explorar, recalcula el estado abierto/cerrado y la
 * vigencia de las promociones **cada minuto** mientras la pantalla está visible:
 * una promo que termina en una hora tiene que ir bajando sola.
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
     * La carga en vuelo. Dos `load` concurrentes se pisan: `retry()` sobre una
     * carga lenta, o reentrar a la pantalla antes de que la anterior responda,
     * dejaban que la respuesta vieja escribiera el estado después de la nueva.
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
            _state.update { it.copy(isLoading = true, error = null) }
            when (val outcome = repository.venueDetail(id)) {
                is Outcome.Failure ->
                    _state.update { it.copy(isLoading = false, error = outcome.error) }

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
     * Vuelve a encender el recálculo por minuto al reaparecer la pantalla.
     *
     * Hace falta porque [onDisappear] apaga el ticker y el único sitio que lo
     * encendía era el camino feliz de [load]: después de un ciclo de fondo →
     * frente, la ficha se quedaba con el estado abierto/cerrado **congelado**,
     * que es exactamente el defecto de la web que este proyecto existe para
     * arreglar. Idempotente, y no recarga de red: los datos ya están en memoria.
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
        // El catálogo es una URL capturada a mano en el admin y acaba abriendo un
        // navegador, así que pasa por la misma normalización que el sitio web en
        // vez de irse cruda: sin esquema no abre, y con un esquema que no sea
        // http(s) no tiene nada que hacer en un SFSafariViewController ni en
        // Custom Tabs. Es la única salida a navegador que iba sin validar.
        val catalog = if (isPro) ExternalLinks.websiteUrl(venue.catalogPdfUrl) else null

        val phone = venue.contact.phone?.trim()
        val websiteUrl = ExternalLinks.websiteUrl(venue.contact.websiteUrl)
        val primaryAction = when {
            !isPro -> PrimaryAction.None
            venue.contact.cta == com.clicklocal.vvn.model.VenueContactCta.WHATSAPP -> {
                val chat = WhatsAppPhone.chatUrl(phone)
                val deep = WhatsAppPhone.deepLink(phone)
                if (chat != null && deep != null) PrimaryAction.WhatsApp(chat, deep)
                else PrimaryAction.None
            }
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
                // Un negocio Pro ya está gestionado por su dueño: no se le ofrece reclamarlo.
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
     * Lo que tendrá la ficha al activarse. Mismo contenido que
     * `VenueLockedSections.tsx`: comunica el alcance del plan sin dejar la
     * pantalla vacía, que es lo que hace pensar que el negocio no sirve.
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
