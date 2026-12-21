package io.github.gfavaro.abacatube.core.data.model

data class PaginatedPlaylistResult(
    val videos: List<PlaylistVideo>,
    val nextPageToken: String?
)
