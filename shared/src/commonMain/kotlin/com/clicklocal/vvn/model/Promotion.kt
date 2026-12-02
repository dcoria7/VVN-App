package com.clicklocal.vvn.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class PromotionKind {
    /** Informational offer with no code. */
    @SerialName("promo") PROMO,
    /** Redeemable promotion with a `code`. */
    @SerialName("coupon") COUPON,
}

@Serializable
data class Promotion(
    val id: String,
    val venueId: String,
    val kind: PromotionKind = PromotionKind.PROMO,
    val title: String,
    val description: String? = null,
    /** Display discount badge, such as "2x1", "20% OFF" or "-$50". */
    val discountLabel: String? = null,
    /** Redemption code. `null` for an offer. */
    val code: String? = null,
    val imageUrl: String? = null,
    /** Terms and fine print. */
    val terms: String? = null,
    /** Inclusive start of validity, as an ISO timestamp. */
    val startsAt: String? = null,
    /** Exclusive end of validity, as an ISO timestamp. */
    val endsAt: String? = null,
    val isActive: Boolean = true,
    val views: Int = 0,
    val taps: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
