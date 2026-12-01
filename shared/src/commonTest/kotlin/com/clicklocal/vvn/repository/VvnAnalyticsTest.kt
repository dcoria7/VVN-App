package com.clicklocal.vvn.repository

import com.clicklocal.vvn.data.PromotionStatsResult
import com.clicklocal.vvn.data.RatingSummary
import com.clicklocal.vvn.data.VvnWriteDataSource
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.FixtureReader
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class VvnAnalyticsTest {
    @Test
    fun pausaDescartaTodosLosEventosSinEnviarEscrituras() = runTest {
        val calls = mutableListOf<String>()
        val writer = object : VvnWriteDataSource {
            override suspend fun trackDelivery(venueId: String, platform: String) { calls += "delivery:$venueId:$platform" }
            override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) { calls += event }
            override suspend fun recordVenueStat(venueId: String, kind: String) { calls += kind }
            override suspend fun recordPromotionStats(ids: List<String>, kind: String): PromotionStatsResult {
                calls += kind
                return PromotionStatsResult(ids.size, ids.size, 0, 100)
            }
            override suspend fun rating(venueId: String): RatingSummary? = error("No es un evento")
            override suspend fun submitRating(venueId: String, stars: Int): RatingSummary = error("No es un evento")
            override suspend fun registerDevice(token: String, topics: List<String>) = error("No es un evento")
        }
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }), VvnWriteDataSource by writer {}
        val repository = VvnRepository(source, StandardTestDispatcher(testScheduler), analyticsEnabled = false)
        with(repository.analytics) {
            appOpened()
            tabSelected("hoy")
            search("café", "zona", false)
            venueView("venue")
            venueContact("venue", "whatsapp")
            venueContact("venue", "website")
            deliveryOpened("venue", "uber_eats")
            promotionViews(listOf("promo"))
            promotionCopied("promo")
        }
        runCurrent()
        assertEquals(emptyList(), calls)
    }

    @Test
    fun registraMetricasSinDuplicarAperturasNiReintentarErrores() = runTest {
        val calls = mutableListOf<String>()
        val writer = object : VvnWriteDataSource {
            override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) {
                calls += if (event == "tab_select") "$event:${meta["tab"]}" else event
            }

            override suspend fun recordVenueStat(venueId: String, kind: String) {
                calls += "venue:$kind:$venueId"
                if (kind == "view") error("Respuesta perdida")
            }

            override suspend fun recordPromotionStats(ids: List<String>, kind: String): PromotionStatsResult {
                calls += "promos:$kind:${ids.size}"
                return PromotionStatsResult(ids.size, ids.size, 0, 100)
            }

            override suspend fun rating(venueId: String): RatingSummary? = error("No es una métrica")
            override suspend fun submitRating(venueId: String, stars: Int): RatingSummary = error("No es una métrica")
            override suspend fun registerDevice(token: String, topics: List<String>) = error("No es una métrica")
        }
        val analytics = VvnAnalytics(writer, backgroundScope)

        analytics.appOpened()
        analytics.appOpened()
        analytics.tabSelected("cupones")
        analytics.venueView("venue")
        analytics.venueContact("venue", "whatsapp")
        analytics.promotionViews((1..101).map(Int::toString) + "1")
        analytics.promotionCopied("1")
        runCurrent()

        assertEquals(
            listOf(
                "app_open", "tab_select:cupones", "venue:view:venue", "venue:whatsapp:venue",
                "promos:view:100", "promos:view:1", "promos:tap:1",
            ),
            calls,
        )
    }
}
