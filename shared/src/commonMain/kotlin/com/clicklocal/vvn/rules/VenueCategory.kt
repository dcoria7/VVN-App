package com.clicklocal.vvn.rules

/**
 * Giros curados. Puerto de `src/lib/venue-category.ts`.
 *
 * **El orden del arreglo importa**: define el orden de los chips de filtro en la
 * UI. `null`/desconocido = el negocio solo aparece bajo "Todos".
 */
object VenueCategory {

    data class Option(val value: String, val label: String)

    val ALL: List<Option> = listOf(
        Option("cafeteria", "Cafetería"),
        Option("restaurante", "Restaurante"),
        Option("tienda", "Tienda / Abarrotes"),
        Option("super", "Súper y tiendas de conveniencia"),
        Option("carniceria", "Carnicería"),
        Option("panaderia", "Panadería / Pastelería"),
        Option("belleza", "Belleza"),
        Option("salud", "Salud"),
        Option("hogar", "Hogar"),
        Option("gimnasio", "Gimnasio / Deporte"),
        Option("servicios", "Servicios"),
        Option("mascotas", "Mascotas"),
        Option("otro", "Otro"),
    )

    private val byValue: Map<String, Option> = ALL.associateBy { it.value }

    /** Etiqueta legible de un giro; desconocido o `null` → `null`. */
    fun label(value: String?): String? = value?.let { byValue[it]?.label }

    /** Normaliza una entrada: valor válido o `null`. */
    fun normalize(raw: String?): String? = raw?.trim()?.takeIf { byValue.containsKey(it) }
}
