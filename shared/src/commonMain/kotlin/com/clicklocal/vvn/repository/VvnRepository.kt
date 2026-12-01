package com.clicklocal.vvn.repository

import com.clicklocal.vvn.data.CouponsPayload
import com.clicklocal.vvn.data.FeedPayload
import com.clicklocal.vvn.data.MobileConfig
import com.clicklocal.vvn.data.FraccionamientoPayload
import com.clicklocal.vvn.data.RatingSummary
import com.clicklocal.vvn.data.VenueDetailPayload
import com.clicklocal.vvn.data.VvnApiException
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.data.VvnWriteDataSource
import com.clicklocal.vvn.model.Fraccionamiento
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/**
 * Única puerta de entrada a los datos para las dos apps.
 *
 * Su trabajo es traducir cualquier fallo a un [VvnError] que ya traiga el texto
 * en español, para que ninguna pantalla tenga que inventar un mensaje de error.
 *
 * TODO (fuera de esta tarea): caché offline con SQLDelight detrás de esta misma
 * clase, para que Explorar abra con datos del disco mientras la red responde.
 */
class VvnRepository(
    private val dataSource: VvnDataSource,
    /**
     * Dónde corre el trabajo de datos. `Dispatchers.Default` es lo correcto en
     * las dos plataformas —en Kotlin/Native es un pool de hilos de trabajo, así
     * que nunca toca el hilo principal de iOS— y se inyecta **solo** para poder
     * testear: con el dispatcher clavado, el reloj virtual de
     * `kotlinx-coroutines-test` no alcanza al `withContext` y cualquier test del
     * ViewModel se cuelga esperando trabajo real.
     */
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    analyticsEnabled: Boolean = true,
) {
    private val writer = dataSource as? VvnWriteDataSource
    val analytics = VvnAnalytics(writer.takeIf { analyticsEnabled }, CoroutineScope(SupervisorJob() + dispatcher))
    internal val supportsRatings: Boolean get() = writer != null

    suspend fun resolveVenueLink(url: String, preferences: VvnPreferences): Outcome<String> = guard(
        notFoundLabel = "Este enlace",
    ) {
        val link = com.clicklocal.vvn.rules.IncomingVenueLink.parse(url) ?: throw NotFound
        val venue = dataSource.resolveVenue(link.path.removePrefix("/venue/")) ?: throw NotFound
        // Commit only after resolution succeeds. Unknown sources stay null.
        val context = link.encode()
        if (preferences.firstIncomingLink == null) preferences.firstIncomingLink = context
        preferences.latestIncomingLink = context
        venue.id
    }

    suspend fun fraccionamientos(): Outcome<List<Fraccionamiento>> = guard {
        dataSource.fraccionamientos()
    }

    suspend fun fraccionamiento(slug: String): Outcome<FraccionamientoPayload> = guard(
        notFoundLabel = "Este fraccionamiento",
    ) {
        dataSource.fraccionamiento(slug) ?: throw NotFound
    }

    suspend fun venueDetail(id: String): Outcome<VenueDetailPayload> = guard(
        notFoundLabel = "Este negocio",
    ) {
        dataSource.venueDetail(id) ?: throw NotFound
    }

    suspend fun coupons(fraccionamiento: String?, cursor: String?): Outcome<CouponsPayload> = guard(
        notFoundLabel = "Este fraccionamiento",
    ) {
        dataSource.coupons(fraccionamiento, cursor)
    }

    suspend fun feed(cursor: String?): Outcome<FeedPayload> = guard { dataSource.feed(cursor) }

    suspend fun discover(featuredCursor: String? = null, sponsoredCursor: String? = null, entrepreneursCursor: String? = null): Outcome<com.clicklocal.vvn.data.DiscoverPayload> =
        guard { dataSource.discover(featuredCursor, sponsoredCursor, entrepreneursCursor) }

    suspend fun blog(category: String? = null): Outcome<com.clicklocal.vvn.data.BlogPayload> = guard {
        dataSource.blog(category = category)
    }

    suspend fun blogPost(slug: String): Outcome<com.clicklocal.vvn.data.BlogDetailPayload> = guard(notFoundLabel = "Esta publicación") {
        dataSource.blogPost(slug) ?: throw NotFound
    }

    suspend fun config(): Outcome<MobileConfig?> = guard { dataSource.config() }

    internal suspend fun rating(venueId: String): Outcome<RatingSummary> = guard(
        notFoundLabel = "Este negocio",
    ) {
        writer?.rating(venueId) ?: throw NotFound
    }

    internal suspend fun submitRating(venueId: String, stars: Int): Outcome<RatingSummary> = guard(
        notFoundLabel = "Este negocio",
    ) {
        writer?.submitRating(venueId, stars) ?: throw NotFound
    }

    private object NotFound : Exception("not_found")

    /**
     * Todo el trabajo de datos corre fuera del hilo principal.
     *
     * Importa más de lo que parece: los fixtures son ~400 KB de JSON y
     * parsearlos en Main costaba 200 frames perdidos al arrancar. Con la API
     * real el problema no desaparece, solo cambia de forma (red + parseo). Los
     * ViewModel siguen en Main, que es donde deben estar para actualizar estado.
     */
    private suspend fun <T> guard(
        notFoundLabel: String = "Esto",
        block: suspend () -> T,
    ): Outcome<T> = try {
        Outcome.Success(withContext(dispatcher) { block() })
    } catch (cancellation: CancellationException) {
        // Nunca tragarse una cancelación: es cómo la UI apaga una carga al salir.
        throw cancellation
    } catch (notFound: Exception) {
        Outcome.Failure(classify(notFound, notFoundLabel))
    }

    private fun classify(error: Throwable, notFoundLabel: String): VvnError = when {
        error === NotFound -> VvnError.notFound(notFoundLabel)
        error is VvnApiException -> when (error.code) {
            "not_found" -> VvnError.notFound(notFoundLabel)
            "not_rateable" -> VvnError.notFound("La calificación de este negocio")
            "daily_limit" -> VvnError(
                VvnError.Kind.SERVER,
                "Alcanzaste el máximo de calificaciones por hoy.",
                isRetryable = false,
            )
            "visitor_unavailable" -> VvnError(
                VvnError.Kind.UNKNOWN,
                "No pudimos recuperar tu identidad de visitante. Intenta de nuevo.",
            )
            "rate_limited" -> VvnError(
                VvnError.Kind.SERVER,
                "Demasiadas peticiones. Espera un momento.",
            )
            else -> VvnError(VvnError.Kind.SERVER, "El servidor tuvo un problema.")
        }
        error is SerializationException -> VvnError.decoding()
        // Ktor envuelve los fallos de red en tipos propios de cada motor, así que
        // se clasifica por nombre en vez de atarse a una jerarquía concreta.
        error::class.simpleName?.contains("IO", ignoreCase = true) == true -> VvnError.network()
        error::class.simpleName?.contains("Socket", ignoreCase = true) == true -> VvnError.network()
        error::class.simpleName?.contains("Timeout", ignoreCase = true) == true -> VvnError.network()
        error::class.simpleName?.contains("Unresolved", ignoreCase = true) == true -> VvnError.network()
        else -> VvnError.unknown()
    }
}
