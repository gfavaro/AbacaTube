package io.github.degipe.youtubewhitelist.feature.kid.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.common.result.AppResult
import io.github.degipe.youtubewhitelist.core.data.model.PlaylistVideo
import io.github.degipe.youtubewhitelist.core.data.repository.YouTubeApiRepository
import io.github.degipe.youtubewhitelist.core.data.repository.ChannelVideoCacheRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WatchHistoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.update

data class PlaylistDetailUiState(
    val videos: List<PlaylistVideo> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val watchedVideoIds: Set<String> = emptySet()
)

@HiltViewModel(assistedFactory = PlaylistDetailViewModel.Factory::class)
class PlaylistDetailViewModel @AssistedInject constructor(
    private val youTubeApiRepository: YouTubeApiRepository,
    private val channelVideoCacheRepository: ChannelVideoCacheRepository,
    private val watchHistoryRepository: WatchHistoryRepository,
    @Assisted("profileId") private val profileId: String,
    @Assisted("playlistId") private val playlistId: String
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("profileId") profileId: String,
            @Assisted("playlistId") playlistId: String
        ): PlaylistDetailViewModel
    }

    private val _uiState = MutableStateFlow(PlaylistDetailUiState())
    val uiState: StateFlow<PlaylistDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            watchHistoryRepository.getWatchedVideoIds(profileId).collect { watched ->
                _uiState.update { it.copy(watchedVideoIds = watched) }
            }
        }
        loadPlaylistItems()
    }

    fun retry() {
        loadPlaylistItems()
    }

    private fun loadPlaylistItems() {
        val watched = _uiState.value.watchedVideoIds
        _uiState.value = PlaylistDetailUiState(isLoading = true, watchedVideoIds = watched)
        viewModelScope.launch {
            if (playlistId.startsWith("curated:$profileId:")) {
                val cached = channelVideoCacheRepository.getVideos(playlistId).first()
                _uiState.value = PlaylistDetailUiState(
                    videos = cached,
                    isLoading = false,
                    watchedVideoIds = _uiState.value.watchedVideoIds
                )
                val semaphore = Semaphore(8)
                cached.map { video -> async {
                    if (video.title != video.videoId) return@async
                    semaphore.withPermit {
                        val result = youTubeApiRepository.getVideoById(video.videoId)
                        if (result is AppResult.Success) {
                            val resolved = video.copy(title = result.data.title,
                                thumbnailUrl = result.data.thumbnailUrl, channelTitle = result.data.channelTitle)
                            // Persist so the kid home screen shows real titles too.
                            channelVideoCacheRepository.cacheVideos(playlistId, listOf(resolved))
                            _uiState.update { state -> state.copy(videos = state.videos.map {
                                if (it.videoId == resolved.videoId) resolved else it
                            }) }
                        }
                    }
                } }.forEach { it.await() }
                return@launch
            }
            when (val result = youTubeApiRepository.getPlaylistItems(playlistId)) {
                is AppResult.Success -> {
                    _uiState.value = PlaylistDetailUiState(
                        videos = result.data.sortedBy { it.position },
                        isLoading = false,
                        watchedVideoIds = _uiState.value.watchedVideoIds
                    )
                }
                is AppResult.Error -> {
                    _uiState.value = PlaylistDetailUiState(
                        isLoading = false,
                        errorMessage = result.message,
                        watchedVideoIds = _uiState.value.watchedVideoIds
                    )
                }
            }
        }
    }
}
