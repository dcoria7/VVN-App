package com.clicklocal.vvn.rules

/**
 * Curated categories from `src/lib/venue-category.ts`. Array order sets chip order. Venues
 * with null or unknown categories appear only under "Todos".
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

    /** Readable category label. Returns `null` for missing or unknown categories. */
    fun label(value: String?): String? = value?.let { byValue[it]?.label }

    /** Normalize to a valid category or `null`. */
    fun normalize(raw: String?): String? = raw?.trim()?.takeIf { byValue.containsKey(it) }
}
