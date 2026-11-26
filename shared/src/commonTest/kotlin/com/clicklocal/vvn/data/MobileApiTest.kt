package com.clicklocal.vvn.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.*
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.*
import io.ktor.http.content.OutgoingContent
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import kotlin.test.*

class MobileApiTest {
    private val config = """{"api_version":"1","environment":"staging","kill_switch":{"enabled":false},"contact":{"email":"test@example.invalid"}}"""
    private fun source(client: HttpClient) = HttpVvnDataSource(client, "https://staging.example.test/api/v1", { "00000095-1111-4111-8111-111111111111" }, "staging", "android")

    @Test fun `production rechaza HTTP y staging solo permite hosts locales`() {
        client { error("No debe abrir red") }.use {
            assertFailsWith<IllegalArgumentException> { HttpVvnDataSource(it, "http://127.0.0.1/api/v1", environment = "production") }
            assertFailsWith<IllegalArgumentException> { HttpVvnDataSource(it, "http://example.test/api/v1", environment = "staging") }
            HttpVvnDataSource(it, "http://127.0.0.1:3123/api/v1", environment = "staging")
        }
    }
    @Test fun `ambiente ajeno o cabecera ausente bloquea lecturas y escrituras antes del POST`() = runBlocking {
        for (header in listOf("production", null)) {
            var posts = 0
            client { request ->
                if (request.method == HttpMethod.Post) posts++
                Reply(200, config, header)
            }.use {
                assertEquals("environment_mismatch", assertFailsWith<VvnApiException> { source(it).submitRating("v1", 5) }.code)
                assertEquals(0, posts)
            }
        }
    }
    @Test fun `servicios restantes decodifican el contrato y conservan cursores y filtros`() = runBlocking {
        val paths = mutableListOf<String>()
        client { request ->
            val path = request.url.encodedPath.removePrefix("/api/v1/")
            paths += path
            val body = when (path) {
                "config" -> config
                "plazas/p1" -> """{"plaza":{"id":"p1","fraccionamiento_id":"f1","name":"Plaza","slug":"plaza"}}"""
                "parques/k1" -> """{"parque":{"id":"k1","fraccionamiento_id":"f1","name":"Parque","slug":"parque"}}"""
                "venues/resolve" -> {
                    assertEquals("pan & café", request.url.parameters["path"])
                    """{"id":"v1","name":"Café","web_path":"/venue/cafe"}"""
                }
                "feed" -> {
                    assertEquals("cursor=+&", request.url.parameters["cursor"])
                    """{"venues":[],"announcements":[],"total":0,"next_cursor":"cursor-siguiente"}"""
                }
                "cupones" -> {
                    assertEquals("zona-prueba", request.url.parameters["fraccionamiento"])
                    """{"groups":[],"total":0}"""
                }
                "blog" -> {
                    assertEquals("guia", request.url.parameters["cat"])
                    """{"posts":[],"total":0}"""
                }
                "blog/nota" -> """{"post":{"id":"b1","slug":"nota","title":"Nota","body":"Texto","category":"guia"},"venue_cards":{}}"""
                "ratings" -> """{"sum":10,"count":3,"mine":4}"""
                else -> error(path)
            }
            Reply(200, body)
        }.use { http ->
            val api = source(http)
            assertEquals("staging", api.config().environment)
            assertEquals("p1", api.plaza("p1")?.plaza?.id)
            assertEquals("k1", api.parque("k1")?.parque?.id)
            assertEquals("v1", api.resolveVenue("pan & café")?.id)
            assertEquals("cursor-siguiente", api.feed("cursor=+&").nextCursor)
            assertEquals(0, api.coupons("zona-prueba").total)
            assertEquals(0, api.blog("guia").total)
            assertEquals("Texto", api.blogPost("nota")?.post?.body)
            assertEquals(4, api.rating("v1")?.mine)
            assertEquals(9, paths.size)
        }
    }
    @Test fun `envia plataforma visitante y cuerpos camelCase sin reintentos`() = runBlocking {
        val posted = mutableListOf<Pair<String, JsonObject>>()
        client { request ->
            if (request.method == HttpMethod.Get) return@client Reply(200, config)
            assertEquals("android", request.headers["X-Platform"])
            assertNotNull(request.headers["X-Visitor-Id"])
            val body = Json.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
            assertEquals("android", body["platform"]?.jsonPrimitive?.content)
            val path = request.url.encodedPath.removePrefix("/api/v1/")
            posted += path to body
            Reply(200, when (path) {
                "ratings" -> """{"sum":null,"count":null,"mine":5}"""
                "stats/promotions" -> """{"recorded":2,"received":2,"rejected":0,"max_per_request":100}"""
                else -> """{"recorded":true}"""
            })
        }.use { http ->
            val api = source(http)
            api.recordVenueStat("v1", "view")
            api.recordVvnStat("p1", "plaza")
            assertEquals(2, api.recordPromotionStats(listOf("p1", "p2"), "tap").recorded)
            val vote = api.submitRating("v1", 5)
            assertNull(vote.sum); assertNull(vote.count); assertEquals(5, vote.mine)
            api.track("app_open", mapOf("tab" to "explorar"))
            api.track("search_no_results", mapOf("q" to "panaderia"), "4b9a1e61-3ef1-43eb-a3e9-867909cfd0e8")
            assertEquals("v1", posted.first().second["venueId"]?.jsonPrimitive?.content)
            assertNull(posted.first().second["venue_id"])
            assertEquals(6, posted.size)
            assertNull(posted[4].second["fraccionamientoId"])
            val search = posted.last().second
            assertEquals("fraccionamiento", search["entityType"]?.jsonPrimitive?.content)
            assertEquals("4b9a1e61-3ef1-43eb-a3e9-867909cfd0e8", search["fraccionamientoId"]?.jsonPrimitive?.content)
            assertEquals("panaderia", search["meta"]?.jsonObject?.get("q")?.jsonPrimitive?.content)
        }
    }
    @Test fun `conserva Retry After y no reintenta una escritura fallida`() = runBlocking {
        var posts = 0
        client { request ->
            if (request.method == HttpMethod.Get) Reply(200, config) else {
                posts++
                Reply(429, "rate_limited", retryAfter = "42")
            }
        }.use {
            val error = assertFailsWith<VvnApiException> { source(it).recordVenueStat("v1", "view") }
            assertEquals("rate_limited", error.code)
            assertEquals(42L, error.retryAfterSeconds)
            assertEquals(1, posts)
        }
    }
    @Test fun `calificar nunca envia un POST sin la identidad que valido`() = runBlocking {
        val visitor = "01234567-89ab-8123-8123-0123456789ab"
        var reads = 0
        var posts = 0
        client { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals(visitor, request.headers["X-Visitor-Id"])
            posts++
            Reply(200, """{"sum":5,"count":1,"mine":5}""")
        }.use { http ->
            val api = HttpVvnDataSource(http, "https://staging.example.test/api/v1", {
                if (reads++ == 0) visitor else null
            })
            assertEquals(5, api.submitRating("v1", 5).mine)
            assertEquals("visitor_unavailable", assertFailsWith<VvnApiException> { api.submitRating("v1", 5) }.code)
            assertEquals(1, posts)
        }
    }
    @Test fun `un voto con lectura fallida no se convierte en ausencia`() = runBlocking {
        client { Reply(500, "server_error") }.use {
            assertEquals("server_error", assertFailsWith<VvnApiException> { source(it).rating("v1") }.code)
        }
    }
    @Test fun `push permanece bloqueado y no transmite tokens`() = runBlocking {
        client { error("No debe transmitir el token") }.use {
            assertEquals("unavailable", assertFailsWith<VvnApiException> { source(it).registerDevice("private-token", emptyList()) }.code)
        }
    }

    data class Reply(val status: Int, val data: String, val environment: String? = "staging", val retryAfter: String? = null)
    @OptIn(InternalAPI::class)
    private fun client(respond: (HttpRequestData) -> Reply): HttpClient = HttpClient(object : HttpClientEngineFactory<HttpClientEngineConfig> {
        override fun create(block: HttpClientEngineConfig.() -> Unit) = object : HttpClientEngineBase("vvn-mobile-test") {
            override val config = HttpClientEngineConfig().apply(block)
            override suspend fun execute(data: HttpRequestData): HttpResponseData {
                val reply = respond(data)
                val body = if (reply.status == 200) """{"ok":true,"data":${reply.data}}""" else """{"ok":false,"error":"${reply.data}"}"""
                return HttpResponseData(HttpStatusCode.fromValue(reply.status), GMTDate(), Headers.build {
                    reply.environment?.let { append("X-Vvn-Environment", it) }
                    reply.retryAfter?.let { append("Retry-After", it) }
                }, HttpProtocolVersion.HTTP_1_1, ByteReadChannel(body.encodeToByteArray()), callContext())
            }
        }
    })
}
