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
            HttpVvnDataSource(it, "http://192.168.100.15:3126/api/v1", environment = "staging", platform = "ios")
            assertFailsWith<IllegalArgumentException> { HttpVvnDataSource(it, "http://192.168.100.15:3126/api/v1", environment = "production", platform = "ios") }
            assertFailsWith<IllegalArgumentException> { HttpVvnDataSource(it, "http://172.32.0.1:3126/api/v1", environment = "staging", platform = "ios") }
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
            api.trackPlazaRent("p1", "f1")
            val rent = posted.last().second
            assertEquals(listOf("plaza_rent", "plaza", "p1", "f1"),
                listOf("event", "entityType", "entityId", "fraccionamientoId").map { rent[it]?.jsonPrimitive?.content })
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
    @Test fun `push registra y desactiva sin enviar identidad de visitante`() = runBlocking {
        var calls = 0
        val key = "b927300f-930e-4bb4-9ab4-d01b9855a4de"
        client { request ->
            calls++
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/v1/devices", request.url.encodedPath)
            assertEquals(null, request.headers["X-Visitor-Id"])
            assertEquals(if (calls == 1) "passport-secret" else null, request.headers["X-Vvn-Passport"])
            val body = Json.parseToJsonElement(
                (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString(),
            ).jsonObject
            assertEquals(key, body["installationKey"]?.jsonPrimitive?.content)
            assertEquals("android", body["platform"]?.jsonPrimitive?.content)
            assertEquals(calls == 1, body["enabled"]?.jsonPrimitive?.boolean)
            assertEquals(if (calls == 1) "test-push-token" else null, body["token"]?.jsonPrimitive?.content)
            Reply(200, """{"registered":${calls == 1}}""")
        }.use {
            val api = HttpVvnDataSource(it, "https://staging.example.test/api/v1", visitorId = { "private-visitor" }, platform = "android")
            api.setPushSubscription(key, "test-push-token", "passport-secret")
            api.setPushSubscription(key, null, "passport-secret")
        }
        assertEquals(2, calls)
    }

    @Test fun `catalogo del pasaporte envia solo el filtro pedido y conserva el catalogo completo sin filtro`() = runBlocking {
        val bodies = mutableListOf<JsonObject>()
        client { request ->
            if (request.url.encodedPath.endsWith("config")) Reply(200, config) else {
                assertEquals("/api/v1/pasaporte", request.url.encodedPath)
                assertEquals("passport-secret", request.headers["X-Vvn-Passport"])
                bodies += Json.parseToJsonElement(
                    (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString(),
                ).jsonObject
                Reply(200, """{"challenges":[]}""")
            }
        }.use {
            val api = source(it)
            api.passportCatalog("passport-secret", challengeId = "c1", venueId = null)
            api.passportCatalog("passport-secret", challengeId = null, venueId = "v1")
            api.passportCatalog("passport-secret", challengeId = null, venueId = null)
        }
        val operation = "operation" to JsonPrimitive("catalog")
        assertEquals(listOf(
            JsonObject(mapOf(operation, "challenge_id" to JsonPrimitive("c1"))),
            JsonObject(mapOf(operation, "venue_id" to JsonPrimitive("v1"))),
            JsonObject(mapOf(operation)),
        ), bodies)
    }

    @Test fun `push open uses its capability and no visitor while transient failures remain retryable`() = runBlocking {
        val event = com.clicklocal.vvn.push.PushOpenEvent("b927300f-930e-4bb4-9ab4-d01b9855a4de", "a".repeat(64), "0.1.0", 1_800_000_000_000)
        for ((status, consumed) in listOf(200 to true, 400 to true, 404 to true, 429 to false, 500 to false)) {
            client { request ->
                if (request.url.encodedPath.endsWith("config")) Reply(200, config) else {
                    assertEquals("/api/v1/push/open", request.url.encodedPath)
                    assertEquals(null, request.headers["X-Visitor-Id"])
                    assertEquals("staging", request.headers["X-Vvn-Push-Environment"])
                    val body = Json.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
                    assertEquals(event.receipt, body["receipt"]?.jsonPrimitive?.content)
                    assertEquals("android", body["platform"]?.jsonPrimitive?.content)
                    Reply(status, if (status == 200) """{"recorded":true}""" else "server_error")
                }
            }.use { assertEquals(consumed, source(it).submitPushOpen(event)) }
        }
    }

    @Test fun `descubre decodifica las dos secciones y envia cursores independientes`() = runBlocking {
        client { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/api/v1/descubre", request.url.encodedPath)
            assertEquals("f+/=", request.url.parameters["featured_cursor"])
            assertEquals("s &", request.url.parameters["sponsored_cursor"])
            assertEquals("6", request.url.parameters["limit"])
            Reply(200, """{"featured_venues":{"visible":true,"items":[{"placement_id":"p","starts_at":"2026-11-27T00:00:00Z","ends_at":null,"venue":{"id":"v","name":"Café"}}],"next_cursor":"f2","total":2},"sponsored":{"visible":true,"items":[{"id":"c","title":"Casa","image_url":"https://example.test/casa.webp","cta_label":"Ver casa","kind":"property_sale","label":"Patrocinado","starts_at":"2026-11-27T00:00:00Z","target":{"type":"url","url":"https://example.test/casa"}}],"total":1},"plazas":[{"id":"plaza","name":"Plaza real"}]}""")
        }.use {
            val payload = source(it).discover("f+/=", "s &")
            assertEquals("p", payload.featuredVenues.items.single().placementId)
            assertEquals("f2", payload.featuredVenues.nextCursor)
            assertEquals("Ver casa", payload.sponsored.items.single().ctaLabel)
            assertEquals("Plaza real", payload.plazas.single().name)
        }
    }

    @Test fun `emprendedores usa cursor propio y decodifica texto y contactos independientes`() = runBlocking {
        client { request ->
            assertEquals("e+/=", request.url.parameters["entrepreneurs_cursor"])
            assertNull(request.url.parameters["featured_cursor"])
            assertNull(request.url.parameters["sponsored_cursor"])
            Reply(200, """{"entrepreneurs":{"visible":true,"items":[{"id":"e","name":"Local","image_url":"https://example.test/a.webp","starts_at":"2020-01-01T00:00:00Z","description":"Primer párrafo.\n\nSegundo párrafo.","whatsapp":"523312345678","contact_url":"https://example.test/contacto","detail_image_url":"https://example.test/menu.webp"}],"next_cursor":"e2","total":2}}""")
        }.use { http ->
            val payload = source(http).discover(entrepreneursCursor = "e+/=")
            assertEquals("e2", payload.entrepreneurs.nextCursor)
            assertEquals("Primer párrafo.\n\nSegundo párrafo.", payload.entrepreneurs.items.single().body)
            assertEquals("https://wa.me/523312345678", payload.entrepreneurs.items.single().whatsAppUrl())
            assertEquals("https://example.test/menu.webp", payload.entrepreneurs.items.single().safeDetailImageUrl())
            assertTrue(payload.featuredVenues.items.isEmpty())
        }
    }

    @Test fun `atribucion de destacados incluye venue y patrocinado solo campana`() = runBlocking {
        val bodies = mutableListOf<JsonObject>()
        client { request ->
            bodies += Json.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
            Reply(200, "{}")
        }.use { http ->
            val api = HttpVvnDataSource(http, "https://example.test/api/v1", { "visitor" }, platform = "ios")
            api.trackDiscover("featured_open", "placement", "venue")
            api.trackDiscover("sponsored_click", "campaign")
            api.trackDiscover("sponsored_detail_open", "campaign")
        }
        assertEquals("venue", bodies[0]["entityType"]!!.jsonPrimitive.content)
        assertEquals("venue", bodies[0]["entityId"]!!.jsonPrimitive.content)
        assertEquals("placement", bodies[0]["meta"]!!.jsonObject["placement_id"]!!.jsonPrimitive.content)
        assertNull(bodies[1]["entityType"])
        assertNull(bodies[1]["entityId"])
        assertEquals("campaign", bodies[1]["meta"]!!.jsonObject["campaign_id"]!!.jsonPrimitive.content)
        assertEquals("sponsored_detail_open", bodies[2]["event"]!!.jsonPrimitive.content)
        assertEquals("campaign", bodies[2]["meta"]!!.jsonObject["campaign_id"]!!.jsonPrimitive.content)
        assertEquals("ios", bodies[2]["platform"]!!.jsonPrimitive.content)
        assertNull(bodies[2]["entityType"])
        assertNull(bodies[2]["entityId"])
    }

    @Test fun `entrega conserva atribucion de venue proveedor y plataforma nativa`() = runBlocking {
        var body: JsonObject? = null
        client { request ->
            body = Json.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
            Reply(200, "{}")
        }.use { http -> HttpVvnDataSource(http, "https://example.test/api/v1", { "visitor" }, platform = "ios").trackDelivery("venue", "uber_eats") }
        assertEquals("delivery_tap", body!!["event"]!!.jsonPrimitive.content)
        assertEquals("venue", body!!["entityType"]!!.jsonPrimitive.content)
        assertEquals("venue", body!!["entityId"]!!.jsonPrimitive.content)
        assertEquals("uber_eats", body!!["meta"]!!.jsonObject["delivery_platform"]!!.jsonPrimitive.content)
        assertEquals("ios", body!!["platform"]!!.jsonPrimitive.content)
    }

    @Test fun `calificar en Google conserva venue y plataforma nativa`() = runBlocking {
        var body: JsonObject? = null
        client { request ->
            body = Json.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
            Reply(200, "{}")
        }.use { http -> HttpVvnDataSource(http, "https://example.test/api/v1", { "visitor" }, platform = "android").trackGoogleReview("venue") }
        assertEquals("google_review_tap", body!!["event"]!!.jsonPrimitive.content)
        assertEquals("venue", body!!["entityType"]!!.jsonPrimitive.content)
        assertEquals("venue", body!!["entityId"]!!.jsonPrimitive.content)
        assertEquals("android", body!!["platform"]!!.jsonPrimitive.content)
    }

    @Test fun `decodifica URLs de entrega dentro del contacto publico`() {
        val contact = VvnJson.instance.decodeFromString<com.clicklocal.vvn.model.VenueContact>("""{"rappi_url":"https://rappi.com/a","didi_url":"https://didiglobal.com/a","uber_eats_url":"https://ubereats.com/a"}""")
        assertEquals(3, com.clicklocal.vvn.rules.DeliveryLinks.from(contact).size)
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
