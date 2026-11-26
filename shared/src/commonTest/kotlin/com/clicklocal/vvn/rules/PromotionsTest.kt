package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.PromotionKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class PromotionsTest {

    private val now = Instant.parse("2026-10-19T15:00:00Z")

    private fun promo(
        isActive: Boolean = true,
        startsAt: String? = null,
        endsAt: String? = null,
        kind: PromotionKind = PromotionKind.PROMO,
        code: String? = null,
        discountLabel: String? = null,
    ) = Promotion(
        id = "p1",
        venueId = "v1",
        kind = kind,
        title = "Oferta",
        isActive = isActive,
        startsAt = startsAt,
        endsAt = endsAt,
        code = code,
        discountLabel = discountLabel,
    )

    // ── Los tres bordes de la vigencia ───────────────────────────────────────

    @Test
    fun `is_active falso oculta la promo aunque la ventana este abierta`() {
        assertFalse(Promotions.isLive(promo(isActive = false), now))
    }

    @Test
    fun `el inicio es inclusivo`() {
        // starts_at exactamente ahora: ya cuenta.
        assertTrue(Promotions.isLive(promo(startsAt = "2026-10-19T15:00:00Z"), now))
        // un segundo en el futuro: todavía no.
        assertFalse(Promotions.isLive(promo(startsAt = "2026-10-19T15:00:01Z"), now))
    }

    @Test
    fun `el fin es exclusivo`() {
        // ends_at exactamente ahora: ya venció.
        assertFalse(Promotions.isLive(promo(endsAt = "2026-10-19T15:00:00Z"), now))
        // un segundo más: sigue viva.
        assertTrue(Promotions.isLive(promo(endsAt = "2026-10-19T15:00:01Z"), now))
    }

    @Test
    fun `sin fechas la promo activa esta siempre viva`() {
        assertTrue(Promotions.isLive(promo(), now))
    }

    @Test
    fun `se comparan instantes y no cadenas`() {
        // Mismo instante expresado con otro offset. Comparar los strings diría
        // que "2026-10-19T10:00:00-06:00" < "2026-10-19T15:00:00Z" por orden
        // lexicográfico del dígito inicial, y daría el resultado equivocado.
        assertFalse(Promotions.isLive(promo(endsAt = "2026-10-19T09:00:00-06:00"), now))
        assertTrue(Promotions.isLive(promo(endsAt = "2026-10-19T11:00:00-06:00"), now))
    }

    // ── Texto de vigencia ────────────────────────────────────────────────────

    @Test
    fun `menos de 24 horas dice cuantas faltan`() {
        assertEquals("Termina en 5 h", Promotions.formatValidity("2026-10-19T20:00:00Z", now))
        assertEquals("Termina en 1 h", Promotions.formatValidity("2026-10-19T16:00:00Z", now))
        // Menos de una hora se redondea a 1, nunca a 0.
        assertEquals("Termina en 1 h", Promotions.formatValidity("2026-10-19T15:05:00Z", now))
        assertEquals("Termina en 23 h", Promotions.formatValidity("2026-10-20T14:00:00Z", now))
    }

    @Test
    fun `entre 24 y 48 horas dice manana`() {
        assertEquals("Termina mañana", Promotions.formatValidity("2026-10-20T16:00:00Z", now))
        assertEquals("Termina mañana", Promotions.formatValidity("2026-10-21T14:00:00Z", now))
    }

    @Test
    fun `mas de 48 horas da la fecha en espanol`() {
        assertEquals(
            "Vigente hasta el 25 de octubre",
            Promotions.formatValidity("2026-10-25T20:00:00Z", now),
        )
        assertEquals(
            "Vigente hasta el 3 de noviembre",
            Promotions.formatValidity("2026-11-03T20:00:00Z", now),
        )
    }

    @Test
    fun `la fecha se formatea en hora de Guadalajara`() {
        // 2026-10-26T04:00Z es el 25 de octubre a las 22:00 en Guadalajara.
        // Si se formateara en UTC diría "26 de octubre".
        assertEquals(
            "Vigente hasta el 25 de octubre",
            Promotions.formatValidity("2026-10-26T04:00:00Z", now),
        )
    }

    @Test
    fun `una promo vencida o sin fecha no tiene texto de vigencia`() {
        assertNull(Promotions.formatValidity("2026-10-19T14:00:00Z", now))
        assertNull(Promotions.formatValidity("2026-10-19T15:00:00Z", now))
        assertNull(Promotions.formatValidity(null, now))
        assertNull(Promotions.formatValidity("no es una fecha", now))
    }

    @Test
    fun `solo los textos que empiezan con Termina van en ambar`() {
        assertTrue(Promotions.isEndingSoon("Termina en 3 h"))
        assertTrue(Promotions.isEndingSoon("Termina mañana"))
        assertFalse(Promotions.isEndingSoon("Vigente hasta el 25 de octubre"))
        assertFalse(Promotions.isEndingSoon(null))
    }

    // ── Presentación ─────────────────────────────────────────────────────────

    @Test
    fun `las ofertas van antes que los cupones`() {
        val cupon = promo(kind = PromotionKind.COUPON, code = "X").copy(id = "c")
        val oferta = promo(kind = PromotionKind.PROMO).copy(id = "o")
        val ordered = Promotions.live(listOf(cupon, oferta), now)
        assertEquals(listOf("o", "c"), ordered.map { it.id })
    }

    @Test
    fun `el badge cae al tipo cuando no hay descuento`() {
        assertEquals("2x1", Promotions.badgeLabel(promo(discountLabel = "2x1")))
        assertEquals("Promo", Promotions.badgeLabel(promo(discountLabel = "   ")))
        assertEquals(
            "Cupón",
            Promotions.badgeLabel(promo(kind = PromotionKind.COUPON, code = "A")),
        )
    }

    @Test
    fun `un cupon sin codigo no es canjeable`() {
        assertTrue(Promotions.isRedeemableCoupon(promo(kind = PromotionKind.COUPON, code = "VECINO50")))
        assertFalse(Promotions.isRedeemableCoupon(promo(kind = PromotionKind.COUPON, code = null)))
        assertFalse(Promotions.isRedeemableCoupon(promo(kind = PromotionKind.COUPON, code = "  ")))
        assertFalse(Promotions.isRedeemableCoupon(promo(kind = PromotionKind.PROMO, code = "X")))
    }
}
