package com.clicklocal.vvn.android.nav

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.clicklocal.vvn.android.explore.ExploreScreen
import com.clicklocal.vvn.android.coupons.CouponsScreen
import com.clicklocal.vvn.android.more.MoreScreen
import com.clicklocal.vvn.android.today.TodayScreen
import com.clicklocal.vvn.android.venue.VenueDetailScreen
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository

/**
 * Las cuatro pestañas y la ficha.
 *
 * El menú lateral de la web (`VvnMenu`) **no se porta**: es una convención web.
 * El selector de fraccionamiento tampoco es un control que navega como allá: es
 * preferencia persistente y vive dentro de Explorar.
 *
 * La barra de pestañas se oculta en la ficha para que la portada llegue a tope,
 * y el regreso es el back del sistema (con gesto predictivo, declarado en el
 * manifest), no un botón propio como único camino.
 */
@Composable
fun VvnApp(
    repository: VvnRepository,
    preferences: VvnPreferences,
    adminWhatsApp: String?,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val isDetail = backStackEntry?.destination?.hasRoute(Route.Venue::class) == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!isDetail) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        val selected = backStackEntry?.destination?.let { destination ->
                            when (tab) {
                                Tab.EXPLORAR -> destination.hasRoute(Route.Explorar::class)
                                Tab.CUPONES -> destination.hasRoute(Route.Cupones::class)
                                Tab.HOY -> destination.hasRoute(Route.Hoy::class)
                                Tab.MAS -> destination.hasRoute(Route.Mas::class)
                            }
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) repository.analytics.tabSelected(tab.name.lowercase())
                                navController.navigate(tab.route) {
                                    popUpTo(Route.Explorar) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { insets ->
        NavHost(
            navController = navController,
            startDestination = Route.Explorar,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable<Route.Explorar> {
                val viewModel: AndroidExploreViewModel = viewModel(
                    factory = AndroidExploreViewModel.Factory(repository, preferences),
                )
                val state by viewModel.state.collectAsStateWithLifecycle()
                // El ticker del minuto solo corre mientras la pantalla está viva.
                DisposableEffect(Unit) {
                    viewModel.core.onAppear()
                    onDispose { viewModel.core.onDisappear() }
                }
                ExploreScreen(
                    state = state,
                    onQueryChange = viewModel.core::onQueryChange,
                    onChipSelect = viewModel.core::onChipSelect,
                    onVenueClick = { navController.navigate(Route.Venue(it)) },
                    onRefresh = viewModel.core::refresh,
                    onRetry = viewModel.core::retry,
                    onLoadMoreOpen = viewModel.core::loadMoreOpen,
                    onLoadMoreClosed = viewModel.core::loadMoreClosed,
                    onClearQuery = viewModel.core::clearQuery,
                    modifier = Modifier.padding(top = insets.calculateTopPadding()),
                    contentPadding = PaddingValues(bottom = insets.calculateBottomPadding()),
                )
            }

            composable<Route.Cupones> {
                val viewModel: AndroidCouponsViewModel = viewModel(
                    factory = AndroidCouponsViewModel.Factory(repository, preferences),
                )
                val core = viewModel.core
                val state by core.state.collectAsStateWithLifecycle()
                DisposableEffect(core) {
                    core.onAppear()
                    onDispose { core.onDisappear() }
                }
                CouponsScreen(
                    state = state,
                    onPromotionCopied = repository.analytics::promotionCopied,
                    onVenueClick = { navController.navigate(Route.Venue(it)) },
                    onRefresh = core::reload,
                    onRetry = core::retry,
                    onLoadMore = core::loadMore,
                    contentPadding = insets,
                )
            }

            composable<Route.Hoy> {
                val viewModel: AndroidTodayViewModel = viewModel(
                    factory = AndroidTodayViewModel.Factory(repository),
                )
                val core = viewModel.core
                val state by core.state.collectAsStateWithLifecycle()
                DisposableEffect(core) {
                    core.onAppear()
                    onDispose { core.onDisappear() }
                }
                TodayScreen(
                    state = state,
                    onVenueClick = { navController.navigate(Route.Venue(it)) },
                    onRefresh = core::reload,
                    onRetry = core::retry,
                    onLoadMore = core::loadMore,
                    contentPadding = insets,
                )
            }

            composable<Route.Mas> {
                val viewModel: AndroidMoreViewModel = viewModel(
                    factory = AndroidMoreViewModel.Factory(repository, preferences),
                )
                val core = viewModel.core
                val state by core.state.collectAsStateWithLifecycle()
                LaunchedEffect(core) { core.onAppear() }
                MoreScreen(
                    state = state,
                    onSelectFraccionamiento = core::selectFraccionamiento,
                    onRetry = core::reload,
                    contentPadding = insets,
                )
            }

            composable<Route.Venue> { entry ->
                val route = entry.toRoute<Route.Venue>()
                val viewModel: AndroidVenueDetailViewModel = viewModel(
                    factory = AndroidVenueDetailViewModel.Factory(repository, adminWhatsApp),
                )
                val state by viewModel.state.collectAsStateWithLifecycle()
                DisposableEffect(route.id) {
                    viewModel.core.load(route.id)
                    onDispose { viewModel.core.onDisappear() }
                }
                VenueDetailScreen(
                    state = state,
                    onOpenRating = viewModel.core::openRating,
                    onSubmitRating = viewModel.core::submitRating,
                    onPrimaryAction = viewModel.core::recordPrimaryAction,
                    onPromotionCopied = repository.analytics::promotionCopied,
                    onBack = { navController.popBackStack() },
                    onRetry = viewModel.core::retry,
                )
            }
        }
    }
}
