package io.github.degipe.youtubewhitelist.feature.kid.ui.xtream

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.common.model.XtreamWhitelistIds
import io.github.degipe.youtubewhitelist.core.data.repository.WatchHistoryRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerManager
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerStatus
import io.github.degipe.youtubewhitelist.core.data.timelimit.TimeLimitChecker
import io.github.degipe.youtubewhitelist.core.xtream.XtreamApiService
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentials
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import io.github.degipe.youtubewhitelist.core.xtream.XtreamEpisode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class XtreamPlayerUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val streamUrl: String? = null,
    val episodeId: String = "",
    val title: String = "",
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val remainingTimeFormatted: String? = null,
    val isTimeLimitReached: Boolean = false,
    val isSleepTimerExpired: Boolean = false
)

@HiltViewModel(assistedFactory = XtreamPlayerViewModel.Factory::class)
class XtreamPlayerViewModel @AssistedInject constructor(
    private val store: XtreamCredentialsStore,
    private val api: XtreamApiService,
    private val whitelistRepository: WhitelistRepository,
    private val watchHistoryRepository: WatchHistoryRepository,
    private val timeLimitChecker: TimeLimitChecker,
    private val sleepTimerManager: SleepTimerManager,
    @Assisted("profileId") private val profileId: String,
    @Assisted("whitelistId") private val whitelistId: String,
    @Assisted("episodeId") private val initialEpisodeId: String
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("profileId") profileId: String,
            @Assisted("whitelistId") whitelistId: String,
            @Assisted("episodeId") episodeId: String
        ): XtreamPlayerViewModel
    }

    private val _uiState = MutableStateFlow(XtreamPlayerUiState())
    val uiState: StateFlow<XtreamPlayerUiState> = _uiState.asStateFlow()

    private var creds: XtreamCredentials? = null
    private var seriesTitle: String = ""
    private var episodes: List<XtreamEpisode> = emptyList()
    private var index: Int = -1

    init {
        load()
        observeTimeLimit()
        observeSleepTimer()
    }

    fun playNext() = moveTo(index + 1)

    fun playPrevious() = moveTo(index - 1)

    /** Called when playback of the current episode finishes: records it and moves on if there is a next one. */
    fun onEpisodeEnded(watchedSeconds: Int) {
        val hadNext = index in 0 until episodes.lastIndex
        record(watchedSeconds)
        if (hadNext) moveTo(index + 1)
    }

    /** Called when the player is stopped or closed mid-episode. */
    fun recordProgress(watchedSeconds: Int) = record(watchedSeconds)

    private fun record(watchedSeconds: Int) {
        val episode = episodes.getOrNull(index) ?: return
        if (watchedSeconds <= 0) return
        val title = displayTitle(episode)
        viewModelScope.launch {
            watchHistoryRepository.recordWatch(
                profileId = profileId,
                videoId = "xtream:episode:${episode.id}",
                videoTitle = title,
                watchedSeconds = watchedSeconds
            )
        }
    }

    private fun load() {
        viewModelScope.launch {
            val c = store.credentials.value
            if (c == null) {
                fail("Series source is not connected")
                return@launch
            }
            creds = c
            // Only episodes of a series a parent whitelisted for this profile can be played.
            val seriesId = XtreamWhitelistIds.seriesIdOrNull(whitelistId)
            if (seriesId == null || !whitelistRepository.isAlreadyWhitelisted(profileId, whitelistId)) {
                fail("This series is not available")
                return@launch
            }
            try {
                val detail = api.getSeriesInfo(c, seriesId)
                seriesTitle = detail.title
                episodes = detail.seasons.flatMap { it.episodes }
                index = episodes.indexOfFirst { it.id == initialEpisodeId }
                if (index < 0) {
                    fail("Episode not found")
                    return@launch
                }
                publishCurrent()
            } catch (e: IOException) {
                fail(e.message ?: "Network error")
            }
        }
    }

    private fun moveTo(newIndex: Int) {
        if (newIndex !in episodes.indices || newIndex == index) return
        index = newIndex
        publishCurrent()
    }

    private fun publishCurrent() {
        val c = creds ?: return
        val episode = episodes[index]
        _uiState.update {
            it.copy(
                isLoading = false,
                error = null,
                streamUrl = c.episodeUrl(episode.id, episode.container),
                episodeId = episode.id,
                title = displayTitle(episode),
                hasNext = index < episodes.lastIndex,
                hasPrevious = index > 0
            )
        }
    }

    private fun displayTitle(episode: XtreamEpisode): String =
        listOf(seriesTitle, episode.title).filter { it.isNotBlank() }.joinToString(" - ")

    private fun fail(message: String) =
        _uiState.update { it.copy(isLoading = false, error = message, streamUrl = null) }

    private fun observeTimeLimit() {
        viewModelScope.launch {
            timeLimitChecker.getTimeLimitStatus(profileId).collect { status ->
                _uiState.update {
                    it.copy(
                        remainingTimeFormatted = status.remainingSeconds?.let(::formatRemaining),
                        isTimeLimitReached = status.isLimitReached
                    )
                }
            }
        }
    }

    private fun observeSleepTimer() {
        viewModelScope.launch {
            sleepTimerManager.state.collect { s ->
                _uiState.update {
                    it.copy(isSleepTimerExpired = s.status == SleepTimerStatus.EXPIRED && s.profileId == profileId)
                }
            }
        }
    }

    private fun formatRemaining(seconds: Int): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }
}
