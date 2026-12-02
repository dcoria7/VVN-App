package com.clicklocal.vvn.data

/** Public VVN-API IDs. Section order is independent of card order. */
object DiscoverSections {
    val defaultOrder: List<String> = listOf(
        "stories", "featured_venues", "entrepreneurs", "offers", "sponsored",
        "community", "posts", "weekend_plans", "passport",
    )

    /** Supports older servers and unknown future sections. */
    fun normalize(order: List<String>): List<String> =
        (order.filter { it in defaultOrder } + defaultOrder).distinct()
}
