package io.github.degipe.youtubewhitelist.feature.kid.ui.home

import com.google.common.truth.Truth.assertThat
import io.github.degipe.youtubewhitelist.core.common.model.WhitelistItemType
import io.github.degipe.youtubewhitelist.core.data.model.KidProfile
import io.github.degipe.youtubewhitelist.core.data.model.PlaylistVideo
import io.github.degipe.youtubewhitelist.core.data.model.WhitelistItem
import io.github.degipe.youtubewhitelist.core.data.model.YouTubeMetadata
import io.github.degipe.youtubewhitelist.core.common.result.AppResult
import io.github.degipe.youtubewhitelist.core.data.model.WatchHistory
import io.github.degipe.youtubewhitelist.core.data.repository.ChannelVideoCacheRepository
import io.github.degipe.youtubewhitelist.core.data.repository.KidProfileRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WatchHistoryRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.data.repository.YouTubeApiRepository
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerManager
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerState
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerStatus
import io.github.degipe.youtubewhitelist.core.data.timelimit.TimeLimitChecker
import io.github.degipe.youtubewhitelist.core.data.timelimit.TimeLimitStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KidHomeViewModelTest {

    private lateinit var whitelistRepository: WhitelistRepository
    private lateinit var kidProfileRepository: KidProfileRepository
    private lateinit var timeLimitChecker: TimeLimitChecker
    private lateinit var sleepTimerManager: SleepTimerManager
    private lateinit var channelVideoCacheRepository: ChannelVideoCacheRepository
    private lateinit var youTubeApiRepository: YouTubeApiRepository
    private lateinit var watchHistoryRepository: WatchHistoryRepository
    private var watchedIds: Set<String> = emptySet()
    private var recentHistory: List<WatchHistory> = emptyList()
    private val sleepTimerStateFlow = MutableStateFlow(SleepTimerState())
    private val testDispatcher = StandardTestDispatcher()

    private val noLimitStatus = TimeLimitStatus(
        dailyLimitMinutes = null,
        watchedTodaySeconds = 0,
        remainingSeconds = null,
        isLimitReached = false
    )

    private val testChannel = WhitelistItem(
        id = "wl-1", kidProfileId = "profile-1",
        type = WhitelistItemType.CHANNEL, youtubeId = "UC123",
        title = "Fun Channel", thumbnailUrl = "https://img/ch1.jpg",
        channelTitle = null, addedAt = 1000L
    )

    private val testVideo = WhitelistItem(
        id = "wl-2", kidProfileId = "profile-1",
        type = WhitelistItemType.VIDEO, youtubeId = "vid123",
        title = "Cool Video", thumbnailUrl = "https://img/vid1.jpg",
        channelTitle = "Fun Channel", addedAt = 2000L
    )

    private val testPlaylist = WhitelistItem(
        id = "wl-3", kidProfileId = "profile-1",
        type = WhitelistItemType.PLAYLIST, youtubeId = "PL123",
        title = "My Playlist", thumbnailUrl = "https://img/pl1.jpg",
        channelTitle = "Fun Channel", addedAt = 3000L
    )

    private val testProfile = KidProfile(
        id = "profile-1", parentAccountId = "account-1",
        name = "Bence", avatarUrl = null,
        dailyLimitMinutes = null, sleepPlaylistId = null,
        createdAt = 1000L
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        whitelistRepository = mockk()
        kidProfileRepository = mockk()
        timeLimitChecker = mockk()
        sleepTimerManager = mockk()
        channelVideoCacheRepository = mockk()
        youTubeApiRepository = mockk()
        watchHistoryRepository = mockk()
        watchedIds = emptySet()
        recentHistory = emptyList()
        every { watchHistoryRepository.getWatchedVideoIds(any()) } answers { flowOf(watchedIds) }
        every { watchHistoryRepository.getRecentlyWatched(any(), any()) } answers { flowOf(recentHistory) }
        every { channelVideoCacheRepository.getVideos(any()) } returns flowOf(emptyList())
        coEvery { youTubeApiRepository.getVideoById(any()) } returns AppResult.Error("offline")
        every { sleepTimerManager.state } returns sleepTimerStateFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun setupDefaultTimeLimitChecker() {
        every { timeLimitChecker.getTimeLimitStatus("profile-1") } returns flowOf(noLimitStatus)
    }

    private var seriesItems: List<WhitelistItem> = emptyList()

    private fun createViewModel(profileId: String = "profile-1"): KidHomeViewModel {
        every { whitelistRepository.getXtreamSeriesByProfile(profileId) } returns flowOf(seriesItems)
        return KidHomeViewModel(
            whitelistRepository = whitelistRepository,
            kidProfileRepository = kidProfileRepository,
            timeLimitChecker = timeLimitChecker,
            sleepTimerManager = sleepTimerManager,
            channelVideoCacheRepository = channelVideoCacheRepository,
            youTubeApiRepository = youTubeApiRepository,
            watchHistoryRepository = watchHistoryRepository,
            ioDispatcher = testDispatcher,
            profileId = profileId
        )
    }

    @Test
    fun `initial state is loading`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()

        assertThat(viewModel.uiState.value.isLoading).isTrue()
    }

    @Test
    fun `loads profile name`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.profileName).isEqualTo("Bence")
    }

    @Test
    fun `loads channels`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(listOf(testChannel))
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.channels).hasSize(1)
        assertThat(viewModel.uiState.value.channels[0].title).isEqualTo("Fun Channel")
    }

    @Test
    fun `loads videos`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(listOf(testVideo))
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.recentVideos).hasSize(1)
        assertThat(viewModel.uiState.value.recentVideos[0].title).isEqualTo("Cool Video")
    }

    @Test
    fun `loads playlists`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(listOf(testPlaylist))
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.playlists).hasSize(1)
        assertThat(viewModel.uiState.value.playlists[0].title).isEqualTo("My Playlist")
    }

    @Test
    fun `empty state when no content`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isEmpty).isTrue()
        assertThat(viewModel.uiState.value.isLoading).isFalse()
    }

    @Test
    fun `not empty when has content`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(listOf(testChannel))
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isEmpty).isFalse()
    }

    @Test
    fun `combines all content types`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(listOf(testChannel))
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(listOf(testVideo))
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(listOf(testPlaylist))
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        with(viewModel.uiState.value) {
            assertThat(channels).hasSize(1)
            assertThat(recentVideos).hasSize(1)
            assertThat(playlists).hasSize(1)
            assertThat(isEmpty).isFalse()
            assertThat(isLoading).isFalse()
        }
    }

    @Test
    fun `reacts to channel flow updates`() = runTest(testDispatcher) {
        val channelsFlow = MutableStateFlow<List<WhitelistItem>>(emptyList())
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns channelsFlow
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.channels).isEmpty()

        channelsFlow.value = listOf(testChannel)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.channels).hasSize(1)
    }

    @Test
    fun `profile name defaults to empty when profile is null`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(null)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.profileName).isEmpty()
    }

    // === Time Limit Tests ===

    @Test
    fun `shows remaining time when limit set`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        every { timeLimitChecker.getTimeLimitStatus("profile-1") } returns flowOf(
            TimeLimitStatus(dailyLimitMinutes = 60, watchedTodaySeconds = 1800, remainingSeconds = 1800, isLimitReached = false)
        )

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.remainingTimeFormatted).isEqualTo("30m")
        assertThat(viewModel.uiState.value.isTimeLimitReached).isFalse()
    }

    @Test
    fun `shows time limit reached`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        every { timeLimitChecker.getTimeLimitStatus("profile-1") } returns flowOf(
            TimeLimitStatus(dailyLimitMinutes = 60, watchedTodaySeconds = 3600, remainingSeconds = 0, isLimitReached = true)
        )

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isTimeLimitReached).isTrue()
    }

    @Test
    fun `no limit shows no remaining time`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.remainingTimeFormatted).isNull()
        assertThat(viewModel.uiState.value.isTimeLimitReached).isFalse()
    }

    // === Time Format Edge Cases ===

    @Test
    fun `formats exactly 1 hour remaining`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        every { timeLimitChecker.getTimeLimitStatus("profile-1") } returns flowOf(
            TimeLimitStatus(dailyLimitMinutes = 120, watchedTodaySeconds = 3600, remainingSeconds = 3600, isLimitReached = false)
        )

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.remainingTimeFormatted).isEqualTo("1h 0m")
    }

    @Test
    fun `formats less than 1 minute remaining as 0m`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        every { timeLimitChecker.getTimeLimitStatus("profile-1") } returns flowOf(
            TimeLimitStatus(dailyLimitMinutes = 60, watchedTodaySeconds = 3570, remainingSeconds = 30, isLimitReached = false)
        )

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.remainingTimeFormatted).isEqualTo("0m")
    }

    // === Sleep Timer Tests ===

    @Test
    fun `sleep timer expired for this profile sets isSleepTimerExpired true`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        sleepTimerStateFlow.value = SleepTimerState(
            status = SleepTimerStatus.EXPIRED,
            profileId = "profile-1",
            remainingSeconds = 0
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isSleepTimerExpired).isTrue()
    }

    @Test
    fun `sleep timer running does not set isSleepTimerExpired`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        sleepTimerStateFlow.value = SleepTimerState(
            status = SleepTimerStatus.RUNNING,
            profileId = "profile-1",
            remainingSeconds = 600
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isSleepTimerExpired).isFalse()
    }

    @Test
    fun `sleep timer expired for different profile does not set isSleepTimerExpired`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        sleepTimerStateFlow.value = SleepTimerState(
            status = SleepTimerStatus.EXPIRED,
            profileId = "profile-OTHER",
            remainingSeconds = 0
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isSleepTimerExpired).isFalse()
    }

    @Test
    fun `sleep timer IDLE does not set isSleepTimerExpired`() = runTest(testDispatcher) {
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isSleepTimerExpired).isFalse()
    }

    @Test
    fun `reactive update from content to empty`() = runTest(testDispatcher) {
        val channelsFlow = MutableStateFlow(listOf(testChannel))
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns channelsFlow
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isEmpty).isFalse()

        channelsFlow.value = emptyList()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isEmpty).isTrue()
    }

    @Test
    fun `curated playlist videos are exposed as home sections`() = runTest(testDispatcher) {
        val curatedPlaylist = WhitelistItem(
            id = "wl-cur", kidProfileId = "profile-1", type = WhitelistItemType.PLAYLIST,
            youtubeId = "curated:profile-1:retro-kids", title = "Retro Kids",
            thumbnailUrl = "https://img/pl.jpg", channelTitle = null, addedAt = 5000L
        )
        every { channelVideoCacheRepository.getVideos("curated:profile-1:retro-kids") } returns flowOf(
            listOf(
                PlaylistVideo("vidA", "Episode A", "https://img/a.jpg", "Chan A", 0),
                PlaylistVideo("vidB", "Episode B", "https://img/b.jpg", "", 1)
            )
        )
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(listOf(curatedPlaylist))
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val sections = viewModel.uiState.value.curatedSections
        // Curated playlists are not duplicated in the regular Playlists row.
        assertThat(viewModel.uiState.value.playlists).isEmpty()
        assertThat(viewModel.uiState.value.isEmpty).isFalse()
        assertThat(sections).hasSize(1)
        assertThat(sections[0].title).isEqualTo("Retro Kids")
        assertThat(sections[0].videos.map { it.youtubeId }).containsExactly("vidA", "vidB").inOrder()
        assertThat(sections[0].videos[0].title).isEqualTo("Episode A")
        assertThat(sections[0].videos[1].channelTitle).isNull()
        // Two one-off titles land in the trailing mixed group.
        assertThat(sections[0].groups).hasSize(1)
        assertThat(sections[0].groups[0].title).isEqualTo(MIXED_GROUP_TITLE)
        assertThat(sections[0].groups[0].videos.map { it.youtubeId }).containsExactly("vidA", "vidB").inOrder()
    }

    @Test
    fun `curated videos are grouped by show with at least three episodes`() = runTest(testDispatcher) {
        val curatedPlaylist = WhitelistItem(
            id = "wl-cur", kidProfileId = "profile-1", type = WhitelistItemType.PLAYLIST,
            youtubeId = "curated:profile-1:retro-kids", title = "Retro Kids",
            thumbnailUrl = "https://img/pl.jpg", channelTitle = null, addedAt = 5000L
        )
        fun ep(id: String, title: String, pos: Int) =
            PlaylistVideo(id, title, "https://img/$id.jpg", "Desenhos Culturais", pos)
        every { channelVideoCacheRepository.getVideos("curated:profile-1:retro-kids") } returns flowOf(
            listOf(
                ep("m1", "Meena - Contando galinhas (Dublado) [1ª Temp. | Ep. 1]", 0),
                ep("m2", "MEENA - Quem tem medo do valentão! (1992)", 1),
                ep("m3", "Meena - Dividindo a manga (Dublado) [1ª Temp. | Ep. 2]", 2),
                ep("x1", "X-Tudo | TV Rá-Tim-Bum | 02", 3)
            )
        )
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(listOf(curatedPlaylist))
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val groups = viewModel.uiState.value.curatedSections[0].groups
        assertThat(groups).hasSize(2)
        assertThat(groups[0].title).isEqualTo("Meena")
        assertThat(groups[0].videos.map { it.youtubeId }).containsExactly("m1", "m2", "m3").inOrder()
        assertThat(groups[1].title).isEqualTo(MIXED_GROUP_TITLE)
        assertThat(groups[1].videos.map { it.youtubeId }).containsExactly("x1")
    }

    @Test
    fun `continue watching comes from recent watched history`() = runTest(testDispatcher) {
        watchedIds = setOf("vidA")
        recentHistory = listOf(
            WatchHistory("h1", "profile-1", "vidA", "Episode A", 120, 9000L),
            WatchHistory("h2", "profile-1", "vidB", "Tapped Only", 3, 8000L)
        )
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.watchedVideoIds).containsExactly("vidA")
        assertThat(state.continueWatching.map { it.youtubeId }).containsExactly("vidA")
        assertThat(state.continueWatching[0].thumbnailUrl)
            .isEqualTo("https://i.ytimg.com/vi/vidA/hqdefault.jpg")
        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun `series are exposed and make the home non empty`() = runTest(testDispatcher) {
        seriesItems = listOf(
            WhitelistItem(
                id = "wl-9", kidProfileId = "profile-1", type = WhitelistItemType.XTREAM_SERIES,
                youtubeId = "xtream:series:9", title = "Bluey", thumbnailUrl = "http://c",
                channelTitle = null, addedAt = 4000L
            )
        )
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(emptyList())
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.series.map { it.title }).containsExactly("Bluey")
        assertThat(viewModel.uiState.value.isEmpty).isFalse()
    }

    @Test
    fun `resolved curated titles are cached in a single batch`() = runTest(testDispatcher) {
        val curatedPlaylist = WhitelistItem(
            id = "wl-cur", kidProfileId = "profile-1", type = WhitelistItemType.PLAYLIST,
            youtubeId = "curated:profile-1:retro-kids", title = "Retro Kids",
            thumbnailUrl = "https://img/pl.jpg", channelTitle = null, addedAt = 5000L
        )
        every { channelVideoCacheRepository.getVideos("curated:profile-1:retro-kids") } returns flowOf(
            listOf(
                PlaylistVideo("batchVidA", "batchVidA", "https://img/a.jpg", "", 0),
                PlaylistVideo("batchVidB", "batchVidB", "https://img/b.jpg", "", 1)
            )
        )
        coEvery { youTubeApiRepository.getVideoById("batchVidA") } returns AppResult.Success(
            YouTubeMetadata.Video("batchVidA", "Episode A", "https://img/a2.jpg", "UCa", "Chan A", "", null)
        )
        coEvery { youTubeApiRepository.getVideoById("batchVidB") } returns AppResult.Success(
            YouTubeMetadata.Video("batchVidB", "Episode B", "https://img/b2.jpg", "UCb", "Chan B", "", null)
        )
        coEvery { channelVideoCacheRepository.cacheVideos(any(), any()) } returns Unit
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(listOf(curatedPlaylist))
        setupDefaultTimeLimitChecker()

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // One cache write for the whole batch, not one regrouping trigger per title.
        coVerify(exactly = 1) {
            channelVideoCacheRepository.cacheVideos(
                eq("curated:profile-1:retro-kids"),
                match { videos ->
                    videos.map { it.videoId } == listOf("batchVidA", "batchVidB") &&
                        videos.map { it.title } == listOf("Episode A", "Episode B")
                }
            )
        }
        assertThat(viewModel.uiState.value.curatedSections).hasSize(1)
    }

    @Test
    fun `a title that fails to resolve is not retried on the next home view model`() = runTest(testDispatcher) {
        val curatedPlaylist = WhitelistItem(
            id = "wl-cur", kidProfileId = "profile-1", type = WhitelistItemType.PLAYLIST,
            youtubeId = "curated:profile-1:retro-kids", title = "Retro Kids",
            thumbnailUrl = "https://img/pl.jpg", channelTitle = null, addedAt = 5000L
        )
        every { channelVideoCacheRepository.getVideos("curated:profile-1:retro-kids") } returns flowOf(
            listOf(PlaylistVideo("retryVid1", "retryVid1", "https://img/r.jpg", "", 0))
        )
        every { kidProfileRepository.getProfileById("profile-1") } returns flowOf(testProfile)
        every { whitelistRepository.getChannelsByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getVideosByProfile("profile-1") } returns flowOf(emptyList())
        every { whitelistRepository.getPlaylistsByProfile("profile-1") } returns flowOf(listOf(curatedPlaylist))
        setupDefaultTimeLimitChecker()

        // getVideoById fails for every id in this test class (see setUp).
        createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        coVerify(exactly = 1) { youTubeApiRepository.getVideoById("retryVid1") }

        createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // Still one lookup in total: the failure is remembered for a while.
        coVerify(exactly = 1) { youTubeApiRepository.getVideoById("retryVid1") }
    }
}
