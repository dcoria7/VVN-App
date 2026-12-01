package com.clicklocal.vvn.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Modelo de negocio. Espejo exacto de `Venue` en el repo web
 * (`src/types/index.ts`), para que el JSON de `/api/v1/…` se deserialice sin
 * capa de traducción. Las marcas de tiempo se conservan como String ISO, igual
 * que en TypeScript: quien necesite un instante lo parsea en las reglas.
 *
 * Los nombres van en camelCase y el `Json` del data source aplica
 * `JsonNamingStrategy.SnakeCase`, así que `isPremium` ↔ `is_premium`.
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
 * Horario de un día: cerrado, o rango abre→cierra en "HH:mm" (24 h, hora de
 * Guadalajara). Si `close` < `open` se interpreta que cruza la medianoche
 * (abre 18:00, cierra 02:00 del día siguiente). Si `close` == `open`, CERRADO.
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

/** Horario semanal: 7 posiciones, índice **0 = LUNES** … 6 = domingo. */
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
    /** No publicar dirección ni mapa en la ficha (negocio a puerta cerrada). */
    val isClosedDoor: Boolean = false,
)

@Serializable
data class VenueContact(
    val phone: String? = null,
    val botPhone: String? = null,
    val instagram: String? = null,
    /** Botón fijo inferior de la ficha. */
    val cta: VenueContactCta = VenueContactCta.WHATSAPP,
    /** URL cuando `cta == WEBSITE`. */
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
    /** Suma de estrellas recibidas (solo VVN). */
    val ratingSum: Int = 0,
    /** Número de votos recibidos (solo VVN). */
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
     * Horario por día (hora de Guadalajara). `null` = sin horario: el estado se
     * controla a mano. Con horario, el estado abierto/cerrado se **calcula**.
     * Ver [com.clicklocal.vvn.rules.VenueHours].
     */
    val openingHours: OpeningHours? = null,
    /** Override manual temporal del estado, vigente mientras `statusOverrideUntil` esté en el futuro. */
    val statusOverride: VenueStatus? = null,
    val statusOverrideUntil: String? = null,
    val isActive: Boolean = true,
    val contact: VenueContact = VenueContact(),
    val location: VenueLocation = VenueLocation(),
    val media: VenueMedia = VenueMedia(),
    val dailyUpdate: DailyUpdate? = null,
    val stats: VenueStats = VenueStats(),
    val tags: List<String> = emptyList(),
    /** Giro curado. `null` = sin clasificar: solo aparece bajo "Todos". */
    val category: String? = null,
    val catalogPdfUrl: String? = null,
    /** Fecha de actualización del catálogo (YYYY-MM-DD), informativa. */
    val catalogUpdatedOn: String? = null,

    // ── Vive Valle Norte ──────────────────────────────────────────────────────
    /** Coto al que pertenece. `null` = ClickLocal general (fuera de estas apps). */
    val fraccionamientoId: String? = null,
    /** Plaza comercial. `null` = suelto del coto (Oxxo, farmacia). */
    val plazaId: String? = null,
    val localNumber: String? = null,
    val floor: String? = null,
    val locationNote: String? = null,
    /** Ficha desbloqueada: quita el capado de local de plaza. */
    val isPremium: Boolean = false,
    /** Destacado (★) dentro de la plaza o el giro. */
    val isFeatured: Boolean = false,
    val paidUntil: String? = null,
    /** Despriorizado en listados: se ordena al final (cadenas 24 h tipo Oxxo). */
    val isDeprioritized: Boolean = false,

    val createdAt: String? = null,
    val updatedAt: String? = null,

    // ── Campos que calcula el servidor (no existen en la tabla) ───────────────
    /**
     * Ficha no capada. Lo resuelve la API para que cambiar la regla comercial no
     * exija publicar una versión de la app. Si viene `null` (fixtures, o una API
     * vieja), el núcleo lo calcula con [com.clicklocal.vvn.rules.VenueGate].
     */
    val isPro: Boolean? = null,
    /** Tiene al menos una promoción vigente → badge "Oferta". */
    val hasPromo: Boolean = false,
)
