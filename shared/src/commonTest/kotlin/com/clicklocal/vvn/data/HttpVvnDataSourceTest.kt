package com.clicklocal.vvn.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.callContext
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HttpVvnDataSourceTest {
    @Test
    fun `lee la lista el directorio y la ficha con el contrato de VVN API`() = runBlocking {
        val fraccionamiento = """{"id":"f1","name":"Zona Prueba","slug":"zona-prueba"}"""
        val venue = """{"id":"v1","name":"Panadería Prueba","plaza_id":"p1"}"""
        val paths = mutableListOf<String>()
        client { path ->
            paths += path
            200 to when (path) {
                "/api/v1/fraccionamientos" -> """{"fraccionamientos":[$fraccionamiento]}"""
                "/api/v1/fraccionamientos/zona-prueba" ->
                    """{"fraccionamiento":$fraccionamiento,"venues":[$venue]}"""
                "/api/v1/venues/v1" -> """
                    {
                      "venue":$venue,
                      "menu_items":[{"id":"m1","venue_id":"v1","name":"Concha"}],
                      "plaza_card":{
                        "name":"Plaza Prueba",
                        "coverUrl":"https://example.test/plaza.jpg",
                        "href":"/zona-prueba/plaza-prueba"
                      }
                    }
                """.trimIndent()
                else -> error("Ruta inesperada: $path")
            }.let { """{"ok":true,"data":$it}""" }
        }.use { http ->
            val source = HttpVvnDataSource(http, "https://example.test/api/v1/")
            val slug = source.fraccionamientos().single().slug
            val directory = assertNotNull(source.fraccionamiento(slug))
            val detail = assertNotNull(source.venueDetail(directory.venues.single().id))

            assertEquals("Panadería Prueba", detail.venue.name)
            assertEquals("Concha", detail.menuItems.single().name)
            assertEquals(VenuePlazaCard("Plaza Prueba", "https://example.test/plaza.jpg"), detail.plaza)
            assertEquals(
                listOf("/api/v1/fraccionamientos", "/api/v1/fraccionamientos/zona-prueba", "/api/v1/venues/v1"),
                paths,
            )
        }
    }

    @Test
    fun `distingue una ficha inexistente de errores del servidor y limites de peticiones`() = runBlocking {
        client { path ->
            when (path) {
                "/api/v1/venues/ausente" -> 404 to """{"ok":false,"error":"not_found"}"""
                "/api/v1/venues/limitado" -> 429 to """{"ok":false,"error":"rate_limited"}"""
                else -> 502 to "<html>Bad Gateway</html>"
            }
        }.use { http ->
            val source = HttpVvnDataSource(http, "https://example.test/api/v1")
            assertNull(source.venueDetail("ausente"))
            assertEquals("rate_limited", assertFailsWith<VvnApiException> { source.venueDetail("limitado") }.code)
            assertEquals("server", assertFailsWith<VvnApiException> { source.venueDetail("error") }.code)
        }
    }

    @OptIn(InternalAPI::class)
    private fun client(respond: (String) -> Pair<Int, String>): HttpClient =
        HttpClient(object : HttpClientEngineFactory<HttpClientEngineConfig> {
            override fun create(block: HttpClientEngineConfig.() -> Unit) =
                object : HttpClientEngineBase("vvn-test") {
                    override val config = HttpClientEngineConfig().apply(block)

                    override suspend fun execute(data: HttpRequestData): HttpResponseData {
                        val (status, body) = respond(data.url.encodedPath)
                        return HttpResponseData(
                            statusCode = HttpStatusCode.fromValue(status),
                            requestTime = GMTDate(),
                            headers = Headers.Empty,
                            version = HttpProtocolVersion.HTTP_1_1,
                            body = ByteReadChannel(body.encodeToByteArray()),
                            callContext = callContext(),
                        )
                    }
                }
        })
}
