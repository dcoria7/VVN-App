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
import com.clicklocal.vvn.presentation.TodayState
import com.clicklocal.vvn.presentation.TodayViewModel
import com.clicklocal.vvn.presentation.VenueDetailState
import com.clicklocal.vvn.presentation.VenueDetailViewModel
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Puente para Swift.
 *
 * Existe por dos límites concretos de la interoperabilidad de Kotlin/Native y
 * SKIE, ninguno de los cuales debería ensuciar el núcleo:
 *
 *  1. **Los `Flow` solo se convierten a `AsyncSequence` en funciones de nivel
 *     superior.** Una propiedad de clase, o una función miembro, llega a Swift
 *     como el `StateFlow` crudo de kotlinx-coroutines y habría que recolectarla
 *     a mano con un `FlowCollector`. Por eso [exploreStateFlow] y
 *     [venueDetailStateFlow] son funciones sueltas.
 *
 *  2. **Los argumentos por default de Kotlin no cruzan a Objective-C.** Desde
 *     Swift, `ExploreViewModel(...)` exigiría pasar también el reloj y el
 *     `CoroutineScope`, y `FakeVvnDataSource(...)` una lambda suspendida. Las
 *     fábricas de abajo fijan los defaults de un lado solo.
 *
 * Compose no usa nada de este archivo: lee las propiedades y los constructores
 * directamente. Esto es exclusivamente el lado de iOS.
 */

// ── Estado como AsyncSequence ───────────────────────────────────────────────

fun exploreStateFlow(viewModel: ExploreViewModel): StateFlow<ExploreState> = viewModel.state

fun couponsStateFlow(viewModel: CouponsViewModel): StateFlow<CouponsState> = viewModel.state

fun todayStateFlow(viewModel: TodayViewModel): StateFlow<TodayState> = viewModel.state

fun moreStateFlow(viewModel: MoreViewModel): StateFlow<MoreState> = viewModel.state

fun venueDetailStateFlow(viewModel: VenueDetailViewModel): StateFlow<VenueDetailState> =
    viewModel.state

// ── Fábricas con los defaults ya aplicados ──────────────────────────────────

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

/** Fuente de datos de fixtures. Se borra cuando la API exista. */
fun makeFixtureDataSource(
    reader: FixtureReader,
    devOverlay: Boolean,
): VvnDataSource = FakeVvnDataSource(reader = reader, devOverlay = devOverlay)

// Analytics temporarily paused in BOTH apps while testing, including production
// builds. No queue is created, so test events cannot be sent later on resume.
// Restore analyticsEnabled here when the user requests collection again.
fun makeRepository(dataSource: VvnDataSource): VvnRepository = VvnRepository(dataSource, analyticsEnabled = false)

fun initialTodayState(): TodayState = TodayState()
