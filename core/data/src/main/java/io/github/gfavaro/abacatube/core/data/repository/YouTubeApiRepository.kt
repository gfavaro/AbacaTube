package io.github.gfavaro.abacatube.core.data.repository

import io.github.gfavaro.abacatube.core.common.result.AppResult
import io.github.gfavaro.abacatube.core.data.model.PaginatedPlaylistResult
import io.github.gfavaro.abacatube.core.data.model.PlaylistVideo
import io.github.gfavaro.abacatube.core.data.model.YouTubeMetadata

interface YouTubeApiRepository {
    suspend fun getChannelById(channelId: String): AppResult<YouTubeMetadata.Channel>
    suspend fun getChannelByHandle(handle: String): AppResult<YouTubeMetadata.Channel>
    suspend fun getVideoById(videoId: String): AppResult<YouTubeMetadata.Video>
    suspend fun getPlaylistById(playlistId: String): AppResult<YouTubeMetadata.Playlist>
    suspend fun getPlaylistItems(playlistId: String): AppResult<List<PlaylistVideo>>
    suspend fun getPlaylistItemsPage(playlistId: String, pageToken: String? = null): AppResult<PaginatedPlaylistResult>
    suspend fun searchVideosInChannel(channelId: String, query: String): AppResult<List<PlaylistVideo>>
}
