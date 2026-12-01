package com.clicklocal.vvn.data

/** IDs públicos de VVN-API; nunca confundir orden de secciones con orden de cards. */
object DiscoverSections {
    val defaultOrder: List<String> = listOf(
        "stories", "featured_venues", "entrepreneurs", "offers", "sponsored",
        "community", "posts", "weekend_plans", "passport",
    )

    /** Compatible con servidores anteriores y secciones futuras desconocidas. */
    fun normalize(order: List<String>): List<String> =
        (order.filter { it in defaultOrder } + defaultOrder).distinct()
}
