package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.T
import com.clicklocal.vvn.data.*
import com.clicklocal.vvn.model.*
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class PlazaDetailViewModelTest {
    private val plaza = Plaza("p", "f", "Plaza Prueba", "plaza-prueba", zona = "Norte", lat = 20.7, lng = -103.4,
        coverUrl = "https://example.test/plaza.webp", description = " Con estacionamiento ", amenities = listOf("Rampa", "", "Rampa"))
    private val cafe = T.venue("cafe", name = "Café", plazaId = "p", status = VenueStatus.OPEN, category = "cafeteria")
        .copy(floor = "Planta alta", localNumber = "4", hasPromo = true, media = VenueMedia(coverUrl = "cover", logoUrl = "logo"),
            stats = VenueStats(ratingSum = 14, ratingCount = 3))
    private val bank = T.venue("banco", name = "Banco", plazaId = "p")

    private class Source(var payload: PlazaPayload?) : VvnDataSource by FakeVvnDataSource(FixtureReader { null }), VvnWriteDataSource {
        val calls = mutableListOf<String>()
        var fail = false
        override suspend fun plaza(id: String): PlazaPayload? = if (fail) throw VvnApiException("server_error") else payload
        override suspend fun recordVvnStat(id: String, kind: String) { calls += "$kind:$id" }
        override suspend fun trackPlazaRent(plazaId: String, fraccionamientoId: String) { calls += "rent:$plazaId:$fraccionamientoId" }
        override suspend fun recordVenueStat(venueId: String, kind: String) {}
        override suspend fun recordPromotionStats(ids: List<String>, kind: String) = PromotionStatsResult(0, 0, 0, 100)
        override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) {}
        override suspend fun rating(venueId: String): RatingSummary? = null
        override suspend fun submitRating(venueId: String, stars: Int): RatingSummary = error("No es parte del recorrido")
    }

    private fun TestScope.model(source: Source) =
        PlazaDetailViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), { T.MON_09 }, backgroundScope)

    @Test fun proyectaLaPlazaYConservaElOrdenDeLaApi() = runTest {
        val model = model(Source(PlazaPayload(plaza, listOf(cafe, bank))))
        model.load("p"); runCurrent()
        val state = model.state.value
        assertFalse(state.isLoading)
        assertEquals("Norte · 2 locales", state.subtitle)
        assertEquals("Con estacionamiento", state.description)
        assertEquals(listOf("Rampa"), state.amenities)
        assertEquals("Plaza Prueba", state.mapPin?.label)
        assertEquals(listOf("cafe", "banco"), state.venues.map { it.id })
        val row = state.venues.first()
        assertEquals("logo", row.imageUrl)
        assertTrue(row.detail!!.endsWith("Planta alta · Local 4"))
        assertEquals(VenueStatus.OPEN, row.status)
        assertTrue(row.hasPromo)
        assertEquals("4.7", row.ratingAvgLabel)
        assertNull(state.venues.last().detail)
        assertTrue("Plaza Prueba" in state.rentMessage)
    }

    @Test fun sinCoordenadasOcultaMapaYSinLocalesNoFalla() = runTest {
        val model = model(Source(PlazaPayload(plaza.copy(zona = null, lat = null, lng = null))))
        model.load("p"); runCurrent()
        assertNull(model.state.value.mapPin)
        assertNull(model.state.value.directions)
        assertEquals("0 locales", model.state.value.subtitle)
    }

    @Test fun volverDeUnNegocioConservaElContenidoYCuentaUnaSolaVista() = runTest {
        val source = Source(PlazaPayload(plaza, listOf(cafe)))
        val model = model(source)
        model.load("p"); runCurrent()
        model.onDisappear()
        source.fail = true
        model.load("p")
        assertFalse(model.state.value.isLoading)
        runCurrent()
        assertNull(model.state.value.error)
        assertEquals(1, model.state.value.venues.size)
        model.recordRentTap(); runCurrent()
        assertEquals(listOf("plaza:p", "rent:p:f"), source.calls)
    }

    @Test fun errorInicialPermiteReintentarYPlazaAusenteNo() = runTest {
        val source = Source(PlazaPayload(plaza)).apply { fail = true }
        val model = model(source)
        model.load("p"); runCurrent()
        assertEquals(true, model.state.value.error?.isRetryable)
        source.fail = false; source.payload = null
        model.retry(); runCurrent()
        assertEquals("Esta plaza ya no está disponible.", model.state.value.error?.message)
        assertTrue(source.calls.isEmpty())
        source.payload = PlazaPayload(plaza)
        model.retry(); runCurrent()
        assertNull(model.state.value.error)
        assertEquals("Plaza Prueba", model.state.value.name)
    }

    @Test fun fichaDelNegocioConservaContenidoAlVolverDeLaPlaza() = runTest {
        var fail = false
        val venue = bank
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun venueDetail(id: String) =
                if (fail) throw VvnApiException("server_error") else VenueDetailPayload(venue)
        }
        val model = VenueDetailViewModel(VvnRepository(source, StandardTestDispatcher(testScheduler)), clock = { T.MON_09 }, scope = backgroundScope)
        model.load("banco"); runCurrent()
        model.onDisappear()
        fail = true
        model.load("banco"); runCurrent()
        assertFalse(model.state.value.isLoading)
        assertNull(model.state.value.error)
        assertEquals("Banco", model.state.value.name)
    }
}
