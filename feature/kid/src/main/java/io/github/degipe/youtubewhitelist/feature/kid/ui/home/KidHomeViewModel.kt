package io.github.degipe.youtubewhitelist.feature.kid.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.common.di.IoDispatcher
import io.github.degipe.youtubewhitelist.core.common.model.WhitelistItemType
import io.github.degipe.youtubewhitelist.core.common.result.AppResult
import io.github.degipe.youtubewhitelist.core.data.model.PlaylistVideo
import io.github.degipe.youtubewhitelist.core.data.model.WhitelistItem
import io.github.degipe.youtubewhitelist.core.data.repository.ChannelVideoCacheRepository
import io.github.degipe.youtubewhitelist.core.data.repository.KidProfileRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WatchHistoryRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.data.repository.YouTubeApiRepository
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerManager
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerStatus
import io.github.degipe.youtubewhitelist.core.data.timelimit.TimeLimitChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** One curated (Pi-synced) playlist, surfaced directly on the home screen. */
data class CuratedPlaylistSection(
    val playlistId: String,
    val title: String,
    val videos: List<WhitelistItem>,
    val groups: List<CuratedGroup> = emptyList()
)

/** Videos of one show inside a curated playlist (e.g. all the Meena episodes). */
data class CuratedGroup(
    val key: String,
    val title: String,
    val videos: List<WhitelistItem>
)

const val CURATED_MIXED_KEY = "mixed"

/** Maps a cached playlist video to the synthetic whitelist item used on kid home. */
internal fun PlaylistVideo.toWhitelistItem(playlistId: String, profileId: String) = WhitelistItem(
    id = "$playlistId:$videoId",
    kidProfileId = profileId,
    type = WhitelistItemType.VIDEO,
    youtubeId = videoId,
    title = title,
    thumbnailUrl = thumbnailUrl,
    channelTitle = channelTitle.takeIf { it.isNotBlank() },
    addedAt = 0L
)

/** Patterns compiled once: grouping runs over the whole curated playlist on every emission. */
private val BRACKET_PREFIX_REGEX = Regex("^\\[[^\\]]+]\\s*")
private val COMBINING_MARKS_REGEX = Regex("[\\p{Mn}+]")
private val NON_ALPHANUMERIC_REGEX = Regex("[^a-z0-9]+")
private val SERIES_TITLE_DELIMITERS = listOf(" - ", " | ", " – ", ": ")

/**
 * Groups curated videos by show, derived from the title prefix before the first
 * " - " / " | " / ": " separator ("Meena - Contando galinhas..." -> "Meena").
 * Shows with at least [MIN_GROUPED] videos get their own row (in first-appearance
 * order); everything else keeps playlist order in a trailing mixed row.
 */
internal fun List<WhitelistItem>.groupBySeries(playlistTitle: String): List<CuratedGroup> {
    fun seriesLabel(video: WhitelistItem): String {
        if (video.title == video.youtubeId) {
            return video.channelTitle?.takeIf { it.isNotBlank() } ?: playlistTitle
        }
        val stripped = video.title.trim().replace(BRACKET_PREFIX_REGEX, "")
        val delimiterIndex = SERIES_TITLE_DELIMITERS
            .map { stripped.indexOf(it) }
            .filter { it > 1 }
            .minOrNull()
        return if (delimiterIndex != null) stripped.substring(0, delimiterIndex).trim() else stripped
    }

    fun normalizeKey(label: String): String =
        java.text.Normalizer.normalize(label, java.text.Normalizer.Form.NFD)
            .replace(COMBINING_MARKS_REGEX, "")
            .lowercase()
            .replace(NON_ALPHANUMERIC_REGEX, " ")
            .trim()

    val byKey = groupBy { video ->
        val label = seriesLabel(video)
        // Unresolved titles (title == videoId) and one-off titles stay unique so
        // they fall into the mixed row instead of forming accidental groups.
        if (video.title == video.youtubeId && video.channelTitle.isNullOrBlank()) {
            "id:${video.youtubeId}"
        } else {
            normalizeKey(label)
        }
    }
    val groupedKeys = byKey.filterValues { it.size >= MIN_GROUPED_BY_SERIES }.keys
    val groups = byKey.entries
        .filter { it.key in groupedKeys }
        .map { (key, videos) -> CuratedGroup(key, seriesLabel(videos.first()), videos) }
    val groupedIds = groupedKeys.flatMap { byKey.getValue(it).map { v -> v.id } }.toSet()
    val mixed = filter { it.id !in groupedIds }
    return groups + if (mixed.isNotEmpty()) listOf(CuratedGroup(CURATED_MIXED_KEY, MIXED_GROUP_TITLE, mixed)) else emptyList()
}

const val MIN_GROUPED_BY_SERIES = 3
const val MIXED_GROUP_TITLE = "Mais vídeos"

data class KidHomeUiState(
    val profileName: String = "",
    val channels: List<WhitelistItem> = emptyList(),
    val recentVideos: List<WhitelistItem> = emptyList(),
    val playlists: List<WhitelistItem> = emptyList(),
    val curatedSections: List<CuratedPlaylistSection> = emptyList(),
    val series: List<WhitelistItem> = emptyList(),
    val continueWatching: List<WhitelistItem> = emptyList(),
    val watchedVideoIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false,
    val remainingTimeFormatted: String? = null,
    val isTimeLimitReached: Boolean = false,
    val isSleepTimerExpired: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = KidHomeViewModel.Factory::class)
class KidHomeViewModel @AssistedInject constructor(
    whitelistRepository: WhitelistRepository,
    kidProfileRepository: KidProfileRepository,
    timeLimitChecker: TimeLimitChecker,
    sleepTimerManager: SleepTimerManager,
    private val channelVideoCacheRepository: ChannelVideoCacheRepository,
    private val youTubeApiRepository: YouTubeApiRepository,
    private val watchHistoryRepository: WatchHistoryRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @Assisted private val profileId: String
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(profileId: String): KidHomeViewModel
    }

    private val playlistsAndSeries = combine(
        whitelistRepository.getPlaylistsByProfile(profileId),
        whitelistRepository.getXtreamSeriesByProfile(profileId)
    ) { playlists, series -> playlists to series }

    // Curated (Pi-synced) playlist videos live in the channel-video cache; surface
    // them directly on the home screen instead of behind the playlist page.
    private val curatedSections = playlistsAndSeries.flatMapLatest { (playlists, _) ->
        val curated = playlists.filter { it.youtubeId.startsWith("curated:") }
        if (curated.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(curated.map { channelVideoCacheRepository.getVideos(it.youtubeId) }) { lists ->
                curated.mapIndexed { index, playlist ->
                    val videos = lists[index].map { it.toWhitelistItem(playlist.youtubeId, profileId) }
                    CuratedPlaylistSection(
                        playlistId = playlist.youtubeId,
                        title = playlist.title,
                        videos = videos,
                        groups = videos.groupBySeries(playlist.title)
                    )
                }
            }
        }
    // Grouping hundreds of curated videos by show runs off the main thread.
    }.flowOn(ioDispatcher)

    val uiState: StateFlow<KidHomeUiState> = combine(
        kidProfileRepository.getProfileById(profileId),
        whitelistRepository.getChannelsByProfile(profileId),
        whitelistRepository.getVideosByProfile(profileId),
        combine(playlistsAndSeries, curatedSections) { (playlists, series), sections ->
            Triple(playlists, series, sections)
        },
        combine(
            combine(
                timeLimitChecker.getTimeLimitStatus(profileId),
                sleepTimerManager.state
            ) { timeLimit, sleepState -> timeLimit to sleepState },
            combine(
                watchHistoryRepository.getWatchedVideoIds(profileId),
                watchHistoryRepository.getRecentlyWatched(profileId)
            ) { ids, recent -> ids to recent }
        ) { status, watched -> Triple(status.first, status.second, watched) }
    ) { profile, channels, videos, (playlists, series, sections), (timeLimitStatus, sleepState, watchedPair) ->
        val (watchedIds, recent) = watchedPair
        val continueWatching = recent
            .filter { it.videoId in watchedIds }
            .map { entry ->
                WhitelistItem(
                    id = "continue:${entry.videoId}",
                    kidProfileId = profileId,
                    type = WhitelistItemType.VIDEO,
                    youtubeId = entry.videoId,
                    title = entry.videoTitle.ifBlank { entry.videoId },
                    thumbnailUrl = "https://i.ytimg.com/vi/${entry.videoId}/hqdefault.jpg",
                    channelTitle = null,
                    addedAt = entry.watchedAt
                )
            }
        KidHomeUiState(
            profileName = profile?.name ?: "",
            channels = channels,
            recentVideos = videos,
            // Curated playlists already appear as show cards on home — don't duplicate them here.
            playlists = playlists.filterNot { it.youtubeId.startsWith("curated:") },
            curatedSections = sections,
            series = series,
            continueWatching = continueWatching,
            watchedVideoIds = watchedIds,
            isLoading = false,
            isEmpty = channels.isEmpty() && videos.isEmpty() && playlists.isEmpty() && series.isEmpty() && sections.isEmpty() && continueWatching.isEmpty(),
            remainingTimeFormatted = timeLimitStatus.remainingSeconds?.let { formatRemaining(it) },
            isTimeLimitReached = timeLimitStatus.isLimitReached,
            isSleepTimerExpired = sleepState.status == SleepTimerStatus.EXPIRED
                    && sleepState.profileId == profileId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = KidHomeUiState()
    )

    init {
        enrichCuratedTitles()
    }

    /**
     * Curated videos arrive with title == videoId. Resolve real titles for the first
     * screenful in the background and persist them (sync preserves them from now on),
     * so the home row shows episode names instead of ids.
     */
    private fun enrichCuratedTitles() {
        viewModelScope.launch {
            val section = curatedSections.first().firstOrNull { it.videos.isNotEmpty() } ?: return@launch
            val pending = section.videos
                .mapIndexed { index, video -> index to video }
                .filter { (_, video) -> video.title == video.youtubeId && !recentlyFailedTitle(video.youtubeId) }
                .take(MAX_CURATED_ENRICH)
            if (pending.isEmpty()) return@launch
            val semaphore = Semaphore(8)
            val resolved = pending.map { (position, video) ->
                async {
                    try {
                        semaphore.withPermit {
                            when (val result = youTubeApiRepository.getVideoById(video.youtubeId)) {
                                is AppResult.Success -> {
                                    clearFailedTitle(video.youtubeId)
                                    PlaylistVideo(
                                        videoId = video.youtubeId,
                                        title = result.data.title,
                                        thumbnailUrl = result.data.thumbnailUrl,
                                        channelTitle = result.data.channelTitle,
                                        position = position
                                    )
                                }
                                is AppResult.Error -> {
                                    recordFailedTitle(video.youtubeId)
                                    null
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        recordFailedTitle(video.youtubeId)
                        null
                    }
                }
            }.awaitAll().filterNotNull()
            if (resolved.isEmpty()) return@launch
            try {
                // One write for the whole batch, instead of one Room emission (and regrouping
                // of the whole playlist) per resolved title.
                channelVideoCacheRepository.cacheVideos(section.playlistId, resolved)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best effort: titles stay as ids until resolved elsewhere.
            }
        }
    }

    private fun formatRemaining(seconds: Int): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    private companion object {
        const val MAX_CURATED_ENRICH = 48

        /** How long a failed title lookup is remembered before it may be tried again. */
        const val FAILED_TITLE_RETRY_AFTER_MS = 24 * 60 * 60 * 1000L

        /** Last failed lookup per video id, shared across ViewModel instances in this process. */
        val failedTitleAttempts = mutableMapOf<String, Long>()

        fun recentlyFailedTitle(videoId: String): Boolean {
            val cutoff = System.currentTimeMillis() - FAILED_TITLE_RETRY_AFTER_MS
            synchronized(failedTitleAttempts) {
                failedTitleAttempts.filterValues { it < cutoff }.keys
                    .forEach { failedTitleAttempts.remove(it) }
                return failedTitleAttempts.containsKey(videoId)
            }
        }

        fun recordFailedTitle(videoId: String) {
            synchronized(failedTitleAttempts) {
                failedTitleAttempts[videoId] = System.currentTimeMillis()
            }
        }

        fun clearFailedTitle(videoId: String) {
            synchronized(failedTitleAttempts) {
                failedTitleAttempts.remove(videoId)
            }
        }
    }
}
