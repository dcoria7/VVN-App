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
    // `order` is a SQL keyword and the database column name. Use `sortOrder` in Kotlin and
    // Swift while preserving "order" in JSON.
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
    /** Duration in minutes. */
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
