package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.data.CouponGroup
import com.clicklocal.vvn.data.CouponsPayload
import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.FixtureReader
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.data.VvnApiException
import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.PromotionKind
import com.clicklocal.vvn.repository.InMemoryPreferences
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class CouponsViewModelTest {
    @Test
    fun filtraOrdenaPaginaYRecargaAlCambiarDeZona() = runTest {
        val calls = mutableListOf<Pair<String?, String?>>()
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int): CouponsPayload {
                calls += fraccionamiento to cursor
                return when {
                    fraccionamiento == "valle-imperial" -> CouponsPayload(emptyList(), total = 0)
                    cursor == "segunda" -> CouponsPayload(listOf(group("b")), total = 2)
                    else -> CouponsPayload(listOf(group("a")), nextCursor = "segunda", total = 2)
                }
            }
        }
        val preferences = InMemoryPreferences("capital-norte")
        val model = CouponsViewModel(
            VvnRepository(source, StandardTestDispatcher(testScheduler)),
            preferences, { now }, this,
        )

        model.reload()
        advanceUntilIdle()
        assertEquals(listOf("oferta-a", "cupon-a"), model.state.value.venues.single().promotions.map { it.id })
        assertTrue(model.state.value.hasMore)

        model.loadMore()
        advanceUntilIdle()
        assertEquals(listOf("a", "b"), model.state.value.venues.map { it.id })
        assertFalse(model.state.value.hasMore)

        preferences.fraccionamientoSlug = "valle-imperial"
        model.reload()
        assertTrue(model.state.value.venues.isEmpty())
        advanceUntilIdle()
        assertEquals(
            listOf<Pair<String?, String?>>("capital-norte" to null, "capital-norte" to "segunda", "valle-imperial" to null),
            calls,
        )
        assertTrue(model.state.value.venues.isEmpty())
    }

    @Test
    fun conservaLaPrimeraPaginaYReintentaElMismoCursor() = runTest {
        var attempts = 0
        val source = object : VvnDataSource by FakeVvnDataSource(FixtureReader { null }) {
            override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int): CouponsPayload {
                if (cursor == null) return CouponsPayload(listOf(group("a")), "segunda", total = 2)
                assertEquals("segunda", cursor)
                if (attempts++ == 0) throw VvnApiException("server")
                return CouponsPayload(listOf(group("b")), total = 2)
            }
        }
        val model = CouponsViewModel(
            VvnRepository(source, StandardTestDispatcher(testScheduler)),
            InMemoryPreferences(), { now }, this,
        )

        model.reload()
        advanceUntilIdle()
        model.loadMore()
        advanceUntilIdle()
        assertEquals(listOf("a"), model.state.value.venues.map { it.id })
        assertNotNull(model.state.value.error)

        model.retry()
        advanceUntilIdle()
        assertEquals(listOf("a", "b"), model.state.value.venues.map { it.id })
        assertEquals(2, attempts)
    }

    private fun group(id: String) = CouponGroup(
        venueId = id,
        venueName = "Negocio $id",
        venueWebPath = "/venue/$id",
        fraccionamientoId = "zone",
        promotions = listOf(
            Promotion("cupon-$id", id, PromotionKind.COUPON, "Cupón", code = "LOCAL"),
            Promotion("oferta-$id", id, title = "Oferta"),
            Promotion("vencida-$id", id, title = "Vencida", endsAt = now.toString()),
        ),
    )

    private val now = Instant.parse("2026-11-25T12:00:00Z")
}
