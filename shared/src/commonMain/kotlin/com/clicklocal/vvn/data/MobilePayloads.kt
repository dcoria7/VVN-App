package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
data class MobileConfig(
    val apiVersion: String,
    val environment: String,
    val killSwitch: KillSwitch,
    val defaultFraccionamientoSlug: String? = null,
    val contact: Contact,
) {
    @Serializable data class KillSwitch(val enabled: Boolean, val message: String? = null)
    @Serializable data class Contact(val email: String, val whatsapp: String? = null)
}
@Serializable data class PlazaPayload(val plaza: Plaza, val venues: List<Venue> = emptyList())
@Serializable data class ParquePayload(val parque: Parque)
@Serializable data class ResolvedVenue(val id: String, val name: String, val webPath: String)
@Serializable data class FeedPayload(val venues: List<Venue>, val announcements: List<VvnAnnouncement>, val nextCursor: String? = null, val total: Int)
@Serializable data class CouponGroup(val venueId: String, val venueName: String, val venueLogoUrl: String? = null, val venueWebPath: String, val fraccionamientoId: String, val promotions: List<Promotion>)
@Serializable data class CouponsPayload(val groups: List<CouponGroup>, val nextCursor: String? = null, val total: Int)
@Serializable data class BlogPost(
    val id: String, val slug: String, val title: String, val body: String,
    val category: String, val coverUrl: String? = null,
    val excerpt: String = "", val publishedAt: String? = null,
) {
    val categoryLabel: String get() = when (category) {
        "evento" -> "Evento"
        "guia" -> "Guía local"
        "anuncio" -> "Anuncio"
        "noticia" -> "Noticia"
        else -> "En la zona"
    }
}
@Serializable data class BlogPayload(val posts: List<BlogPost>, val nextCursor: String? = null, val total: Int)
// El detalle conserva las tarjetas de negocios resueltas por VVN-API.
@Serializable data class BlogDetailPayload(val post: BlogPost, val venueCards: Map<String, JsonObject> = emptyMap())
@Serializable data class RatingSummary(val sum: Int? = null, val count: Int? = null, val mine: Int? = null)
@Serializable data class PromotionStatsResult(val recorded: Int, val received: Int, val rejected: Int, val maxPerRequest: Int)

/** Bloques de lectura: las referencias internas nunca se muestran como @venue. */
data class BlogReadingBlock(val id: String, val text: String, val isHeading: Boolean = false, val detail: String? = null)

fun BlogDetailPayload.readingBlocks(): List<BlogReadingBlock> = post.body.replace("\r\n", "\n")
    .split("\n").mapIndexedNotNull { index, raw ->
        val line = raw.trim()
        if (line.isEmpty()) return@mapIndexedNotNull null
        if (line.startsWith("@venue:")) {
            val slug = line.removePrefix("@venue:").substringBefore('|').trim().lowercase()
            val description = line.substringAfter('|', "").trim().takeIf { it.isNotEmpty() }
            val name = venueCards[slug]?.get("name")?.jsonPrimitive?.contentOrNull
            if (name != null) BlogReadingBlock("line-$index", name, true, description)
            else description?.let { BlogReadingBlock("line-$index", it) }
        } else {
            BlogReadingBlock("line-$index", line.removePrefix("### ").removePrefix("## ").removePrefix("# "), line.startsWith("#"))
        }
    }
