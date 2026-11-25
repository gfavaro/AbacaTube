package io.github.degipe.youtubewhitelist.navigation

import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.degipe.youtubewhitelist.feature.xtream.kid.XtreamPlayerScreen
import io.github.degipe.youtubewhitelist.feature.xtream.kid.XtreamPlayerViewModel
import io.github.degipe.youtubewhitelist.feature.xtream.kid.XtreamSeriesDetailScreen
import io.github.degipe.youtubewhitelist.feature.xtream.kid.XtreamSeriesDetailViewModel
import io.github.degipe.youtubewhitelist.feature.xtream.parent.XtreamCatalogScreen
import io.github.degipe.youtubewhitelist.feature.xtream.parent.XtreamCatalogViewModel
import io.github.degipe.youtubewhitelist.feature.xtream.parent.XtreamSettingsScreen
import io.github.degipe.youtubewhitelist.feature.xtream.parent.XtreamSettingsViewModel

/** Sideload builds include the optional Xtream series source. */
const val XTREAM_AVAILABLE = true

fun NavGraphBuilder.xtreamDestinations(navController: NavHostController) {
    composable<Route.XtreamSeriesDetail> { backStackEntry ->
        val route = backStackEntry.toRoute<Route.XtreamSeriesDetail>()
        val viewModel: XtreamSeriesDetailViewModel =
            hiltViewModel<XtreamSeriesDetailViewModel, XtreamSeriesDetailViewModel.Factory> { factory ->
                factory.create(route.profileId, route.whitelistId, route.title)
            }
        XtreamSeriesDetailScreen(
            viewModel = viewModel,
            onNavigateBack = { navController.popBackStack() },
            onEpisodeClick = { episodeId ->
                navController.navigate(Route.XtreamPlayer(route.profileId, route.whitelistId, episodeId))
            }
        )
    }

    composable<Route.XtreamPlayer> { backStackEntry ->
        val route = backStackEntry.toRoute<Route.XtreamPlayer>()
        val viewModel: XtreamPlayerViewModel =
            hiltViewModel<XtreamPlayerViewModel, XtreamPlayerViewModel.Factory> { factory ->
                factory.create(route.profileId, route.whitelistId, route.episodeId)
            }
        XtreamPlayerScreen(
            viewModel = viewModel,
            onNavigateBack = { navController.popBackStack() },
            onParentAccess = { navController.navigate(Route.PinEntry) }
        )
    }

    composable<Route.XtreamCatalog> { backStackEntry ->
        val route = backStackEntry.toRoute<Route.XtreamCatalog>()
        val viewModel: XtreamCatalogViewModel =
            hiltViewModel<XtreamCatalogViewModel, XtreamCatalogViewModel.Factory> { factory ->
                factory.create(route.profileId)
            }
        XtreamCatalogScreen(
            viewModel = viewModel,
            onNavigateBack = { navController.popBackStack() },
            onOpenSettings = { navController.navigate(Route.XtreamSettings) }
        )
    }

    composable<Route.XtreamSettings> {
        val viewModel: XtreamSettingsViewModel = hiltViewModel()
        XtreamSettingsScreen(
            viewModel = viewModel,
            onNavigateBack = { navController.popBackStack() }
        )
    }
}
