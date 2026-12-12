package io.github.degipe.youtubewhitelist.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface Route {
    @Serializable data object TvSync : Route
    @Serializable data object Splash : Route
    @Serializable data object SignIn : Route
    @Serializable data object PinSetup : Route
    @Serializable data object PinEntry : Route
    @Serializable data object PinChange : Route
    @Serializable data object ProfileCreation : Route
    @Serializable data class KidHome(val profileId: String) : Route
    @Serializable data object ParentDashboard : Route
    @Serializable data class WhitelistManager(val profileId: String) : Route
    @Serializable data class WebViewBrowser(val profileId: String) : Route
    @Serializable data class ChannelDetail(
        val profileId: String,
        val channelId: String,
        val channelTitle: String,
        val channelThumbnailUrl: String
    ) : Route
    @Serializable data class VideoPlayer(
        val profileId: String,
        val videoId: String,
        val videoTitle: String = "",
        val channelTitle: String? = null,
        val channelId: String? = null,
        /** Comma-separated video ids defining the play queue order (show/playlist order). */
        val queueVideoIds: String = ""
    ) : Route
    @Serializable data class KidSearch(val profileId: String) : Route
    @Serializable data class SleepMode(val profileId: String) : Route
    @Serializable data object ProfileSelector : Route
    @Serializable data class ProfileEdit(val profileId: String) : Route
    @Serializable data class WatchStats(val profileId: String) : Route
    @Serializable data class ExportImport(val parentAccountId: String) : Route
    @Serializable data class PlaylistDetail(
        val profileId: String,
        val playlistId: String,
        val playlistTitle: String,
        val playlistThumbnailUrl: String
    ) : Route
    @Serializable data class CuratedShow(
        val profileId: String,
        val playlistId: String,
        val playlistTitle: String,
        val groupKey: String,
        val groupTitle: String
    ) : Route
    @Serializable data object About : Route
    @Serializable data object XtreamSettings : Route
    @Serializable data class XtreamCatalog(val profileId: String) : Route
    @Serializable data class XtreamSeriesDetail(
        val profileId: String,
        val whitelistId: String,
        val title: String
    ) : Route
    @Serializable data class XtreamPlayer(
        val profileId: String,
        val whitelistId: String,
        val episodeId: String
    ) : Route
}
