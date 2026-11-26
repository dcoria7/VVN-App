package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Fraccionamiento
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*

/** Cliente compartido. No reintenta escrituras ni sustituye fallas por fixtures. */
class HttpVvnDataSource(
    private val client: HttpClient,
    private val baseUrl: String,
    private val visitorId: () -> String? = { null },
    private val environment: String? = null,
    private val platform: String? = null,
) : VvnDataSource, VvnWriteDataSource {
    init {
        val url = Url(baseUrl)
        require(url.encodedPath.trimEnd('/') == "/api/v1" && url.parameters.isEmpty() && url.fragment.isEmpty() && url.user.isNullOrEmpty() && url.password.isNullOrEmpty())
        require(environment == null || environment in listOf("staging", "production"))
        val local = url.host in listOf("localhost", "127.0.0.1", "10.0.2.2", "::1", "[::1]")
        require(url.protocol == URLProtocol.HTTPS || (environment == "staging" && local && url.protocol == URLProtocol.HTTP)) {
            "VVN requiere HTTPS; HTTP local solo se permite en staging."
        }
    }
    private var environmentVerified = false

    override suspend fun fraccionamientos(): List<Fraccionamiento> =
        required(FraccionamientosPayload.serializer(), "fraccionamientos").fraccionamientos
    override suspend fun fraccionamiento(slug: String): FraccionamientoPayload? =
        read(FraccionamientoPayload.serializer(), "fraccionamientos", slug)
    override suspend fun venueDetail(id: String): VenueDetailPayload? =
        read(VenueDetailPayload.serializer(), "venues", id)
    override suspend fun config(): MobileConfig = required(MobileConfig.serializer(), "config")
    suspend fun plaza(id: String): PlazaPayload? = read(PlazaPayload.serializer(), "plazas", id)
    suspend fun parque(id: String): ParquePayload? = read(ParquePayload.serializer(), "parques", id)
    suspend fun resolveVenue(path: String): ResolvedVenue? =
        exchange(ResolvedVenue.serializer(), listOf("venues", "resolve"), query = mapOf("path" to path), allowNotFound = true)
    override suspend fun feed(cursor: String?, limit: Int): FeedPayload =
        page(FeedPayload.serializer(), "feed", cursor, limit)
    override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int): CouponsPayload =
        page(CouponsPayload.serializer(), "cupones", cursor, limit, mapOf("fraccionamiento" to fraccionamiento))
    suspend fun blog(category: String? = null, cursor: String? = null, limit: Int = 20): BlogPayload =
        page(BlogPayload.serializer(), "blog", cursor, limit, mapOf("cat" to category))
    suspend fun blogPost(slug: String): BlogDetailPayload? = read(BlogDetailPayload.serializer(), "blog", slug)

    override suspend fun rating(venueId: String): RatingSummary? =
        exchange(
            RatingSummary.serializer(), listOf("ratings"), query = mapOf("venueId" to venueId),
            allowNotFound = true, visitor = requireVisitor(),
        )
    override suspend fun submitRating(venueId: String, stars: Int): RatingSummary {
        require(stars in 1..5)
        return write(RatingSummary.serializer(), listOf("ratings"), buildJsonObject {
            put("venueId", venueId); put("stars", stars)
        })
    }
    override suspend fun recordVenueStat(venueId: String, kind: String) {
        require(kind in listOf("view", "whatsapp", "website"))
        write(JsonObject.serializer(), listOf("stats", "venue"), buildJsonObject { put("venueId", venueId); put("kind", kind) })
    }
    suspend fun recordVvnStat(id: String, kind: String) {
        require(kind in listOf("plaza", "parque"))
        write(JsonObject.serializer(), listOf("stats", "vvn"), buildJsonObject { put("id", id); put("kind", kind) })
    }
    override suspend fun recordPromotionStats(ids: List<String>, kind: String): PromotionStatsResult {
        require(ids.isNotEmpty() && ids.size <= 100 && ids.size == ids.distinct().size)
        require(kind in listOf("view", "tap"))
        return write(PromotionStatsResult.serializer(), listOf("stats", "promotions"), buildJsonObject {
            put("ids", JsonArray(ids.map(::JsonPrimitive))); put("kind", kind)
        })
    }
    override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) {
        write(JsonObject.serializer(), listOf("track"), buildJsonObject {
            put("event", event)
            fraccionamientoId?.let {
                put("entityType", "fraccionamiento")
                put("fraccionamientoId", it)
            }
            put("meta", buildJsonObject { meta.forEach { (key, value) -> put(key, value) } })
        })
    }
    override suspend fun registerDevice(token: String, topics: List<String>) {
        // El servidor mantiene esta ruta bloqueada hasta migrar device_tokens.
        throw VvnApiException("unavailable")
    }

    private suspend fun <T> required(serializer: KSerializer<T>, vararg segments: String): T =
        exchange(serializer, segments.toList()) ?: throw VvnApiException("not_found")
    private suspend fun <T> read(serializer: KSerializer<T>, vararg segments: String): T? =
        exchange(serializer, segments.toList(), allowNotFound = true)
    private suspend fun <T> page(serializer: KSerializer<T>, path: String, cursor: String?, limit: Int, extra: Map<String, String?> = emptyMap()): T {
        require(limit in 1..100)
        return exchange(serializer, listOf(path), query = extra + mapOf("cursor" to cursor, "limit" to limit.toString()))!!
    }
    private suspend fun <T> write(serializer: KSerializer<T>, path: List<String>, body: JsonObject): T {
        // Verificar el ambiente antes de enviar la primera escritura.
        if (environment != null && !environmentVerified) config()
        val visitor = requireVisitor()
        val payload = JsonObject(body + listOfNotNull(platform?.let { "platform" to JsonPrimitive(it) }).toMap())
        return exchange(serializer, path, body = payload, visitor = visitor)!!
    }

    private fun requireVisitor(): String =
        visitorId()?.takeUnless { it.isBlank() }
            ?: throw VvnApiException("visitor_unavailable")
    private suspend fun <T> exchange(
        serializer: KSerializer<T>, segments: List<String>,
        query: Map<String, String?> = emptyMap(), body: JsonObject? = null,
        allowNotFound: Boolean = false,
        visitor: String? = visitorId(),
    ): T? {
        val response = client.request(baseUrl.trimEnd('/')) {
            method = if (body == null) HttpMethod.Get else HttpMethod.Post
            url { appendPathSegments(segments, encodeSlash = true); query.forEach { (key, value) -> if (value != null) parameters.append(key, value) } }
            visitor?.let { header("X-Visitor-Id", it) }
            platform?.let { header("X-Platform", it) }
            if (body != null) { contentType(ContentType.Application.Json); setBody(body.toString()) }
        }
        if (environment != null) {
            if (response.headers["X-Vvn-Environment"] != environment) throw VvnApiException("environment_mismatch")
            environmentVerified = true
        }
        if (allowNotFound && response.status == HttpStatusCode.NotFound) return null
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val error = try { VvnJson.instance.decodeFromString<ApiEnvelope<Unit>>(text) } catch (_: SerializationException) { null }
            val code = if (response.status == HttpStatusCode.TooManyRequests) "rate_limited" else "server"
            throw VvnApiException(error?.error ?: code, error?.message, response.status.value, response.headers["Retry-After"]?.toLongOrNull())
        }
        val result = VvnJson.instance.decodeFromString(ApiEnvelope.serializer(serializer), text)
        if (!result.ok) throw VvnApiException(result.error ?: "server", result.message)
        return result.data ?: throw SerializationException("La respuesta de VVN-API no incluye data")
    }
}
internal fun <T : HttpClientEngineConfig> makeHttpClient(engine: HttpClientEngineFactory<T>): HttpClient =
    HttpClient(engine) {
        followRedirects = false
        install(HttpTimeout) { requestTimeoutMillis = 15_000 }
    }
class VvnApiException(val code: String, val detail: String? = null, val status: Int? = null, val retryAfterSeconds: Long? = null) :
    Exception("API $code${detail?.let { ": $it" }.orEmpty()}")
