package io.github.degipe.youtubewhitelist.feature.kid.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.common.model.WhitelistItemType
import io.github.degipe.youtubewhitelist.core.data.model.PlaylistVideo
import io.github.degipe.youtubewhitelist.core.data.model.WhitelistItem
import io.github.degipe.youtubewhitelist.core.data.repository.ChannelVideoCacheRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WatchHistoryRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerManager
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerStatus
import io.github.degipe.youtubewhitelist.core.data.timelimit.TimeLimitChecker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.os.SystemClock
import java.util.UUID

data class VideoPlayerUiState(
    val videoId: String = "",
    val videoTitle: String = "",
    val youtubeId: String = "",
    val siblingVideos: List<WhitelistItem> = emptyList(),
    val currentIndex: Int = -1,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val remainingTimeFormatted: String? = null,
    val isTimeLimitReached: Boolean = false,
    val isSleepTimerExpired: Boolean = false,
    /** The last video in the queue has ended: the screen goes back instead of showing suggestions. */
    val queueFinished: Boolean = false,
    /** When false, playback stops at the end of a video instead of auto-advancing. */
    val autoplayEnabled: Boolean = true,
    /** Video up next during the autoplay countdown; null when nothing is pending. */
    val nextUp: WhitelistItem? = null
)

@HiltViewModel(assistedFactory = VideoPlayerViewModel.Factory::class)
class VideoPlayerViewModel @AssistedInject constructor(
    private val whitelistRepository: WhitelistRepository,
    private val watchHistoryRepository: WatchHistoryRepository,
    private val timeLimitChecker: TimeLimitChecker,
    private val sleepTimerManager: SleepTimerManager,
    private val channelVideoCacheRepository: ChannelVideoCacheRepository,
    private val playbackPreferences: KidPlaybackPreferences,
    @Assisted("profileId") private val profileId: String,
    @Assisted("videoId") private val videoId: String,
    @Assisted("videoTitle") private val initialVideoTitle: String,
    @Assisted("channelTitle") private val channelTitle: String?,
    @Assisted("channelId") private val channelId: String?,
    @Assisted("queueVideoIds") private val queueVideoIds: List<String> = emptyList()
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("profileId") profileId: String,
            @Assisted("videoId") videoId: String,
            @Assisted("videoTitle") videoTitle: String,
            @Assisted("channelTitle") channelTitle: String?,
            @Assisted("channelId") channelId: String?,
            @Assisted("queueVideoIds") queueVideoIds: List<String>
        ): VideoPlayerViewModel
    }

    private val _uiState = MutableStateFlow(VideoPlayerUiState(videoId = videoId))
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    private var siblingsJob: Job? = null
    private var playbackJob: Job? = null
    private var nextUpJob: Job? = null
    private var playbackStartedAt: Long? = null
    private var playbackSessionId = UUID.randomUUID().toString()

    init {
        loadVideo()
        loadSiblings()
        observeTimeLimit()
        observeSleepTimer()
        observeAutoplayPreference()
    }

    private fun observeAutoplayPreference() {
        viewModelScope.launch {
            playbackPreferences.autoplayNext.collect { enabled ->
                _uiState.value = _uiState.value.copy(autoplayEnabled = enabled)
            }
        }
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        playbackPreferences.setAutoplayNext(enabled)
        if (!enabled) {
            nextUpJob?.cancel()
            nextUpJob = null
        }
        _uiState.value = _uiState.value.copy(
            autoplayEnabled = enabled,
            nextUp = if (enabled) _uiState.value.nextUp else null
        )
    }

    /** Shows the next-up card for a few seconds, then advances (autoplay on). */
    private fun scheduleNextUp() {
        val state = _uiState.value
        val next = state.siblingVideos.getOrNull(state.currentIndex + 1) ?: return
        nextUpJob?.cancel()
        _uiState.value = state.copy(nextUp = next)
        nextUpJob = viewModelScope.launch {
            delay(NEXT_UP_DELAY_MS)
            confirmNextUp()
        }
    }

    fun confirmNextUp() {
        nextUpJob?.cancel()
        nextUpJob = null
        val state = _uiState.value
        if (state.nextUp != null && state.hasNext) {
            navigateToIndex(state.currentIndex + 1)
        }
    }

    fun cancelNextUp() {
        nextUpJob?.cancel()
        nextUpJob = null
        _uiState.value = _uiState.value.copy(nextUp = null, queueFinished = true)
    }

    private fun loadVideo() {
        _uiState.value = _uiState.value.copy(
            videoTitle = initialVideoTitle,
            youtubeId = videoId,
            isLoading = false
        )
    }

    private fun loadSiblings() {
        // Queue: the channel's feed when playing from a channel (newest first), otherwise the
        // allowlisted videos from the same channel title.
        val queue: Flow<List<WhitelistItem>> = when {
            // Explicit queue (e.g. one show's episodes in display/shuffle order):
            // next/previous and autoplay follow exactly this order.
            channelId != null && queueVideoIds.isNotEmpty() ->
                channelVideoCacheRepository.getVideos(channelId).map { videos ->
                    val byId = videos.associateBy { it.videoId }
                    queueVideoIds.mapNotNull { byId[it] }.map { it.toQueueItem() }
                }
            channelId != null -> channelVideoCacheRepository.getVideos(channelId)
                .map { videos -> videos.map { it.toQueueItem() } }
            channelTitle != null -> whitelistRepository.getVideosByChannelTitle(profileId, channelTitle)
            else -> return
        }

        siblingsJob?.cancel()
        siblingsJob = viewModelScope.launch {
            queue.collect { siblings ->
                    val currentIdx = siblings.indexOfFirst { it.youtubeId == _uiState.value.youtubeId }
                    _uiState.value = _uiState.value.copy(
                        siblingVideos = siblings,
                        currentIndex = currentIdx,
                        hasNext = currentIdx >= 0 && currentIdx < siblings.size - 1,
                        hasPrevious = currentIdx > 0
                    )
                }
        }
    }

    private fun observeTimeLimit() {
        viewModelScope.launch {
            timeLimitChecker.getTimeLimitStatus(profileId).collect { status ->
                _uiState.value = _uiState.value.copy(
                    remainingTimeFormatted = status.remainingSeconds?.let { formatRemaining(it) },
                    isTimeLimitReached = status.isLimitReached
                )
            }
        }
    }

    private fun observeSleepTimer() {
        viewModelScope.launch {
            sleepTimerManager.state.collect { sleepState ->
                _uiState.value = _uiState.value.copy(
                    isSleepTimerExpired = sleepState.status == SleepTimerStatus.EXPIRED
                            && sleepState.profileId == profileId
                )
            }
        }
    }

    fun onVideoEnded(watchedSeconds: Int) {
        viewModelScope.launch {
            val state = _uiState.value
            watchHistoryRepository.recordWatch(
                profileId = profileId,
                videoId = state.youtubeId,
                videoTitle = state.videoTitle,
                watchedSeconds = watchedSeconds
            )

            if (state.hasNext && state.autoplayEnabled) {
                scheduleNextUp()
            } else {
                _uiState.value = _uiState.value.copy(queueFinished = true)
            }
        }
    }

    private fun PlaylistVideo.toQueueItem() = WhitelistItem(
        id = videoId,
        kidProfileId = profileId,
        type = WhitelistItemType.VIDEO,
        youtubeId = videoId,
        title = title,
        thumbnailUrl = thumbnailUrl,
        channelTitle = channelTitle,
        addedAt = 0L
    )

    fun playNext() {
        val state = _uiState.value
        if (state.hasNext) {
            navigateToIndex(state.currentIndex + 1)
        }
    }

    fun onPlaybackFinished() {
        onPlaybackStateChanged(false)
        val state = _uiState.value
        if (state.hasNext && state.autoplayEnabled) {
            scheduleNextUp()
        } else {
            _uiState.value = _uiState.value.copy(queueFinished = true)
        }
    }

    fun onPlaybackStateChanged(playing: Boolean) {
        if (playing && playbackStartedAt == null) {
            playbackStartedAt = SystemClock.elapsedRealtime()
            playbackJob = viewModelScope.launch {
                while (true) {
                    delay(5_000)
                    recordPlaybackChunk()
                }
            }
        } else if (!playing) {
            playbackJob?.cancel()
            playbackJob = null
            recordPlaybackChunk()
            playbackStartedAt = null
        }
    }

    private fun recordPlaybackChunk() {
        val start = playbackStartedAt ?: return
        val now = SystemClock.elapsedRealtime()
        val seconds = ((now - start) / 1_000).toInt()
        if (seconds <= 0) return
        playbackStartedAt = start + seconds * 1_000L
        val state = _uiState.value
        val sessionId = playbackSessionId
        viewModelScope.launch {
            watchHistoryRepository.recordPlaybackChunk(sessionId, profileId, state.youtubeId, state.videoTitle, seconds)
        }
    }

    fun playPrevious() {
        val state = _uiState.value
        if (state.hasPrevious) {
            navigateToIndex(state.currentIndex - 1)
        }
    }

    fun playVideoAt(index: Int) {
        navigateToIndex(index)
    }

    private fun navigateToIndex(index: Int) {
        val siblings = _uiState.value.siblingVideos
        if (index < 0 || index >= siblings.size) return

        nextUpJob?.cancel()
        nextUpJob = null
        onPlaybackStateChanged(false)
        playbackSessionId = UUID.randomUUID().toString()
        val nextItem = siblings[index]
        _uiState.value = _uiState.value.copy(
            videoId = nextItem.youtubeId,
            videoTitle = nextItem.title,
            youtubeId = nextItem.youtubeId,
            currentIndex = index,
            hasNext = index < siblings.size - 1,
            hasPrevious = index > 0,
            nextUp = null
        )
    }

    private companion object {
        const val NEXT_UP_DELAY_MS = 5_000L
    }

    private fun formatRemaining(seconds: Int): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }
}
