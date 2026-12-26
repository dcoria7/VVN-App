package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.T
import com.clicklocal.vvn.data.*
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*
import kotlin.time.Instant
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoveryViewModelTest {
    private val now = Instant.parse("2026-11-27T18:00:00Z")
    private fun featured(id: String = "a", end: Instant? = null) = FeaturedPlacement("placement-$id", T.venue(id, plazaId = "plaza"), now.toString(), end?.toString())
    private fun campaign(id: String = "c", end: Instant? = null, target: SponsoredTarget = SponsoredTarget("url", url = "https://example.test/casa")) =
        SponsoredCampaign(id, "Casa", "https://example.test/casa.webp", "Ver detalles", "property_rent", target, now.toString(), end?.toString())
    private fun entrepreneur(id: String = "e", end: Instant? = null) = Entrepreneur(
        id, "Emprendimiento", "https://example.test/entrepreneur.webp", now.toString(), end?.toString(),
        body = "Descripción del negocio", whatsapp = "523312345678", contactUrl = "https://example.test/contacto",
    )
    private fun content(end: Instant? = null) = DiscoverPayload(
        FeaturedVenues(true, listOf(featured(end = end)), total = 1),
        SponsoredCampaigns(true, listOf(campaign(end = end)), total = 1), listOf(DiscoverPlaza("plaza", "Plaza real")),
        entrepreneurs = Entrepreneurs(true, listOf(entrepreneur(end = end)), total = 1),
    )

    private class Source(var page: DiscoverPayload) : VvnDataSource by FakeVvnDataSource(FixtureReader { null }), VvnWriteDataSource {
        val calls = mutableListOf<Pair<String?, String?>>()
        val entrepreneurCursors = mutableListOf<String?>()
        val metrics = mutableListOf<String>()
        var fail = false
        override suspend fun discover(featuredCursor: String?, sponsoredCursor: String?, entrepreneursCursor: String?): DiscoverPayload {
            calls += featuredCursor to sponsoredCursor
            entrepreneurCursors += entrepreneursCursor
            if (fail) throw VvnApiException("server_error")
            return page
        }
        override suspend fun trackDiscover(event: String, placementOrCampaignId: String, venueId: String?) { metrics += "$event:$placementOrCampaignId:$venueId" }
        override suspend fun recordVenueStat(venueId: String, kind: String) { metrics += "stats:$kind" }
        override suspend fun recordPromotionStats(ids: List<String>, kind: String) = PromotionStatsResult(0, 0, 0, 100)
        override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) {}
        override suspend fun rating(venueId: String): RatingSummary? = null
        override suspend fun submitRating(venueId: String, stars: Int): RatingSummary = error("No es parte del recorrido")
    }

    @Test fun ocultarConservaOrdenYContenidoSinDejarSeccionesVisibles() {
        val order = DiscoverSections.defaultOrder.reversed()
        val payload = content().copy(sectionOrder = order, hiddenSections = listOf("stories", "sponsored", "passport", "future", "stories"))
        val state = payload.project(DiscoveryState(), now)
        assertEquals(order, state.sectionOrder)
        assertEquals(listOf("stories", "sponsored", "passport"), state.hiddenSections)
        assertEquals(order.filterNot { it in state.hiddenSections }, state.visibleSections)
        assertEquals(1, state.sponsored.size)
        assertTrue(payload.copy(hiddenSections = DiscoverSections.defaultOrder).project(state, now).visibleSections.isEmpty())
        assertEquals(order, payload.copy(hiddenSections = emptyList()).project(state, now).visibleSections)
    }

    @Test fun decodificaVisibilidadYConservaCompatibilidadConApiAnterior() {
        val legacy = VvnJson.instance.decodeFromString<DiscoverPayload>("{}")
        assertTrue(legacy.hiddenSections.isEmpty())
        val payload = VvnJson.instance.decodeFromString<DiscoverPayload>("""{"hidden_sections":["stories","passport"]}""")
        assertEquals(listOf("stories", "passport"), payload.project(DiscoveryState(), now).hiddenSections)
    }

    @Test fun visibilidadSeActualizaEnRecargaYSeConservaAnteErrorYPaginacion() = runTest {
        val source = Source(content().let { it.copy(hiddenSections = listOf("stories", "passport"), featuredVenues = it.featuredVenues.copy(nextCursor = "f2")) })
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.reload(); runCurrent()
        assertEquals(listOf("stories", "passport"), model.state.value.discovery.hiddenSections)
        source.page = content()
        model.loadMoreFeatured(); runCurrent()
        assertEquals(listOf("stories", "passport"), model.state.value.discovery.hiddenSections)
        source.fail = true
        model.reload(); runCurrent()
        assertEquals(listOf("stories", "passport"), model.state.value.discovery.hiddenSections)
        assertFalse("stories" in model.state.value.discovery.visibleSections)
        source.fail = false
        model.reload(); runCurrent()
        assertTrue(model.state.value.discovery.hiddenSections.isEmpty())
        assertTrue("stories" in model.state.value.discovery.visibleSections)
    }

    @Test fun emprendedoresToleraApiAnteriorYNoInventaContactosNiEstadoDeVenue() {
        val legacy = VvnJson.instance.decodeFromString<DiscoverPayload>("{}")
        assertTrue(legacy.project(DiscoveryState(), now).entrepreneurs.isEmpty())
        assertFalse("entrepreneurs" in legacy.project(DiscoveryState(), now).visibleSections)
        val entry = entrepreneur().copy(whatsapp = "mal", contactUrl = "javascript:alert(1)")
        assertNull(entry.whatsAppUrl())
        assertNull(entry.safeContactUrl())
        assertNull(entry.safeDetailImageUrl())
        assertNull(entry.copy(detailImageUrl = "http://example.test/menu.webp").safeDetailImageUrl())
        assertEquals("https://example.test/menu.webp", entry.copy(detailImageUrl = "https://example.test/menu.webp").safeDetailImageUrl())
        assertEquals("https://wa.me/523312345678", entrepreneur().whatsAppUrl())
        val payload = content().copy(entrepreneurs = Entrepreneurs(true, listOf(entry, entrepreneur("bad").copy(imageUrl = "http://example.test/a"))))
        assertEquals(listOf("e"), payload.project(DiscoveryState(), now).entrepreneurs.map { it.id })
        assertTrue(payload.copy(entrepreneurs = payload.entrepreneurs.copy(visible = false)).project(DiscoveryState(), now).entrepreneurs.isEmpty())
        val hidden = payload.copy(hiddenSections = listOf("entrepreneurs")).project(DiscoveryState(), now)
        assertFalse("entrepreneurs" in hidden.visibleSections)
        assertEquals(1, hidden.entrepreneurs.size)
    }

    @Test fun paginaEmprendedoresSinMezclarOrdenVisibilidadNiOtrasCardsYConservaDatosAnteError() = runTest {
        var clock = now
        val original = content(end = now + 30.seconds).copy(hiddenSections = listOf("passport"))
        val source = Source(original.copy(entrepreneurs = original.entrepreneurs.copy(nextCursor = "e2")))
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { clock }, this)
        model.reload(); runCurrent()
        source.page = original.copy(sectionOrder = DiscoverSections.defaultOrder.reversed(), hiddenSections = emptyList(),
            entrepreneurs = Entrepreneurs(true, listOf(entrepreneur(end = now + 30.seconds), entrepreneur("e2", now + 30.seconds)), nextCursor = "e3"))
        model.loadMoreEntrepreneurs(); runCurrent()
        assertEquals(listOf(null, "e2"), source.entrepreneurCursors)
        assertEquals(listOf("e", "e2"), model.state.value.discovery.entrepreneurs.map { it.id })
        assertEquals(original.sectionOrder, model.state.value.discovery.sectionOrder)
        assertEquals(listOf("passport"), model.state.value.discovery.hiddenSections)
        assertEquals(listOf("placement-a"), model.state.value.discovery.featured.map { it.placementId })
        source.fail = true
        model.loadMoreEntrepreneurs(); runCurrent()
        assertNotNull(model.state.value.discovery.entrepreneursError)
        assertEquals(2, model.state.value.discovery.entrepreneurs.size)
        assertEquals("e", model.entrepreneurOpened("e")?.id)
        clock += 31.seconds
        assertNull(model.entrepreneurOpened("e"))
        assertTrue(model.state.value.discovery.entrepreneurs.isEmpty())
        assertTrue(source.metrics.isEmpty())
        model.onDisappear()
    }

    @Test fun patrocinadosDecodificaTextoSinRomperCampanasAnteriores() {
        val legacy = """{"id":"c","title":"Casa","image_url":"https://example.test/a.webp","cta_label":"Ver","kind":"other","target":{"type":"url","url":"https://example.test/casa"},"starts_at":"2020-01-01T00:00:00Z"}"""
        assertEquals("", VvnJson.instance.decodeFromString<SponsoredCampaign>(legacy).body)
        val withBody = legacy.dropLast(1) + """, "body":"Primer párrafo.\n\nSegundo párrafo."}"""
        val decoded = VvnJson.instance.decodeFromString<SponsoredCampaign>(withBody)
        assertEquals("Primer párrafo.\n\nSegundo párrafo.", decoded.body)
        assertEquals(decoded.body, content().copy(sponsored = SponsoredCampaigns(true, listOf(decoded))).project(DiscoveryState(), now).sponsored.single().body)
    }

    @Test fun ordenRemotoToleraApiAnteriorYSeccionesFuturasSinPerderSecciones() {
        val previousApi = VvnJson.instance.decodeFromString<DiscoverPayload>("{}")
        assertEquals(DiscoverSections.defaultOrder, previousApi.project(DiscoveryState(), now).sectionOrder)
        val page = VvnJson.instance.decodeFromString<DiscoverPayload>(
            """{"section_order":["passport","future","offers","passport","stories"]}""",
        )
        val order = page.project(DiscoveryState(), now).sectionOrder
        assertEquals(listOf("passport", "offers", "stories", "featured_venues", "entrepreneurs", "sponsored", "community", "posts", "weekend_plans"), order)
        assertEquals(9, order.distinct().size)
    }

    @Test fun ocultarSwimlanesNoAlteraElOrdenConfigurado() {
        val order = DiscoverSections.defaultOrder.reversed()
        val projected = DiscoverPayload(sectionOrder = order).project(DiscoveryState(), now)
        assertEquals(order, projected.sectionOrder)
        assertEquals(order.filter { it !in listOf("featured_venues", "sponsored", "entrepreneurs") }, projected.visibleSections)
        assertEquals(order, content().copy(sectionOrder = order).project(DiscoveryState(), now).visibleSections)
    }

    @Test fun recargaActualizaOrdenPeroErrorYPaginacionConservanElUltimo() = runTest {
        val order = DiscoverSections.defaultOrder.reversed()
        val source = Source(content().let { it.copy(sectionOrder = order, featuredVenues = it.featuredVenues.copy(nextCursor = "f2")) })
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.reload(); runCurrent()
        assertEquals(order, model.state.value.discovery.sectionOrder)
        // A later page may return a different configuration. Apply it on the next full
        // reload.
        source.page = content()
        model.loadMoreFeatured(); runCurrent()
        assertEquals(order, model.state.value.discovery.sectionOrder)
        source.fail = true
        model.reload(); runCurrent()
        assertEquals(order, model.state.value.discovery.sectionOrder)
        assertNotNull(model.state.value.discovery.error)
        source.fail = false
        model.reload(); runCurrent()
        assertEquals(DiscoverSections.defaultOrder, model.state.value.discovery.sectionOrder)
    }

    @Test fun volverADescubreRecogeElOrdenRemotoYConservaElAnteriorSiFalla() = runTest {
        val source = Source(content())
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.onAppear(); runCurrent()
        assertEquals(DiscoverSections.defaultOrder, model.state.value.discovery.sectionOrder)
        model.onDisappear()

        val order = DiscoverSections.defaultOrder.reversed()
        source.page = content().copy(sectionOrder = order)
        model.onAppear(); runCurrent()
        assertEquals(order, model.state.value.discovery.visibleSections)
        model.onDisappear()

        source.fail = true
        model.onAppear(); runCurrent()
        assertEquals(order, model.state.value.discovery.visibleSections)
        assertNotNull(model.state.value.discovery.error)
        assertEquals(3, source.calls.size)
        model.onDisappear()
    }

    @Test fun visiblesFalseOcultaCadaSeccionAunqueLleguenItems() {
        val payload = content()
        val hiddenFeatured = payload.copy(featuredVenues = payload.featuredVenues.copy(visible = false)).project(DiscoveryState(), now)
        assertTrue(hiddenFeatured.featured.isEmpty())
        assertEquals("c", hiddenFeatured.sponsored.single().id)
        val hiddenSponsored = payload.copy(sponsored = payload.sponsored.copy(visible = false)).project(DiscoveryState(), now)
        assertEquals("Plaza real", hiddenSponsored.featured.single().card.plazaName)
        assertTrue(hiddenSponsored.sponsored.isEmpty())
    }

    @Test fun conservaOrdenYTarjetaDelDirectorioSinDependerDeExplorar() {
        val payload = content().copy(featuredVenues = FeaturedVenues(true, listOf(featured("b"), featured("a"), featured("b"))))
        val cards = payload.project(DiscoveryState(), now).featured
        assertEquals(listOf("b", "a"), cards.map { it.card.id })
        assertEquals(VenueCard.of(payload.featuredVenues.items[0].venue, now = now).copy(plazaName = "Plaza real"), cards.first().card)
    }

    @Test fun rechazaDestinosNoSoportadosYRespetaFechasInvalidasOFuturas() {
        for (url in listOf("http://example.test", "https://user:pass@example.test", "javascript:alert(1)")) {
            assertTrue(content().copy(sponsored = SponsoredCampaigns(true, listOf(campaign(target = SponsoredTarget("url", url = url))))).project(DiscoveryState(), now).sponsored.isEmpty())
        }
        assertFalse(placementIsLive("inválida", null, now))
        assertFalse(placementIsLive((now + 1.seconds).toString(), null, now))
        assertFalse(placementIsLive(now.toString(), "inválida", now))
        assertFalse(placementIsLive(now.toString(), now.toString(), now))
        assertTrue(campaign(target = SponsoredTarget("venue", venueId = "v")).target.isSupported())
    }

    @Test fun refrescaAmbasSeccionesYErrorNoBorraContenidoNiAfectaOtrasFuentes() = runTest {
        val source = Source(content())
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.reload(); runCurrent()
        assertEquals("a", model.state.value.discovery.featured.single().card.id)
        source.fail = true
        model.reload(); runCurrent()
        assertNotNull(model.state.value.discovery.error)
        assertEquals("c", model.state.value.discovery.sponsored.single().id)
        assertNull(model.state.value.error)
        assertNull(model.state.value.offersError)
        assertNull(model.state.value.postsError)
        source.fail = false; source.page = DiscoverPayload()
        model.reload(); runCurrent()
        assertTrue(model.state.value.discovery.featured.isEmpty())
        assertTrue(model.state.value.discovery.sponsored.isEmpty())
        assertNull(model.state.value.discovery.error)
        assertEquals(3, source.calls.size)
    }

    @Test fun paginaLasSeccionesPorSeparadoSinDuplicarNiReiniciarLaOtra() = runTest {
        val source = Source(content().let { it.copy(featuredVenues = it.featuredVenues.copy(nextCursor = "f2"), sponsored = it.sponsored.copy(nextCursor = "s2")) })
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.reload(); runCurrent()
        source.page = content().copy(featuredVenues = FeaturedVenues(true, listOf(featured("a"), featured("b"))))
        model.loadMoreFeatured(); runCurrent()
        assertEquals(listOf("a", "b"), model.state.value.discovery.featured.map { it.card.id })
        assertTrue(model.state.value.discovery.hasMoreSponsored)
        source.page = content().copy(sponsored = SponsoredCampaigns(true, listOf(campaign(), campaign("d"))))
        model.loadMoreSponsored(); runCurrent()
        assertEquals(listOf("c", "d"), model.state.value.discovery.sponsored.map { it.id })
        assertEquals(listOf("a", "b"), model.state.value.discovery.featured.map { it.card.id })
        assertEquals(listOf(null to null, "f2" to null, null to "s2"), source.calls)
    }

    @Test fun retiraContenidoAlVencerSinEsperarUnMinutoNiOtraPeticion() = runTest {
        var clock = now
        val source = Source(content(now + 30.seconds))
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { clock }, this)
        model.onAppear(); runCurrent()
        assertEquals(1, model.state.value.discovery.featured.size)
        clock += 30.seconds; advanceTimeBy(30_000); runCurrent()
        assertTrue(model.state.value.discovery.featured.isEmpty())
        assertTrue(model.state.value.discovery.sponsored.isEmpty())
        assertNull(model.featuredOpened("placement-a"))
        assertNull(model.sponsoredOpened("c"))
        assertEquals(1, source.calls.size)
        model.onDisappear()
    }

    @Test fun cuentaSoloVisibilidadYOrigenSinDuplicarVistasNormales() = runTest {
        val source = Source(content())
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { now }, this)
        model.onAppear(); runCurrent()
        assertTrue(source.metrics.isEmpty(), "Recibir JSON no es una impresión")
        repeat(2) { model.featuredShown("placement-a"); model.sponsoredShown("c") }
        model.featuredShown("ausente"); model.sponsoredShown("ausente")
        assertEquals("a", model.featuredOpened("placement-a"))
        assertEquals("https://example.test/casa", model.sponsoredOpened("c")?.safeUrl())
        runCurrent()
        assertEquals(listOf("featured_impression:placement-a:a", "sponsored_impression:c:null", "featured_open:placement-a:a", "sponsored_click:c:null"), source.metrics)
        model.onDisappear(); model.onAppear(); runCurrent()
        model.featuredShown("placement-a"); runCurrent()
        assertEquals(2, source.metrics.count { it.startsWith("featured_impression") })
        model.onDisappear()
    }

    @Test fun abrirDetalleRegistraCadaAperturaSinContarClicNiCampanasInvalidas() = runTest {
        var current = now
        val source = Source(content(end = now + kotlin.time.Duration.parse("1m")))
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { current }, this)
        model.reload(); runCurrent()
        repeat(2) { assertEquals("c", model.sponsoredDetailOpened("c")?.id) }
        assertNull(model.sponsoredDetailOpened("ausente"))
        runCurrent()
        assertEquals(listOf("sponsored_detail_open:c:null", "sponsored_detail_open:c:null"), source.metrics)
        current = now + kotlin.time.Duration.parse("2m")
        assertNull(model.sponsoredDetailOpened("c"))
        runCurrent()
        assertEquals(2, source.metrics.size)
    }

    @Test fun pausaDeAnaliticosIncluyeLosDosSwimlanes() = runTest {
        val source = Source(content())
        val model = TodayViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler), analyticsEnabled = false), { now }, this)
        model.reload(); runCurrent()
        model.featuredShown("placement-a"); model.sponsoredShown("c")
        model.featuredOpened("placement-a"); model.sponsoredOpened("c"); model.sponsoredDetailOpened("c"); runCurrent()
        assertTrue(source.metrics.isEmpty())
    }
}
