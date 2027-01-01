package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Fraccionamiento
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*

/** Shared HTTP client. It neither retries writes nor substitutes fixtures after errors. */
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
        val loopback = url.host in listOf("localhost", "127.0.0.1", "10.0.2.2", "::1", "[::1]")
        val local = loopback || (platform == "ios" && isPrivateIpv4(url.host))
        require(url.protocol == URLProtocol.HTTPS || (environment == "staging" && local && url.protocol == URLProtocol.HTTP)) {
            "VVN requiere HTTPS; HTTP local solo se permite en staging."
        }
    }

    private fun isPrivateIpv4(host: String): Boolean {
        val octets = host.split('.').mapNotNull { it.toIntOrNull() }
        if (octets.size != 4 || octets.any { it !in 0..255 } || octets.joinToString(".") != host) return false
        return octets[0] == 10 ||
            (octets[0] == 172 && octets[1] in 16..31) ||
            (octets[0] == 192 && octets[1] == 168)
    }

    private var environmentVerified = false

    override suspend fun fraccionamientos(): List<Fraccionamiento> =
        required(FraccionamientosPayload.serializer(), "fraccionamientos").fraccionamientos
    override suspend fun fraccionamiento(slug: String): FraccionamientoPayload? =
        read(FraccionamientoPayload.serializer(), "fraccionamientos", slug)
    override suspend fun venueDetail(id: String): VenueDetailPayload? =
        read(VenueDetailPayload.serializer(), "venues", id)
    override suspend fun config(): MobileConfig = required(MobileConfig.serializer(), "config")
    override suspend fun plaza(id: String): PlazaPayload? = read(PlazaPayload.serializer(), "plazas", id)
    suspend fun parque(id: String): ParquePayload? = read(ParquePayload.serializer(), "parques", id)
    override suspend fun resolveVenue(path: String): ResolvedVenue? =
        exchange(ResolvedVenue.serializer(), listOf("venues", "resolve"), query = mapOf("path" to path), allowNotFound = true)
    override suspend fun feed(cursor: String?, limit: Int): FeedPayload =
        page(FeedPayload.serializer(), "feed", cursor, limit)
    override suspend fun discover(featuredCursor: String?, sponsoredCursor: String?, entrepreneursCursor: String?): DiscoverPayload =
        exchange(DiscoverPayload.serializer(), listOf("descubre"), query = mapOf(
            "featured_cursor" to featuredCursor, "sponsored_cursor" to sponsoredCursor, "entrepreneurs_cursor" to entrepreneursCursor, "limit" to "6",
        ))!!
    override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int): CouponsPayload =
        page(CouponsPayload.serializer(), "cupones", cursor, limit, mapOf("fraccionamiento" to fraccionamiento))
    override suspend fun blog(category: String?, cursor: String?, limit: Int): BlogPayload =
        page(BlogPayload.serializer(), "blog", cursor, limit, mapOf("cat" to category))
    override suspend fun blogPost(slug: String): BlogDetailPayload? = read(BlogDetailPayload.serializer(), "blog", slug)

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
    override suspend fun recordVvnStat(id: String, kind: String) {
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
    override suspend fun trackDelivery(venueId: String, platform: String) {
        require(platform in listOf("rappi", "didi", "uber_eats"))
        write(JsonObject.serializer(), listOf("track"), buildJsonObject {
            put("event", "delivery_tap"); put("entityType", "venue"); put("entityId", venueId)
            put("meta", buildJsonObject { put("delivery_platform", platform) })
        })
    }
    override suspend fun trackPlazaRent(plazaId: String, fraccionamientoId: String) {
        write(JsonObject.serializer(), listOf("track"), buildJsonObject {
            put("event", "plaza_rent"); put("entityType", "plaza"); put("entityId", plazaId)
            put("fraccionamientoId", fraccionamientoId)
        })
    }
    override suspend fun trackGoogleReview(venueId: String) {
        write(JsonObject.serializer(), listOf("track"), buildJsonObject {
            put("event", "google_review_tap"); put("entityType", "venue"); put("entityId", venueId)
        })
    }
    override suspend fun trackDiscover(event: String, placementOrCampaignId: String, venueId: String?) {
        require(event in listOf("featured_impression", "featured_open", "sponsored_impression", "sponsored_detail_open", "sponsored_click"))
        val featured = event.startsWith("featured_")
        if (featured) require(!venueId.isNullOrBlank())
        write(JsonObject.serializer(), listOf("track"), buildJsonObject {
            put("event", event)
            if (featured) { put("entityType", "venue"); put("entityId", venueId) }
            put("meta", buildJsonObject { put(if (featured) "placement_id" else "campaign_id", placementOrCampaignId) })
        })
    }
    /**
     * Installs or removes the push subscription independently of analytics and visitor identity.
     * [passportCredential] lets the API relate this subscription to its Passport stamps; removing
     * the subscription also removes that relation.
     */
    @Throws(Exception::class)
    suspend fun setPushSubscription(installationKey: String, token: String?, passportCredential: String?) {
        if (environment != null && !environmentVerified) config()
        val devicePlatform = requireNotNull(platform)
        exchange(JsonObject.serializer(), listOf("devices"), visitor = null,
            passportCredential = passportCredential.takeIf { token != null }, body = buildJsonObject {
            put("installationKey", installationKey)
            put("platform", devicePlatform)
            put("enabled", token != null)
            token?.let { put("token", it) }
        })
    }

    /** Opt-in push analytics, independent from the general analytics setting. */
    @Throws(Exception::class)
    suspend fun submitPushOpen(event: com.clicklocal.vvn.push.PushOpenEvent): Boolean {
        try {
            if (environment != null && !environmentVerified) config()
            exchange(JsonObject.serializer(), listOf("push", "open"), visitor = null,
                pushEnvironment = requireNotNull(environment), body = buildJsonObject {
                    put("campaignId", event.campaignId); put("receipt", event.receipt)
                    put("platform", requireNotNull(platform)); put("appVersion", event.appVersion)
                    put("openedAtMs", event.openedAtMs)
                })
            return true
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (error: VvnApiException) {
            // Permanent rejection must not keep a receipt waiting forever. Transient
            // errors and rate limits wait for the next foreground synchronization.
            return error.code == "environment_mismatch" || error.status in listOf(400, 401, 403, 404, 410)
        } catch (_: Exception) { return false }
    }

    /** Owner writes never use visitor identity or public caches. */
    @Throws(Exception::class)
    suspend fun ownerPreview(payload: String): com.clicklocal.vvn.owner.OwnerPreview {
        val data = ownerExchange("preview", payload = payload)
        return com.clicklocal.vvn.owner.OwnerPreview(data["venue_id"]!!.jsonPrimitive.content, data["name"]!!.jsonPrimitive.content, data["cover_url"]?.jsonPrimitive?.contentOrNull)
    }
    @Throws(Exception::class)
    suspend fun ownerClaim(payload: String, session: String, device: String) {
        ownerExchange("claim", session, device, payload = payload)
    }
    @Throws(Exception::class)
    suspend fun ownerRead(session: String, device: String): com.clicklocal.vvn.owner.OwnerDocument =
        com.clicklocal.vvn.owner.OwnerDocument.fromJson(ownerExchange(null, session, device))
    @Throws(Exception::class)
    suspend fun ownerSave(session: String, device: String, section: String, revision: Long, valuesJson: String, itemId: String?, delete: Boolean) {
        ownerExchange("save", session, device, values = buildJsonObject {
            put("section",section); put("revision",revision); put("values", VvnJson.instance.parseToJsonElement(valuesJson))
            itemId?.takeIf { it.isNotBlank() }?.let { put("item_id",it) }; put("delete",delete)
        })
    }
    @Throws(Exception::class)
    suspend fun ownerUploadEncoded(session: String, device: String, base64: String, mimeType: String): String =
        ownerUpload(session,device,kotlin.io.encoding.Base64.Default.decode(base64),mimeType)
    @Throws(Exception::class)
    suspend fun ownerUpload(session: String, device: String, bytes: ByteArray, mimeType: String): String {
        if (environment != null && !environmentVerified) config()
        if(mimeType == "application/pdf") {
            require(bytes.size <= 80*1024*1024 && bytes.size >= 5) { "El PDF supera 80 MB o está vacío." }
            suspend fun mediaJson(body: JsonObject): JsonObject {
                val response=client.post(baseUrl.trimEnd('/') + "/owner/media") {
                    header("Authorization","Bearer $session");header("X-Vvn-Device",device)
                    contentType(ContentType.Application.Json);setBody(body.toString())
                }
                if(environment != null && response.headers["X-Vvn-Environment"] != environment) throw VvnApiException("environment_mismatch")
                val result=VvnJson.instance.decodeFromString(ApiEnvelope.serializer(JsonObject.serializer()),response.bodyAsText())
                if(!response.status.isSuccess() || !result.ok)throw VvnApiException(result.error ?: "server",result.message,response.status.value)
                return result.data!!
            }
            val prepared=mediaJson(buildJsonObject{put("operation","prepare_pdf")})
            val url=prepared["upload_url"]!!.jsonPrimitive.content
            require(Url(url).protocol == URLProtocol.HTTPS) { "La carga requiere HTTPS." }
            val uploaded=client.put(url) {
                timeout { requestTimeoutMillis=180_000 }
                contentType(ContentType.Application.Pdf);setBody(bytes)
            }
            if(!uploaded.status.isSuccess())throw VvnApiException("upload_failed","No se pudo subir el PDF. Intenta de nuevo.")
            return mediaJson(buildJsonObject{put("operation","confirm_pdf");put("url",prepared["url"]!!)})["url"]!!.jsonPrimitive.content
        }
        val response = client.post(baseUrl.trimEnd('/') + "/owner/media") {
            timeout { requestTimeoutMillis = 120_000 }
            header("Authorization", "Bearer $session"); header("X-Vvn-Device", device)
            contentType(ContentType.parse(mimeType)); setBody(bytes)
        }
        if(environment != null && response.headers["X-Vvn-Environment"] != environment) throw VvnApiException("environment_mismatch")
        val result=VvnJson.instance.decodeFromString(ApiEnvelope.serializer(JsonObject.serializer()),response.bodyAsText())
        if(!response.status.isSuccess() || !result.ok) throw VvnApiException(result.error ?: "server",result.message,response.status.value)
        return result.data!!["url"]!!.jsonPrimitive.content
    }
    private suspend fun ownerExchange(operation: String?, session: String? = null, device: String? = null, payload: String? = null, values: JsonObject = buildJsonObject {}): JsonObject {
        if(environment != null && !environmentVerified) config()
        val body=operation?.let { buildJsonObject {
            put("operation",it); payload?.let { value -> put("payload",value) }; values.forEach { (k,v) -> put(k,v) }
        } }
        return exchange(JsonObject.serializer(),listOf("owner"),body=body,visitor=null,
            authorization=session,device=device)!!
    }

    /**
     * Catálogo acotado para no traer todos los pasaportes: [challengeId] pide solo ese;
     * [venueId], el propio de ese negocio y el general en que participa. La API rechaza
     * ambos a la vez. Sin filtro responde completo, igual que `passportMember("catalog")`.
     */
    @Throws(Exception::class)
    suspend fun passportCatalog(credential: String, challengeId: String?, venueId: String?): PassportResponse? {
        if (environment != null && !environmentVerified) config()
        return exchange(PassportResponse.serializer(), listOf("pasaporte"), visitor = null,
            passportCredential = credential, allowNotFound = true, body = buildJsonObject {
                put("operation", "catalog")
                challengeId?.let { put("challenge_id", it) }
                venueId?.let { put("venue_id", it) }
            })
    }

    @Throws(Exception::class)
    suspend fun passportMember(operation: String, credential: String, kind: String?, challengeId: String?, payload: String?): PassportResponse? {
        if (environment != null && !environmentVerified) config()
        return exchange(PassportResponse.serializer(), listOf("pasaporte"), visitor = null,
            passportCredential = credential, allowNotFound = operation == "catalog", body = buildJsonObject {
                put("operation", operation)
                kind?.let { put("kind", it) }
                challengeId?.let { put("challenge_id", it) }
                payload?.let { put("payload", it) }
            })
    }

    @Throws(Exception::class)
    suspend fun passportMerchant(operation: String, session: String, device: String, kind: String?, payload: String?,
                                 selectedIds: List<String>, title: String? = null, condition: String? = null,
                                 reward: String? = null, target: Int = 0, endsOn: String? = null): PassportResponse {
        if (environment != null && !environmentVerified) config()
        return exchange(PassportResponse.serializer(), listOf("pasaporte"), visitor = null,
            authorization = session, device = device, body = buildJsonObject {
                put("operation", operation)
                kind?.let { put("kind", it) }
                payload?.let { put("payload", it) }
                if (operation == "confirm") put("challenge_ids", JsonArray(selectedIds.map(::JsonPrimitive)))
                if (operation == "configure") {
                    put("title", title); put("condition", condition); put("reward", reward)
                    put("target", target); put("ends_at", endsOn)
                }
            })!!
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
        // Verify the environment before the first write.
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
        authorization: String? = null, device: String? = null, passportCredential: String? = null,
        pushEnvironment: String? = null,
    ): T? {
        val response = client.request(baseUrl.trimEnd('/')) {
            method = if (body == null) HttpMethod.Get else HttpMethod.Post
            url { appendPathSegments(segments, encodeSlash = true); query.forEach { (key, value) -> if (value != null) parameters.append(key, value) } }
            visitor?.let { header("X-Visitor-Id", it) }
            authorization?.let { header("Authorization", "Bearer $it") }
            device?.let { header("X-Vvn-Device", it) }
            passportCredential?.let { header("X-Vvn-Passport", it) }
            if (authorization != null || passportCredential != null) header("Cache-Control", "no-store")
            platform?.let { header("X-Platform", it) }
            pushEnvironment?.let { header("X-Vvn-Push-Environment", it); header("Cache-Control", "no-store") }
            if (body != null) { contentType(ContentType.Application.Json); setBody(body.toString()) }
        }
        // An older API may answer with a framework 404 without VVN headers.
        if (passportCredential != null && allowNotFound && response.status == HttpStatusCode.NotFound) return null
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
