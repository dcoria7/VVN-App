package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.model.VenueStatus
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Orden y agrupación de los listados.
 *
 * La fuente ya llega ordenada por `is_deprioritized` asc → `is_featured` desc →
 * `status` desc → `name` asc (ver `getVenuesByFraccionamiento`). Encima se aplica
 * **premium primero** y luego se agrupa en "Abiertos ahora" / "Cerrados ahora"
 * por el **estado efectivo**, no por la columna cruda.
 *
 * Eso exige un ordenamiento **estable**, porque cada paso debe conservar el orden
 * del anterior. `sortedWith` de Kotlin lo es (`Array.sort` de Swift no lo es, y
 * por eso este cálculo vive aquí y **no se repite en la capa de UI**).
 */
object VenueSort {

    /**
     * Reconstruye el orden de la query. La app no debería necesitarlo cuando los
     * datos vienen de la API, pero sí cuando salen de fixtures, de caché o de una
     * respuesta reordenada por un proxy.
     *
     * El desempate por nombre usa el texto plegado ([TextFold]) en vez del
     * `lowercase()` de la plataforma: así "Ángel" y "Angel" caen juntos igual en
     * Android y en iOS. No es idéntico a la colación de Postgres, y es a propósito:
     * un orden determinista en las dos apps vale más que calcar la del servidor.
     */
    fun sourceOrder(venues: List<Venue>): List<Venue> = venues.sortedWith(
        compareBy<Venue> { if (it.isDeprioritized) 1 else 0 }
            .thenBy { if (it.isFeatured) 0 else 1 }
            .thenBy { if (it.status == VenueStatus.OPEN) 0 else 1 }
            .thenBy { TextFold.fold(it.name) },
    )

    /** Pro primero. Estable: dentro de cada nivel se conserva el orden de entrada. */
    fun premiumFirst(venues: List<Venue>): List<Venue> =
        venues.sortedBy { if (it.isPremium) 0 else 1 }

    data class Groups(
        val open: List<Venue>,
        val closed: List<Venue>,
    ) {
        val total: Int get() = open.size + closed.size
        val isEmpty: Boolean get() = total == 0
    }

    /**
     * Parte la lista en abiertos/cerrados por estado **efectivo** y pone a los Pro
     * primero dentro de cada grupo.
     */
    fun group(venues: List<Venue>, now: Instant = Clock.System.now()): Groups {
        val (open, closed) = venues.partition {
            VenueHours.effectiveStatus(it, now) == VenueStatus.OPEN
        }
        return Groups(open = premiumFirst(open), closed = premiumFirst(closed))
    }
}
