package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.PromotionKind
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Vigencia y presentación de promociones y cupones.
 * Puerto de `src/services/promotions.ts` y de `formatPromoValidity`
 * (`VenueDetail.tsx:197`).
 */
object Promotions {

    private val MONTHS_ES = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
    )

    /**
     * ¿La promo se muestra ahora? Activa y dentro de la ventana:
     * inicio **inclusivo**, fin **exclusivo**.
     *
     * La web compara los strings ISO entre sí, lo que funciona solo porque todos
     * vienen de Postgres en UTC con el mismo formato. Aquí se comparan
     * **instantes**, que es correcto para cualquier offset.
     */
    fun isLive(promo: Promotion, now: Instant = Clock.System.now()): Boolean {
        if (!promo.isActive) return false
        parseInstantOrNull(promo.startsAt)?.let { if (it > now) return false }
        parseInstantOrNull(promo.endsAt)?.let { if (it <= now) return false }
        return true
    }

    /** Las vigentes de una lista, con las ofertas antes que los cupones. */
    fun live(promos: List<Promotion>, now: Instant = Clock.System.now()): List<Promotion> =
        promos.filter { isLive(it, now) }
            .sortedBy { if (it.kind == PromotionKind.PROMO) 0 else 1 }

    /**
     * Texto de vigencia:
     *   < 24 h → "Termina en N h"
     *   < 48 h → "Termina mañana"
     *   si no  → "Vigente hasta el D de mes"
     *   vencida o sin fecha → `null`
     *
     * La fecha se formatea en hora de Guadalajara, no en la del dispositivo: un
     * vecino de viaje debe leer la misma vigencia que el negocio anunció.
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

    /** `true` si el texto de vigencia debe pintarse en ámbar ("va a terminar"). */
    fun isEndingSoon(validity: String?): Boolean = validity?.startsWith("Termina") == true

    /** Badge del talón: el descuento si hay, si no el tipo. */
    fun badgeLabel(promo: Promotion): String =
        promo.discountLabel?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (promo.kind == PromotionKind.COUPON) "Cupón" else "Promo"

    /** Un cupón canjeable es el que además trae código. */
    fun isRedeemableCoupon(promo: Promotion): Boolean =
        promo.kind == PromotionKind.COUPON && !promo.code.isNullOrBlank()
}
