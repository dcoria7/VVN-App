package com.clicklocal.vvn.model

import kotlinx.serialization.Serializable

/** Fraccionamiento (coto). Espejo de `Fraccionamiento` en el repo web. */
@Serializable
data class Fraccionamiento(
    val id: String,
    val name: String,
    val slug: String,
    /** Encuadre del mapa al elegir el fraccionamiento. */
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
    /** Pin de la plaza; por default las coordenadas de sus locales. */
    val lat: Double? = null,
    val lng: Double? = null,
    val coverUrl: String? = null,
    val description: String? = null,
    /** Amenidades (estacionamiento, rampa, dos pisos…). */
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
 * Aviso "de la casa" de Vive Valle Norte: tarjeta estática del feed, no tappable.
 * Ojo: en la DB la columna se llama `body`, pero el tipo de la web la expone como
 * `text` y la API respeta el nombre del tipo.
 */
@Serializable
data class VvnAnnouncement(
    val id: String,
    /** Firma del aviso (p. ej. la marca). */
    val title: String,
    /** Mensaje del aviso. */
    val text: String,
    val isActive: Boolean = true,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
