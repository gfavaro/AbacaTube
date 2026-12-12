package io.github.degipe.youtubewhitelist.feature.kid.ui.curated

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.common.result.AppResult
import io.github.degipe.youtubewhitelist.core.data.model.PlaylistVideo
import io.github.degipe.youtubewhitelist.core.data.repository.ChannelVideoCacheRepository
import io.github.degipe.youtubewhitelist.core.data.repository.YouTubeApiRepository
import io.github.degipe.youtubewhitelist.feature.kid.ui.home.groupBySeries
import io.github.degipe.youtubewhitelist.feature.kid.ui.home.toWhitelistItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class CuratedShowUiState(
    val videos: List<PlaylistVideo> = emptyList(),
    val isLoading: Boolean = true
)

/**
 * Episodes of one show inside a Pi-synced curated playlist (e.g. all Meena).
 * Grouping is recomputed with the same rules as the home screen so the card the
 * kid tapped always matches the episodes shown here.
 */
@HiltViewModel(assistedFactory = CuratedShowViewModel.Factory::class)
class CuratedShowViewModel @AssistedInject constructor(
    private val channelVideoCacheRepository: ChannelVideoCacheRepository,
    private val youTubeApiRepository: YouTubeApiRepository,
    @Assisted("profileId") private val profileId: String,
    @Assisted("playlistId") private val playlistId: String,
    @Assisted("playlistTitle") private val playlistTitle: String,
    @Assisted("groupKey") private val groupKey: String
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("profileId") profileId: String,
            @Assisted("playlistId") playlistId: String,
            @Assisted("playlistTitle") playlistTitle: String,
            @Assisted("groupKey") groupKey: String
        ): CuratedShowViewModel
    }

    private val _uiState = MutableStateFlow(CuratedShowUiState())
    val uiState: StateFlow<CuratedShowUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val cached = channelVideoCacheRepository.getVideos(playlistId).first()
            val items = cached.map { it.toWhitelistItem(playlistId, profileId) }
            val group = items.groupBySeries(playlistTitle).firstOrNull { it.key == groupKey }
            val videos = if (group == null) {
                cached
            } else {
                val ids = group.videos.map { it.youtubeId }.toSet()
                cached.filter { it.videoId in ids }
            }
            _uiState.value = CuratedShowUiState(videos = videos, isLoading = false)

            // Resolve missing titles in the background and persist them, like the
            // playlist page does (sync preserves them from then on).
            val semaphore = Semaphore(8)
            videos.filter { it.title == it.videoId }.map { video ->
                async {
                    try {
                        semaphore.withPermit {
                            val result = youTubeApiRepository.getVideoById(video.videoId)
                            if (result is AppResult.Success) {
                                val resolved = video.copy(
                                    title = result.data.title,
                                    thumbnailUrl = result.data.thumbnailUrl,
                                    channelTitle = result.data.channelTitle
                                )
                                channelVideoCacheRepository.cacheVideos(playlistId, listOf(resolved))
                                _uiState.update { state ->
                                    state.copy(videos = state.videos.map {
                                        if (it.videoId == resolved.videoId) resolved else it
                                    })
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Best effort: title stays the video id until resolved elsewhere.
                    }
                }
            }.forEach { it.await() }
        }
    }
}
