package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.*
import com.clicklocal.vvn.repository.VvnError
import com.clicklocal.vvn.rules.parseInstantOrNull
import kotlin.time.Instant

data class FeaturedCard(val placementId: String, val card: VenueCard)
data class DiscoveryState(
    val featured: List<FeaturedCard> = emptyList(),
    val sponsored: List<SponsoredCampaign> = emptyList(),
    val entrepreneurs: List<Entrepreneur> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMoreFeatured: Boolean = false,
    val isLoadingMoreSponsored: Boolean = false,
    val isLoadingMoreEntrepreneurs: Boolean = false,
    val hasMoreFeatured: Boolean = false,
    val hasMoreSponsored: Boolean = false,
    val hasMoreEntrepreneurs: Boolean = false,
    val error: VvnError? = null,
    val featuredError: VvnError? = null,
    val sponsoredError: VvnError? = null,
    val entrepreneursError: VvnError? = null,
    val sectionOrder: List<String> = DiscoverSections.defaultOrder,
    val hiddenSections: List<String> = emptyList(),
) {
    /** Filtrar antes de renderizar evita dejar espacios por swimlanes vacíos. */
    val visibleSections: List<String> get() = sectionOrder.filter { section ->
        section !in hiddenSections && when (section) {
            "featured_venues" -> featured.isNotEmpty() || error != null
            "sponsored" -> sponsored.isNotEmpty()
            "entrepreneurs" -> entrepreneurs.isNotEmpty()
            else -> true
        }
    }
}

internal fun placementIsLive(startsAt: String, endsAt: String?, now: Instant): Boolean {
    val start = parseInstantOrNull(startsAt) ?: return false
    val end = endsAt?.let { parseInstantOrNull(it) ?: return false }
    return start <= now && (end == null || now < end)
}

internal fun DiscoverPayload.project(previous: DiscoveryState, now: Instant): DiscoveryState {
    val plazaNamesById = plazas.associate { it.id to it.name }
    return previous.copy(
        sectionOrder = DiscoverSections.normalize(sectionOrder),
        hiddenSections = hiddenSections.filter { it in DiscoverSections.defaultOrder }.distinct(),
        featured = if (!featuredVenues.visible) emptyList() else featuredVenues.items
            .filter { it.venue.isActive && placementIsLive(it.startsAt, it.endsAt, now) }
            .distinctBy { it.venue.id }
            .map { FeaturedCard(it.placementId, VenueCard.of(it.venue, now = now).copy(plazaName = plazaNamesById[it.venue.plazaId])) },
        sponsored = if (!sponsored.visible) emptyList() else sponsored.items
            .filter { placementIsLive(it.startsAt, it.endsAt, now) && it.target.isSupported() }
            .distinctBy { it.id },
        entrepreneurs = if (!entrepreneurs.visible) emptyList() else entrepreneurs.items
            .filter { it.name.isNotBlank() && it.safeImageUrl() != null && placementIsLive(it.startsAt, it.endsAt, now) }
            .distinctBy { it.id },
        hasMoreEntrepreneurs = entrepreneurs.visible && entrepreneurs.nextCursor != null,
        hasMoreFeatured = featuredVenues.visible && featuredVenues.nextCursor != null,
        hasMoreSponsored = sponsored.visible && sponsored.nextCursor != null,
    )
}
