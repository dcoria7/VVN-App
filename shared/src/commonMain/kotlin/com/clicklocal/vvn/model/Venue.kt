package com.clicklocal.vvn.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Venue model matching `Venue` in the web repository's `src/types/index.ts` so API JSON
 * decodes directly. Keep timestamps as ISO strings and parse them in rules that need an
 * instant. `JsonNamingStrategy.SnakeCase` maps Kotlin camelCase to API keys, for example
 * `isPremium` to `is_premium`.
 */

@Serializable
enum class VenueType {
    @SerialName("food") FOOD,
    @SerialName("service") SERVICE,
    @SerialName("both") BOTH,
    @SerialName("product") PRODUCT,
}

@Serializable
enum class VenueStatus {
    @SerialName("open") OPEN,
    @SerialName("closed") CLOSED,
}

/**
 * Daily hours are closed or an open/close range in 24-hour "HH:mm" Guadalajara time. If
 * `close` precedes `open`, the interval crosses midnight. Equal times mean closed.
 */
@Serializable
data class HoursInterval(val open: String, val close: String)

@Serializable
data class DayHours(
    val closed: Boolean = false,
    val open: String = "09:00",
    val close: String = "18:00",
    val intervals: List<HoursInterval>? = null,
)

/** Seven weekly slots, indexed from Monday (0) to Sunday (6). */
typealias OpeningHours = List<DayHours>

@Serializable
enum class VenueContactCta {
    @SerialName("whatsapp") WHATSAPP,
    @SerialName("website") WEBSITE,
}

@Serializable
data class VenueLocation(
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val reference: String = "",
    val address: String? = null,
    val isAmbulatory: Boolean = false,
    /** Hide the address and map for businesses with a private location. */
    val isClosedDoor: Boolean = false,
)

@Serializable
data class VenueContact(
    val phone: String? = null,
    val botPhone: String? = null,
    val instagram: String? = null,
    /** Fixed bottom action on the venue detail screen. */
    val cta: VenueContactCta = VenueContactCta.WHATSAPP,
    /** URL when `cta == WEBSITE`. */
    val websiteUrl: String? = null,
    val rappiUrl: String? = null,
    val didiUrl: String? = null,
    val uberEatsUrl: String? = null,
)

@Serializable
data class VenueMedia(
    val logoUrl: String? = null,
    val coverUrl: String? = null,
)

@Serializable
data class DailyUpdate(
    val text: String? = null,
    val imageUrl: String? = null,
    val updatedAt: String,
)

@Serializable
data class VenueStats(
    val views: Int = 0,
    val whatsappTaps: Int = 0,
    val websiteTaps: Int = 0,
    /** Sum of stars received through VVN. */
    val ratingSum: Int = 0,
    /** Number of votes received through VVN. */
    val ratingCount: Int = 0,
)

@Serializable
data class Venue(
    val id: String,
    val name: String,
    val type: VenueType = VenueType.PRODUCT,
    val description: String = "",
    val status: VenueStatus = VenueStatus.CLOSED,
    val statusUpdatedAt: String? = null,
    /**
     * Daily hours in Guadalajara time. With `null`, status is set manually. Otherwise
     * status is computed by [com.clicklocal.vvn.rules.VenueHours].
     */
    val openingHours: OpeningHours? = null,
    /** Manual status override, active while `statusOverrideUntil` is in the future. */
    val statusOverride: VenueStatus? = null,
    val statusOverrideUntil: String? = null,
    val isActive: Boolean = true,
    val contact: VenueContact = VenueContact(),
    val location: VenueLocation = VenueLocation(),
    val media: VenueMedia = VenueMedia(),
    val dailyUpdate: DailyUpdate? = null,
    val stats: VenueStats = VenueStats(),
    val tags: List<String> = emptyList(),
    /** Curated category. Unclassified venues appear only under "Todos". */
    val category: String? = null,
    val catalogPdfUrl: String? = null,
    /** Catalog update date (YYYY-MM-DD), for display only. */
    val catalogUpdatedOn: String? = null,

    // ── Vive Valle Norte ──────────────────────────────────────────────────────
    /** Parent neighborhood. `null` means general ClickLocal, outside these apps. */
    val fraccionamientoId: String? = null,
    /**
     * Shopping center. `null` for a standalone neighborhood business, such as a convenience
     * store or pharmacy.
     */
    val plazaId: String? = null,
    val localNumber: String? = null,
    val floor: String? = null,
    val locationNote: String? = null,
    /** Unlocked listing. Removes restrictions on shops in a shopping center. */
    val isPremium: Boolean = false,
    /** Featured (★) within the shopping center or category. */
    val isFeatured: Boolean = false,
    val paidUntil: String? = null,
    /** Deprioritized venues sort last, such as 24-hour chains like Oxxo. */
    val isDeprioritized: Boolean = false,
    /** "Calificar en Google Maps" link. `null` hides the button (not Pro or turned off). */
    val googleReviewUrl: String? = null,

    val createdAt: String? = null,
    val updatedAt: String? = null,

    // ── Server-computed fields outside the table schema ───────────────────────
    /**
     * Unrestricted listing. The API computes this so business rule changes do not require
     * an app release. If the value is `null`, as in fixtures or an older API,
     * [com.clicklocal.vvn.rules.VenueGate] computes it.
     */
    val isPro: Boolean? = null,
    /** At least one valid promotion triggers the "Oferta" badge. */
    val hasPromo: Boolean = false,
)
