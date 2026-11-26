package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue

/**
 * Capado de ficha (gate Pro) — **una sola regla, en un solo lugar**.
 *
 * La web traía dos reglas que divergían para los negocios sueltos del coto (un
 * Oxxo sin plaza): `VenueDetail.tsx` decidía con `!isVvn || is_premium`, mientras
 * la política exportada `isFichaLocked` (`services/venues.ts:96`) era
 * `plaza_id != null && !is_premium`.
 *
 * Canónica elegida: **`isFichaLocked`**, que es la que documenta el SPEC
 * (secciones 5.7 y 17.3). Capa solo a los locales de plaza; un suelto del coto
 * se ve completo sin pagar.
 *
 *   fraccionamiento_id | plaza_id | capado
 *   -------------------|----------|-------
 *   null               | null     | no   (ClickLocal general)
 *   set                | null     | no   (Oxxo suelto → ficha completa)
 *   set                | set      | sí hasta is_premium
 *
 * La API resuelve esto y lo manda como `is_pro`; el núcleo solo lo recalcula
 * cuando el campo no viene (fixtures, o una API anterior al cambio).
 */
object VenueGate {

    /** ¿Es un negocio del vertical Vive Valle Norte? */
    fun isVvn(venue: Venue): Boolean = venue.fraccionamientoId != null

    /** Política central de capado. */
    fun isFichaLocked(venue: Venue): Boolean = venue.plazaId != null && !venue.isPremium

    /**
     * ¿La ficha va completa? Respeta `is_pro` del servidor si viene; si no,
     * aplica la regla canónica local.
     */
    fun isPro(venue: Venue): Boolean = venue.isPro ?: !isFichaLocked(venue)
}
