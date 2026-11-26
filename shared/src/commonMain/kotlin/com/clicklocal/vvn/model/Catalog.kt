package com.clicklocal.vvn.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MenuItem(
    val id: String,
    val venueId: String,
    val name: String,
    val description: String? = null,
    val price: Double? = null,
    val imageUrl: String? = null,
    val category: String = "",
    val isAvailable: Boolean = true,
    // `order` es palabra reservada en SQL y nombre de columna en la DB; aquí se
    // llama `sortOrder` para no chocar con nada en Swift, pero el JSON trae "order".
    @SerialName("order") val sortOrder: Int = 0,
    val createdAt: String? = null,
)

@Serializable
data class Service(
    val id: String,
    val venueId: String,
    val name: String,
    val description: String? = null,
    val price: Double? = null,
    /** Duración en minutos. */
    val duration: Int? = null,
    val imageUrl: String? = null,
    val isAvailable: Boolean = true,
    @SerialName("order") val sortOrder: Int = 0,
    val createdAt: String? = null,
)

@Serializable
data class VenuePhoto(
    val id: String,
    val venueId: String,
    val url: String,
    @SerialName("order") val sortOrder: Int = 0,
    val createdAt: String? = null,
)
