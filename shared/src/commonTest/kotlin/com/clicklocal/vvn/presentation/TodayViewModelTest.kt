package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.T
import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.FeedPayload
import com.clicklocal.vvn.data.FixtureReader
import com.clicklocal.vvn.data.VvnApiException
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.model.DailyUpdate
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
