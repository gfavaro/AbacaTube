package io.github.degipe.youtubewhitelist.navigation

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.degipe.youtubewhitelist.feature.kid.ui.channel.ChannelDetailScreen
import io.github.degipe.youtubewhitelist.feature.kid.ui.channel.ChannelDetailViewModel
import io.github.degipe.youtubewhitelist.feature.kid.ui.home.KidHomeScreen
import io.github.degipe.youtubewhitelist.feature.kid.ui.home.KidHomeViewModel
import io.github.degipe.youtubewhitelist.feature.kid.ui.player.VideoPlayerScreen
import io.github.degipe.youtubewhitelist.feature.kid.ui.player.VideoPlayerViewModel
import io.github.degipe.youtubewhitelist.feature.kid.ui.curated.CuratedShowScreen
import io.github.degipe.youtubewhitelist.feature.kid.ui.curated.CuratedShowViewModel
import io.github.degipe.youtubewhitelist.feature.kid.ui.playlist.PlaylistDetailScreen
import io.github.degipe.youtubewhitelist.feature.kid.ui.playlist.PlaylistDetailViewModel
import io.github.degipe.youtubewhitelist.feature.kid.ui.search.KidSearchScreen
import io.github.degipe.youtubewhitelist.feature.kid.ui.search.KidSearchViewModel
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerManager
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerStatus
import io.github.degipe.youtubewhitelist.feature.sleep.ui.SleepModeScreen
import io.github.degipe.youtubewhitelist.feature.sleep.ui.SleepModeViewModel
import io.github.degipe.youtubewhitelist.feature.parent.ui.browser.WebViewBrowserScreen
import io.github.degipe.youtubewhitelist.feature.parent.ui.browser.WebViewBrowserViewModel
import io.github.degipe.youtubewhitelist.feature.parent.ui.dashboard.ParentDashboardScreen
import io.github.degipe.youtubewhitelist.feature.parent.ui.dashboard.ParentDashboardViewModel
import io.github.degipe.youtubewhitelist.feature.parent.ui.exportimport.ExportImportScreen
import io.github.degipe.youtubewhitelist.feature.parent.ui.exportimport.ExportImportViewModel
import io.github.degipe.youtubewhitelist.feature.parent.ui.profile.ProfileEditScreen
import io.github.degipe.youtubewhitelist.feature.parent.ui.profile.ProfileEditViewModel
import io.github.degipe.youtubewhitelist.feature.parent.ui.stats.WatchStatsScreen
import io.github.degipe.youtubewhitelist.feature.parent.ui.stats.WatchStatsViewModel
import io.github.degipe.youtubewhitelist.feature.parent.ui.whitelist.WhitelistManagerScreen
import io.github.degipe.youtubewhitelist.feature.parent.ui.about.AboutScreen
import io.github.degipe.youtubewhitelist.feature.parent.ui.whitelist.WhitelistManagerViewModel
import io.github.degipe.youtubewhitelist.ui.screen.profile.ProfileSelectorScreen
import io.github.degipe.youtubewhitelist.ui.screen.profile.ProfileSelectorViewModel
import io.github.degipe.youtubewhitelist.ui.screen.auth.SignInScreen
import io.github.degipe.youtubewhitelist.ui.screen.pin.PinChangeScreen
import io.github.degipe.youtubewhitelist.ui.screen.pin.PinEntryScreen
import io.github.degipe.youtubewhitelist.ui.screen.pin.PinSetupScreen
import io.github.degipe.youtubewhitelist.ui.screen.profile.ProfileCreationScreen
import io.github.degipe.youtubewhitelist.ui.screen.splash.SplashScreen
import io.github.degipe.youtubewhitelist.tv.isKioskBuild
import io.github.degipe.youtubewhitelist.tv.TvSyncScreen

@Composable
fun AppNavigation(
    sleepTimerManager: SleepTimerManager,
    navController: NavHostController = rememberNavController()
) {
    // In kiosk mode, skip Google sign-in and sync the allowlist first.
    val startDestination: Route =
        if (isKioskBuild(LocalContext.current)) Route.TvSync else Route.Splash

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable<Route.TvSync> {
            TvSyncScreen(
                onReady = {
                    navController.navigate(Route.Splash) {
                        popUpTo<Route.TvSync> { inclusive = true }
                    }
                }
            )
        }

        composable<Route.Splash> {
            SplashScreen(
                onFirstRun = {
                    navController.navigate(Route.SignIn) {
                        popUpTo<Route.Splash> { inclusive = true }
                    }
                },
                onReturningUser = { profileId ->
                    navController.navigate(Route.KidHome(profileId)) {
                        popUpTo<Route.Splash> { inclusive = true }
                    }
                },
                onMultipleProfiles = {
                    navController.navigate(Route.ProfileSelector) {
                        popUpTo<Route.Splash> { inclusive = true }
                    }
                }
            )
        }

        composable<Route.SignIn> {
            SignInScreen(
                onSignInSuccess = {
                    navController.navigate(Route.PinSetup) {
                        popUpTo<Route.SignIn> { inclusive = true }
                    }
                }
            )
        }

        composable<Route.PinSetup> {
            PinSetupScreen(
                onPinSet = {
                    navController.navigate(Route.ProfileCreation) {
                        popUpTo<Route.PinSetup> { inclusive = true }
                    }
                }
            )
        }

        composable<Route.PinEntry> {
            val pinContext = LocalContext.current
            PinEntryScreen(
                onPinVerified = {
                    // Stop screen pinning when parent accesses parent mode
                    try {
                        (pinContext as? Activity)?.stopLockTask()
                    } catch (_: Exception) {
                        // Screen pinning was not active
                    }
                    // Dismiss sleep timer overlay if expired
                    if (sleepTimerManager.state.value.status == SleepTimerStatus.EXPIRED) {
                        sleepTimerManager.stopTimer()
                    }
                    navController.navigate(Route.ParentDashboard) {
                        popUpTo<Route.PinEntry> { inclusive = true }
                    }
                },
                onCancel = {
                    navController.popBackStack()
                }
            )
        }

        composable<Route.PinChange> {
            PinChangeScreen(
                onPinChanged = {
                    navController.popBackStack()
                },
                onCancel = {
                    navController.popBackStack()
                }
            )
        }

        composable<Route.ProfileCreation> {
            ProfileCreationScreen(
                onProfileCreated = { profileId ->
                    navController.navigate(Route.KidHome(profileId)) {
                        popUpTo<Route.ProfileCreation> { inclusive = true }
                    }
                }
            )
        }

        composable<Route.KidHome> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.KidHome>()
            val context = LocalContext.current
            val viewModel: KidHomeViewModel =
                hiltViewModel<KidHomeViewModel, KidHomeViewModel.Factory> { factory ->
                    factory.create(route.profileId)
                }

            // Start screen pinning when entering kid mode
            LaunchedEffect(Unit) {
                try {
                    (context as? Activity)?.startLockTask()
                } catch (_: Exception) {
                    // Screen pinning not available or already active
                }
            }

            KidHomeScreen(
                viewModel = viewModel,
                onParentAccess = {
                    navController.navigate(Route.PinEntry)
                },
                onSearchClick = {
                    navController.navigate(Route.KidSearch(route.profileId))
                },
                onChannelClick = { channelId, channelTitle, thumbnailUrl ->
                    navController.navigate(
                        Route.ChannelDetail(route.profileId, channelId, channelTitle, thumbnailUrl)
                    )
                },
                onVideoClick = { videoId, videoTitle, channelTitle ->
                    navController.navigate(
                        Route.VideoPlayer(
                            profileId = route.profileId,
                            videoId = videoId,
                            videoTitle = videoTitle,
                            channelTitle = channelTitle
                        )
                    )
                },
                onSeriesClick = if (XTREAM_AVAILABLE) {
                    { whitelistId, title, _ ->
                        navController.navigate(Route.XtreamSeriesDetail(route.profileId, whitelistId, title))
                    }
                } else null,
                onPlaylistClick = { youtubeId, title, thumbnailUrl ->
                    navController.navigate(
                        Route.PlaylistDetail(route.profileId, youtubeId, title, thumbnailUrl)
                    )
                },
                onCuratedShowClick = { playlistId, playlistTitle, groupKey, groupTitle ->
                    navController.navigate(
                        Route.CuratedShow(
                            profileId = route.profileId,
                            playlistId = playlistId,
                            playlistTitle = playlistTitle,
                            groupKey = groupKey,
                            groupTitle = groupTitle
                        )
                    )
                }
            )
        }

        composable<Route.ChannelDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.ChannelDetail>()
            val viewModel: ChannelDetailViewModel =
                hiltViewModel<ChannelDetailViewModel, ChannelDetailViewModel.Factory> { factory ->
                    factory.create(route.channelId, route.channelTitle)
                }
            ChannelDetailScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onVideoClick = { videoId, videoTitle, channelTitle ->
                    navController.navigate(
                        Route.VideoPlayer(
                            profileId = route.profileId,
                            videoId = videoId,
                            videoTitle = videoTitle,
                            channelTitle = channelTitle,
                            channelId = route.channelId
                        )
                    )
                }
            )
        }

        composable<Route.VideoPlayer> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.VideoPlayer>()
            val viewModel: VideoPlayerViewModel =
                hiltViewModel<VideoPlayerViewModel, VideoPlayerViewModel.Factory> { factory ->
                    factory.create(
                        route.profileId, route.videoId, route.videoTitle, route.channelTitle, route.channelId,
                        route.queueVideoIds.split(",").filter { it.isNotBlank() }
                    )
                }
            VideoPlayerScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onParentAccess = {
                    navController.navigate(Route.PinEntry)
                }
            )
        }

        composable<Route.KidSearch> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.KidSearch>()
            val viewModel: KidSearchViewModel =
                hiltViewModel<KidSearchViewModel, KidSearchViewModel.Factory> { factory ->
                    factory.create(route.profileId)
                }
            KidSearchScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onVideoClick = { videoId, videoTitle, channelTitle ->
                    navController.navigate(
                        Route.VideoPlayer(
                            profileId = route.profileId,
                            videoId = videoId,
                            videoTitle = videoTitle,
                            channelTitle = channelTitle
                        )
                    )
                },
                onChannelClick = { channelId, channelTitle, thumbnailUrl ->
                    navController.navigate(
                        Route.ChannelDetail(route.profileId, channelId, channelTitle, thumbnailUrl)
                    )
                },
                onPlaylistClick = { youtubeId, title, thumbnailUrl ->
                    navController.navigate(
                        Route.PlaylistDetail(route.profileId, youtubeId, title, thumbnailUrl)
                    )
                },
                onXtreamSeriesClick = { whitelistId, title, _ ->
                    if (XTREAM_AVAILABLE) {
                        navController.navigate(Route.XtreamSeriesDetail(route.profileId, whitelistId, title))
                    }
                }
            )
        }

        composable<Route.PlaylistDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.PlaylistDetail>()
            val viewModel: PlaylistDetailViewModel =
                hiltViewModel<PlaylistDetailViewModel, PlaylistDetailViewModel.Factory> { factory ->
                    factory.create(route.profileId, route.playlistId)
                }
            PlaylistDetailScreen(
                viewModel = viewModel,
                playlistTitle = route.playlistTitle,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onVideoClick = { videoId, videoTitle, channelTitle ->
                    navController.navigate(
                        Route.VideoPlayer(
                            profileId = route.profileId,
                            videoId = videoId,
                            videoTitle = videoTitle,
                            channelTitle = channelTitle,
                            channelId = route.playlistId.takeIf { it.startsWith("curated:${route.profileId}:") },
                            queueVideoIds = viewModel.uiState.value.videos.joinToString(",") { it.videoId }
                        )
                    )
                }
            )
        }

        composable<Route.CuratedShow> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.CuratedShow>()
            val viewModel: CuratedShowViewModel =
                hiltViewModel<CuratedShowViewModel, CuratedShowViewModel.Factory> { factory ->
                    factory.create(route.profileId, route.playlistId, route.playlistTitle, route.groupKey)
                }
            CuratedShowScreen(
                viewModel = viewModel,
                showTitle = route.groupTitle,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onVideoClick = { videoId, videoTitle, channelTitle ->
                    navController.navigate(
                        Route.VideoPlayer(
                            profileId = route.profileId,
                            videoId = videoId,
                            videoTitle = videoTitle,
                            channelTitle = channelTitle,
                            channelId = route.playlistId,
                            queueVideoIds = viewModel.uiState.value.videos.joinToString(",") { it.videoId }
                        )
                    )
                }
            )
        }

        composable<Route.ParentDashboard> {
            val viewModel: ParentDashboardViewModel = hiltViewModel()
            ParentDashboardScreen(
                viewModel = viewModel,
                onBackToKidMode = { profileId ->
                    navController.navigate(Route.KidHome(profileId)) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
                onChangePin = {
                    navController.navigate(Route.PinChange)
                },
                onOpenWhitelistManager = { profileId ->
                    navController.navigate(Route.WhitelistManager(profileId))
                },
                onOpenBrowser = { profileId ->
                    navController.navigate(Route.WebViewBrowser(profileId))
                },
                onOpenSleepMode = { profileId ->
                    navController.navigate(Route.SleepMode(profileId))
                },
                onEditProfile = { profileId ->
                    navController.navigate(Route.ProfileEdit(profileId))
                },
                onWatchStats = { profileId ->
                    navController.navigate(Route.WatchStats(profileId))
                },
                onExportImport = { parentAccountId ->
                    navController.navigate(Route.ExportImport(parentAccountId))
                },
                onCreateProfile = {
                    navController.navigate(Route.ProfileCreation)
                },
                onAbout = {
                    navController.navigate(Route.About)
                },
                showXtreamSource = XTREAM_AVAILABLE,
                onXtreamSettings = {
                    navController.navigate(Route.XtreamSettings)
                },
                onBrowseSeries = { profileId ->
                    navController.navigate(Route.XtreamCatalog(profileId))
                }
            )
        }

        xtreamDestinations(navController)

        composable<Route.About> {
            AboutScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<Route.WhitelistManager> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.WhitelistManager>()
            val viewModel: WhitelistManagerViewModel =
                hiltViewModel<WhitelistManagerViewModel, WhitelistManagerViewModel.Factory> { factory ->
                    factory.create(route.profileId)
                }
            WhitelistManagerScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<Route.WebViewBrowser> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.WebViewBrowser>()
            val viewModel: WebViewBrowserViewModel = hiltViewModel()
            WebViewBrowserScreen(
                viewModel = viewModel,
                profileId = route.profileId,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<Route.SleepMode> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.SleepMode>()
            val viewModel: SleepModeViewModel =
                hiltViewModel<SleepModeViewModel, SleepModeViewModel.Factory> { factory ->
                    factory.create(route.profileId)
                }
            SleepModeScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onStartTimer = {
                    navController.navigate(Route.KidHome(route.profileId)) {
                        popUpTo<Route.SleepMode> { inclusive = true }
                    }
                }
            )
        }

        composable<Route.ProfileSelector> {
            val viewModel: ProfileSelectorViewModel = hiltViewModel()
            ProfileSelectorScreen(
                viewModel = viewModel,
                onProfileSelected = { profileId ->
                    navController.navigate(Route.KidHome(profileId)) {
                        popUpTo<Route.ProfileSelector> { inclusive = true }
                    }
                },
                onParentAccess = {
                    navController.navigate(Route.PinEntry)
                }
            )
        }

        composable<Route.ProfileEdit> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.ProfileEdit>()
            val viewModel: ProfileEditViewModel =
                hiltViewModel<ProfileEditViewModel, ProfileEditViewModel.Factory> { factory ->
                    factory.create(route.profileId)
                }
            ProfileEditScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProfileDeleted = {
                    navController.popBackStack()
                }
            )
        }

        composable<Route.WatchStats> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.WatchStats>()
            val viewModel: WatchStatsViewModel =
                hiltViewModel<WatchStatsViewModel, WatchStatsViewModel.Factory> { factory ->
                    factory.create(route.profileId)
                }
            WatchStatsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<Route.ExportImport> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.ExportImport>()
            val viewModel: ExportImportViewModel =
                hiltViewModel<ExportImportViewModel, ExportImportViewModel.Factory> { factory ->
                    factory.create(route.parentAccountId)
                }
            ExportImportScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
