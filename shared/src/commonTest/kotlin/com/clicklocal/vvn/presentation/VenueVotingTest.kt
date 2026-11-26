package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.T
import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.FixtureReader
import com.clicklocal.vvn.data.PromotionStatsResult
import com.clicklocal.vvn.data.RatingSummary
import com.clicklocal.vvn.data.VenueDetailPayload
import com.clicklocal.vvn.data.VvnApiException
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.data.VvnWriteDataSource
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VenueVotingTest {
    @Test
    fun consultaSoloAlAbrirYConservaContadoresSiElVotoSeGuardaSinAgregado() = runTest {
        val source = RatingSource()
        val viewModel = VenueDetailViewModel(
            VvnRepository(source, StandardTestDispatcher(testScheduler)), clock = { T.MON_09 }, scope = this,
        )
        viewModel.load("venue")
        runCurrent()
        assertEquals(0, source.reads)
        assertTrue(viewModel.state.value.voting.isAvailable)

        viewModel.openRating()
        runCurrent()
        assertEquals(1, source.reads)
        assertEquals(5, viewModel.state.value.voting.myStars)
        assertEquals("4.0", viewModel.state.value.ratingAvgLabel)

        viewModel.submitRating(4)
        viewModel.submitRating(2)
        runCurrent()
        assertTrue(viewModel.state.value.voting.isSaving)
        assertEquals(listOf(4), source.sent)
        source.reply.complete(RatingSummary(mine = 4))
        runCurrent()

        assertEquals(4, viewModel.state.value.voting.myStars)
        assertEquals(3, viewModel.state.value.ratingCount)
        assertEquals("4.0", viewModel.state.value.ratingAvgLabel)
        viewModel.onDisappear()
    }

    @Test
    fun unaFallaDeGuardadoConservaLasEstrellasYPermiteOtroIntento() = runTest {
        val source = RatingSource()
        val viewModel = VenueDetailViewModel(
            VvnRepository(source, StandardTestDispatcher(testScheduler)), clock = { T.MON_09 }, scope = this,
        )
        viewModel.load("venue")
        runCurrent()
        viewModel.openRating()
        runCurrent()
        viewModel.submitRating(2)
        source.reply.completeExceptionally(VvnApiException("server"))
        runCurrent()
        val voting = viewModel.state.value.voting
        assertEquals(5, voting.myStars)
        assertFalse(voting.isSaving)
        assertNotNull(voting.error)
        assertTrue(voting.canSubmit)
        viewModel.onDisappear()
    }

    private class RatingSource : VvnDataSource by FakeVvnDataSource(FixtureReader { null }), VvnWriteDataSource {
        var reads = 0
        val sent = mutableListOf<Int>()
        val reply = CompletableDeferred<RatingSummary>()

        override suspend fun venueDetail(id: String) = VenueDetailPayload(T.venue(id = id))
        override suspend fun rating(venueId: String): RatingSummary {
            reads++
            return RatingSummary(sum = 12, count = 3, mine = 5)
        }
        override suspend fun submitRating(venueId: String, stars: Int): RatingSummary {
            sent += stars
            return reply.await()
        }
        override suspend fun recordVenueStat(venueId: String, kind: String) = Unit
        override suspend fun recordPromotionStats(ids: List<String>, kind: String) =
            PromotionStatsResult(0, 0, 0, 100)
        override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) = Unit
        override suspend fun registerDevice(token: String, topics: List<String>) = Unit
    }
}
