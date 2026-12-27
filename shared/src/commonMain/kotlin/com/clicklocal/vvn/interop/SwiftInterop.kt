package com.clicklocal.vvn.interop

import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.FixtureReader
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.presentation.CouponsState
import com.clicklocal.vvn.presentation.CouponsViewModel
import com.clicklocal.vvn.presentation.ExploreState
import com.clicklocal.vvn.presentation.ExploreViewModel
import com.clicklocal.vvn.presentation.MoreState
import com.clicklocal.vvn.presentation.MoreViewModel
import com.clicklocal.vvn.presentation.PlazaDetailState
import com.clicklocal.vvn.presentation.PlazaDetailViewModel
import com.clicklocal.vvn.presentation.TodayState
import com.clicklocal.vvn.presentation.TodayViewModel
import com.clicklocal.vvn.presentation.VenueDetailState
import com.clicklocal.vvn.presentation.VenueDetailViewModel
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Swift interop bridge. SKIE exposes top-level `Flow` functions as `AsyncSequence`;
 * properties and member functions expose raw kotlinx-coroutines `StateFlow` and require a
 * `FlowCollector`. [exploreStateFlow] and [venueDetailStateFlow] are top-level for that
 * reason. Kotlin defaults are unavailable through Objective-C, so these factories supply
 * the clock, coroutine scope and suspend lambdas. Compose uses Kotlin constructors and
 * properties directly.
 */

// ── State as AsyncSequence ──────────────────────────────────────────────────

fun exploreStateFlow(viewModel: ExploreViewModel): StateFlow<ExploreState> = viewModel.state

fun couponsStateFlow(viewModel: CouponsViewModel): StateFlow<CouponsState> = viewModel.state

fun todayStateFlow(viewModel: TodayViewModel): StateFlow<TodayState> = viewModel.state

fun moreStateFlow(viewModel: MoreViewModel): StateFlow<MoreState> = viewModel.state

fun venueDetailStateFlow(viewModel: VenueDetailViewModel): StateFlow<VenueDetailState> =
    viewModel.state

fun plazaDetailStateFlow(viewModel: PlazaDetailViewModel): StateFlow<PlazaDetailState> =
    viewModel.state

// ── Factories with defaults applied ─────────────────────────────────────────

fun makeExploreViewModel(
    repository: VvnRepository,
    preferences: VvnPreferences,
): ExploreViewModel = ExploreViewModel(repository = repository, preferences = preferences)

fun makeCouponsViewModel(repository: VvnRepository, preferences: VvnPreferences): CouponsViewModel =
    CouponsViewModel(repository = repository, preferences = preferences)

fun makeTodayViewModel(repository: VvnRepository): TodayViewModel = TodayViewModel(repository)

fun makeMoreViewModel(repository: VvnRepository, preferences: VvnPreferences): MoreViewModel =
    MoreViewModel(repository, preferences)

fun makeVenueDetailViewModel(
    repository: VvnRepository,
    adminWhatsApp: String?,
): VenueDetailViewModel = VenueDetailViewModel(
    repository = repository,
    adminWhatsApp = adminWhatsApp,
)

fun makePlazaDetailViewModel(repository: VvnRepository): PlazaDetailViewModel =
    PlazaDetailViewModel(repository = repository)

/** Fixture data source. Remove once the API is available. */
fun makeFixtureDataSource(
    reader: FixtureReader,
    devOverlay: Boolean,
): VvnDataSource = FakeVvnDataSource(reader = reader, devOverlay = devOverlay)

// General analytics were re-enabled for BOTH apps by the user on December 7, 2026.
// Opt-in push-open reporting retains its separate consent and queue.
fun makeRepository(dataSource: VvnDataSource): VvnRepository = VvnRepository(
    dataSource, analyticsEnabled = true, venueViewsEnabled = true,
)

fun initialPlazaDetailState(): PlazaDetailState = PlazaDetailState()

fun initialTodayState(): TodayState = TodayState()
