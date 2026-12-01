package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.T
import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.FeedPayload
import com.clicklocal.vvn.data.CouponGroup
import com.clicklocal.vvn.data.CouponsPayload
import com.clicklocal.vvn.data.FixtureReader
import com.clicklocal.vvn.data.VvnApiException
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.model.DailyUpdate
import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.VvnAnnouncement
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    private val now = Instant.parse("2026-11-25T18:00:00Z")

    @Test
    fun alVolverADescubreConsultaLasHistoriasPublicadasYConservaLasAnterioresSiFalla() = runTest {
        var published = false
        var failFeed = false
        val cursors = mutableListOf<String?>()
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun feed(cursor: String?, limit: Int): FeedPayload {
                cursors += cursor
                if (failFeed) throw VvnApiException("server")
                val items = if (published) listOf(venue("owner", now).copy(
                    dailyUpdate = DailyUpdate(imageUrl = "https://example.test/daily.webp", updatedAt = now.toString()),
                )) else emptyList()
                return FeedPayload(items, emptyList(), total = items.size)
            }
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.onAppear()
        runCurrent()
        assertTrue(model.state.value.stories.isEmpty())
        model.onDisappear()

        published = true
        model.onAppear()
        runCurrent()
        assertEquals("owner", model.state.value.stories.single().venueId)
        assertEquals(listOf<String?>(null, null), cursors)
        model.onDisappear()

        failFeed = true
        model.onAppear()
        runCurrent()
        assertNotNull(model.state.value.error)
        assertEquals("owner", model.state.value.stories.single().venueId)
        model.onDisappear()
    }

    @Test
    fun blogIncluyeGuiasSinConvertirlasEnPlanesDeFinDeSemana() = runTest {
        var failNews = false
        val event = com.clicklocal.vvn.data.BlogPost("event", "evento", "Evento pasado", "Texto", "evento")
        val guide = com.clicklocal.vvn.data.BlogPost("guide", "guia", "Café local", "Texto", "guia")
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun blog(category: String?, cursor: String?, limit: Int): com.clicklocal.vvn.data.BlogPayload {
                if (category == null && failNews) throw VvnApiException("server")
                return com.clicklocal.vvn.data.BlogPayload(if (category == "guia") listOf(guide) else listOf(event, guide), total = 2)
            }
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.reload()
        advanceUntilIdle()
        assertEquals(listOf(event, guide), model.state.value.posts)
        failNews = true
        model.retryPosts()
        advanceUntilIdle()
        assertNotNull(model.state.value.postsError)
        assertEquals(listOf(event, guide), model.state.value.posts)
        failNews = false
        model.retryPosts()
        advanceUntilIdle()
        assertEquals(null, model.state.value.postsError)
    }

    @Test
    fun lectorCargaDesdeApiYNoMuestraReferenciasInternas() = runTest {
        val post = com.clicklocal.vvn.data.BlogPost("guide", "guia", "Café local", "## Cafeterías\n@venue:cafe | Para desayunar\n@venue:ausente | Otra opción", "guia")
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun blogPost(slug: String) = com.clicklocal.vvn.data.BlogDetailPayload(post,
                mapOf("cafe" to kotlinx.serialization.json.buildJsonObject { put("name", kotlinx.serialization.json.JsonPrimitive("Café de la plaza")) }))
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.openPost("guia")
        advanceUntilIdle()
        assertEquals(post, model.state.value.article)
        assertEquals(listOf("Cafeterías", "Café de la plaza", "Otra opción"), model.state.value.articleBlocks.map { it.text })
        assertEquals("Para desayunar", model.state.value.articleBlocks[1].detail)
        assertFalse(model.state.value.isArticleLoading)
        model.closeArticle()
        assertEquals(null, model.state.value.article)
        assertTrue(model.state.value.articleBlocks.isEmpty())
    }

    @Test
    fun soloLasActualizacionesConFotoVigenteSeConviertenEnHistorias() = runTest {
        var clock = now
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun feed(cursor: String?, limit: Int): FeedPayload = FeedPayload(
                listOf(
                    venue("photo", now - 1439.minutes).copy(dailyUpdate = DailyUpdate(
                        text = "Nueva foto", imageUrl = "https://example.com/photo.jpg", updatedAt = (now - 1439.minutes).toString(),
                    )),
                    venue("text-only", now),
                    venue("expired", now - 1440.minutes).copy(dailyUpdate = DailyUpdate(
                        imageUrl = "https://example.com/expired.jpg", updatedAt = (now - 1440.minutes).toString(),
                    )),
                ), emptyList(), total = 3,
            )
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { clock }, this)
        model.onAppear()
        runCurrent()
        assertEquals(listOf("photo", "text-only"), model.state.value.updates.map { it.venueId })
        val story = model.state.value.stories.single()
        assertEquals("photo", story.venueId)
        assertEquals((now + 1.minutes).toEpochMilliseconds(), story.expiresAtMillis)
        clock += 1.minutes
        advanceTimeBy(1.minutes)
        runCurrent()
        assertTrue(model.state.value.stories.isEmpty())
        assertEquals("text-only", model.state.value.updates.single().venueId)
        model.onDisappear()
    }

    @Test
    fun ofertasYNovedadesSeRecuperanSinBorrarseEntreSi() = runTest {
        var failOffers = false
        var failFeed = true
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun feed(cursor: String?, limit: Int): FeedPayload {
                if (failFeed) throw VvnApiException("server")
                return FeedPayload(listOf(venue("one", now)), emptyList(), total = 1)
            }
            override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int): CouponsPayload {
                if (failOffers) throw VvnApiException("server")
                return CouponsPayload(listOf(offerGroup("a")), total = 1)
            }
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.reload()
        advanceUntilIdle()
        assertNotNull(model.state.value.error)
        assertEquals("a", model.state.value.offers.single().venueId)
        failFeed = false
        failOffers = true
        model.reload()
        advanceUntilIdle()
        assertEquals("one", model.state.value.updates.single().venueId)
        assertEquals("a", model.state.value.offers.single().venueId)
        assertNotNull(model.state.value.offersError)
        failOffers = false
        model.retryOffers()
        advanceUntilIdle()
        assertEquals(null, model.state.value.offersError)
        assertEquals("one", model.state.value.updates.single().venueId)
    }

    @Test
    fun limitaATresNegociosYRetiraLasOfertasAlVencer() = runTest {
        var clock = now
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun feed(cursor: String?, limit: Int) = FeedPayload(emptyList(), emptyList(), total = 0)
            override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int): CouponsPayload =
                CouponsPayload(listOf(
                    offerGroup("expired", now), offerGroup("a", now + 1.minutes),
                    offerGroup("a"), offerGroup("b"), offerGroup("c"), offerGroup("d"),
                ), total = 6)
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { clock }, this)
        model.onAppear()
        runCurrent()
        assertEquals(listOf("a", "b", "c"), model.state.value.offers.map { it.venueId })
        clock += 1.minutes
        advanceTimeBy(1.minutes)
        runCurrent()
        assertEquals(listOf("b", "c", "d"), model.state.value.offers.map { it.venueId })
        model.onDisappear()
    }

    private fun offerGroup(id: String, ends: Instant? = null) = CouponGroup(
        venueId = id, venueName = "Negocio $id", venueWebPath = "/venue/$id", fraccionamientoId = "zone",
        promotions = listOf(Promotion("promo-$id", id, title = "Oferta $id", endsAt = ends?.toString())),
    )

    @Test
    fun conservaLosAvisosAlPaginarYReintentaLaPaginaFallida() = runTest {
        val calls = mutableListOf<String?>()
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun feed(cursor: String?, limit: Int): FeedPayload {
                calls += cursor
                if (cursor == null) {
                    val notices = listOf(
                        VvnAnnouncement("notice", "Aviso", "Texto"),
                        VvnAnnouncement("hidden", "Oculto", "Texto", isActive = false),
                    )
                    return FeedPayload(listOf(venue("one", now)), notices, "second", 2)
                }
                if (calls.size == 2) throw VvnApiException("server")
                return FeedPayload(listOf(venue("one", now), venue("two", now)), emptyList(), total = 2)
            }
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)

        model.reload()
        advanceUntilIdle()
        assertTrue(model.state.value.hasMore)
        model.loadMore()
        advanceUntilIdle()
        assertNotNull(model.state.value.error)
        assertEquals(listOf("one"), model.state.value.updates.map { it.venueId })

        model.retry()
        advanceUntilIdle()
        assertEquals(listOf(null, "second", "second"), calls)
        assertEquals(listOf("one", "two"), model.state.value.updates.map { it.venueId })
        assertEquals(listOf("notice"), model.state.value.announcements.map { it.id })
        assertFalse(model.state.value.hasMore)
    }

    @Test
    fun retiraUnaNovedadCuandoCumple24HorasSinOtraConsulta() = runTest {
        var clock = now
        var calls = 0
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun feed(cursor: String?, limit: Int): FeedPayload {
                calls++
                return FeedPayload(
                    listOf(venue("live", now - 1439.minutes), venue("expired", now - 1440.minutes)),
                    emptyList(),
                    total = 2,
                )
            }
        }
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { clock }, this)

        model.onAppear()
        runCurrent()
        assertEquals(listOf("live"), model.state.value.updates.map { it.venueId })
        clock += 1.minutes
        advanceTimeBy(1.minutes)
        runCurrent()
        assertTrue(model.state.value.updates.isEmpty())
        assertEquals(1, calls)
        model.onDisappear()
    }

    private fun venue(id: String, published: Instant) = T.venue(id = id).copy(
        dailyUpdate = DailyUpdate(text = "Novedad", updatedAt = published.toString()),
    )
}
