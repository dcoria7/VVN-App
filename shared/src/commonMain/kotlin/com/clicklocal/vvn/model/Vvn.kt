package com.clicklocal.vvn.model

import kotlinx.serialization.Serializable

/** Residential neighborhood model matching `Fraccionamiento` in the web repository. */
@Serializable
data class Fraccionamiento(
    val id: String,
    val name: String,
    val slug: String,
    /** Map viewport for the selected neighborhood. */
    val centerLat: Double? = null,
    val centerLng: Double? = null,
    val defaultZoom: Double? = null,
    val createdAt: String? = null,
)

@Serializable
data class Plaza(
    val id: String,
    val fraccionamientoId: String,
    val name: String,
    val slug: String,
    val zona: String? = null,
    /** Shopping center pin. Defaults to the coordinates of its venues. */
    val lat: Double? = null,
    val lng: Double? = null,
    val coverUrl: String? = null,
    val description: String? = null,
    /** Amenities such as parking, a ramp or multiple floors. */
    val amenities: List<String> = emptyList(),
    val createdAt: String? = null,
)

@Serializable
data class Parque(
    val id: String,
    val fraccionamientoId: String,
    val name: String,
    val slug: String,
    val description: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val coverUrl: String? = null,
    val photos: List<String> = emptyList(),
    val amenities: List<String> = emptyList(),
    val createdAt: String? = null,
)

/**
 * Vive Valle Norte announcement, shown as a static feed card. The database field is `body`,
 * while the web type and API expose `text`.
 */
@Serializable
data class VvnAnnouncement(
    val id: String,
    /** Announcement signature, such as the brand name. */
    val title: String,
    /** Announcement text. */
    val text: String,
    val isActive: Boolean = true,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
