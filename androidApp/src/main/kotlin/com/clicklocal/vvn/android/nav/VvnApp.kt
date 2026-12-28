package com.clicklocal.vvn.android.nav

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.android.common.VvnLogo
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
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
import com.clicklocal.vvn.android.venue.PlazaDetailScreen
import com.clicklocal.vvn.android.venue.VenueDetailScreen
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.repository.Outcome

/**
 * Hosts the three tabs, coupons and venue detail. The website's sidebar is web-specific.
 * Explore stores the neighborhood selection as a preference. On venue detail, hide the tab
 * bar so the cover reaches the top and keep system back and predictive back available.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VvnApp(
    repository: VvnRepository,
    preferences: VvnPreferences,
    adminWhatsApp: String?,
    incomingLink: String? = null,
    onLinkConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    var linkError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(incomingLink) {
        val url = incomingLink ?: return@LaunchedEffect
        when (val result = repository.resolveVenueLink(url, preferences)) {
            is Outcome.Success -> navController.navigate(Route.Venue(result.value)) { launchSingleTop = true }
            is Outcome.Failure -> linkError = result.error.message
        }
        onLinkConsumed()
    }
    if (linkError != null) {
        AlertDialog(
            onDismissRequest = { linkError = null },
            title = { Text("No pudimos abrir el enlace") },
            text = { Text(linkError.orEmpty()) },
            confirmButton = { TextButton(onClick = { linkError = null }) { Text("Aceptar") } },
        )
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val isOwner = backStackEntry?.destination?.hasRoute(Route.Owner::class) == true
    val isCoupons = backStackEntry?.destination?.hasRoute(Route.Cupones::class) == true
    val isDetail = backStackEntry?.destination?.let {
        it.hasRoute(Route.Venue::class) || it.hasRoute(Route.Plaza::class)
    } == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isCoupons) {
                TopAppBar(title = { Text("Cupones de la zona") }, navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver a Descubre")
                    }
                })
            } else if (!isDetail && !isOwner) {
                TopAppBar(title = {
                    VvnLogo()
                })
            }
        },
        bottomBar = {
            if (!isDetail && !isCoupons && !isOwner) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        val selected = backStackEntry?.destination?.let { destination ->
                            when (tab) {
                                Tab.EXPLORAR -> destination.hasRoute(Route.Explorar::class)
                                Tab.HOY -> destination.hasRoute(Route.Hoy::class)
                                Tab.MAS -> destination.hasRoute(Route.Mas::class)
                            }
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) repository.analytics.tabSelected(tab.name.lowercase())
                                navController.navigate(tab.route) {
                                    popUpTo(Route.Hoy) { saveState = true }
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
            startDestination = Route.Hoy,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable<Route.Explorar> {
                val viewModel: AndroidExploreViewModel = viewModel(
                    factory = AndroidExploreViewModel.Factory(repository, preferences),
                )
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Run the minute ticker while the screen is active.
                DisposableEffect(Unit) {
                    viewModel.core.onAppear()
                    onDispose { viewModel.core.onDisappear() }
                }
                ExploreScreen(
                    state = state,
                    onQueryChange = viewModel.core::onQueryChange,
                    onChipSelect = viewModel.core::onChipSelect,
                    onSelectFraccionamiento = viewModel.core::selectFraccionamiento,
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
                    onCoupons = { navController.navigate(Route.Cupones) { launchSingleTop = true } },
                    onOfferShown = core::offerShown,
                    onRetryOffers = core::retryOffers,
                    onRetryPosts = core::retryPosts,
                    onOpenPost = core::openPost,
                    onRetryArticle = core::retryArticle,
                    onCloseArticle = core::closeArticle,
                    onRetryDiscovery = core::retryDiscovery,
                    onMoreFeatured = core::loadMoreFeatured,
                    onMoreSponsored = core::loadMoreSponsored,
                    onFeaturedShown = core::featuredShown,
                    onFeaturedOpen = core::featuredOpened,
                    onSponsoredShown = core::sponsoredShown,
                    onSponsoredOpen = core::sponsoredOpened,
                    onSponsoredDetailOpen = core::sponsoredDetailOpened,
                    onEntrepreneurOpen = core::entrepreneurOpened,
                    onMoreEntrepreneurs = core::loadMoreEntrepreneurs,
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
                    contentPadding = insets,
                    onOwner = { navController.navigate(Route.Owner) },
                )
            }

            composable<Route.Owner> {
                com.clicklocal.vvn.android.owner.OwnerScreen(
                    onBack = { navController.popBackStack() },
                    onViewVenue = { navController.navigate(Route.Venue(it)) },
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
                    venueId = route.id,
                    state = state,
                    onOpenRating = viewModel.core::openRating,
                    onSubmitRating = viewModel.core::submitRating,
                    onPrimaryAction = viewModel.core::recordPrimaryAction,
                    onDeliveryOpen = viewModel.core::deliveryOpened,
                    onGoogleReviewOpen = viewModel.core::googleReviewOpened,
                    onPromotionCopied = repository.analytics::promotionCopied,
                    onPlazaClick = { id ->
                        // A venue opened from the plaza returns to it, so moving between a
                        // plaza and its businesses never piles up copies of the same screen.
                        if (!navController.popBackStack(Route.Plaza(id), inclusive = false)) {
                            navController.navigate(Route.Plaza(id)) { launchSingleTop = true }
                        }
                    },
                    onBack = { navController.popBackStack() },
                    onRetry = viewModel.core::retry,
                )
            }

            composable<Route.Plaza> { entry ->
                val route = entry.toRoute<Route.Plaza>()
                val viewModel: AndroidPlazaDetailViewModel = viewModel(
                    factory = AndroidPlazaDetailViewModel.Factory(repository),
                )
                val core = viewModel.core
                val state by core.state.collectAsStateWithLifecycle()
                DisposableEffect(route.id) {
                    core.load(route.id)
                    onDispose { core.onDisappear() }
                }
                PlazaDetailScreen(
                    state = state,
                    onVenueClick = { navController.navigate(Route.Venue(it)) { launchSingleTop = true } },
                    onRentTap = core::recordRentTap,
                    onBack = { navController.popBackStack() },
                    onRetry = core::retry,
                )
            }
        }
    }
}
