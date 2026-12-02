package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.PromotionKind
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Promotion and coupon validity and formatting. Ports `src/services/promotions.ts` and
 * `formatPromoValidity` in VenueDetail.tsx.
 */
object Promotions {

    private val MONTHS_ES = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
    )

    /**
     * Show active promotions in their validity window, inclusive of the start and exclusive
     * of the end. Compare instants so offsets work. The web's ISO string comparison relies
     * on consistent UTC formatting from Postgres.
     */
    fun isLive(promo: Promotion, now: Instant = Clock.System.now()): Boolean {
        if (!promo.isActive) return false
        parseInstantOrNull(promo.startsAt)?.let { if (it > now) return false }
        parseInstantOrNull(promo.endsAt)?.let { if (it <= now) return false }
        return true
    }

    /** Active promotions with offers before coupons. */
    fun live(promos: List<Promotion>, now: Instant = Clock.System.now()): List<Promotion> =
        promos.filter { isLive(it, now) }
            .sortedBy { if (it.kind == PromotionKind.PROMO) 0 else 1 }

    /**
     * Format validity in Guadalajara time so travelers see the dates the venue announced.
     * Under 24 hours: "Termina en N h". Under 48 hours: "Termina mañana". Later: "Vigente
     * hasta el D de mes". Expired or undated: `null`.
     */
    fun formatValidity(endsAt: String?, now: Instant = Clock.System.now()): String? {
        val end = parseInstantOrNull(endsAt) ?: return null
        val remaining = end - now
        if (remaining.inWholeMilliseconds <= 0) return null

        val hours = remaining.inWholeMilliseconds / 3_600_000.0
        if (hours < 48) {
            if (hours < 24) {
                val h = hours.roundToInt().coerceAtLeast(1)
                return "Termina en $h h"
            }
            return "Termina mañana"
        }

        val local = end.toLocalDateTime(VenueHours.ZONE)
        return "Vigente hasta el ${local.day} de ${MONTHS_ES[local.month.ordinal]}"
    }

    /** True when the validity label should be amber because the promotion ends soon. */
    fun isEndingSoon(validity: String?): Boolean = validity?.startsWith("Termina") == true

    /** The stub badge shows the discount when available, or the promotion type. */
    fun badgeLabel(promo: Promotion): String =
        promo.discountLabel?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (promo.kind == PromotionKind.COUPON) "Cupón" else "Promo"

    /** A redeemable coupon has a code. */
    fun isRedeemableCoupon(promo: Promotion): Boolean =
        promo.kind == PromotionKind.COUPON && !promo.code.isNullOrBlank()
}
