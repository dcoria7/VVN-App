package com.clicklocal.vvn.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class PromotionKind {
    /** Oferta informativa, sin código. */
    @SerialName("promo") PROMO,
    /** Canjeable: trae `code`. */
    @SerialName("coupon") COUPON,
}

@Serializable
data class Promotion(
    val id: String,
    val venueId: String,
    val kind: PromotionKind = PromotionKind.PROMO,
    val title: String,
    val description: String? = null,
    /** Badge de descuento (display): "2x1", "20% OFF", "-$50". */
    val discountLabel: String? = null,
    /** Código de canje. `null` en una promo. */
    val code: String? = null,
    val imageUrl: String? = null,
    /** Condiciones / letra chica. */
    val terms: String? = null,
    /** Inicio **inclusivo** de la vigencia (ISO). */
    val startsAt: String? = null,
    /** Fin **exclusivo** de la vigencia (ISO). */
    val endsAt: String? = null,
    val isActive: Boolean = true,
    val views: Int = 0,
    val taps: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
