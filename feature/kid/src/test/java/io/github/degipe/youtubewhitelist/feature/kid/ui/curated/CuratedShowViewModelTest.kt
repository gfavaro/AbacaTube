package io.github.degipe.youtubewhitelist.feature.kid.ui.curated

import com.google.common.truth.Truth.assertThat
import io.github.degipe.youtubewhitelist.core.common.result.AppResult
import io.github.degipe.youtubewhitelist.core.data.model.PlaylistVideo
import io.github.degipe.youtubewhitelist.core.data.repository.ChannelVideoCacheRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WatchHistoryRepository
import io.github.degipe.youtubewhitelist.core.data.repository.YouTubeApiRepository
import io.github.degipe.youtubewhitelist.feature.kid.ui.player.KidPlaybackPreferences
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
class CuratedShowViewModelTest {

    private lateinit var channelVideoCacheRepository: ChannelVideoCacheRepository
    private lateinit var youTubeApiRepository: YouTubeApiRepository
    private lateinit var playbackPreferences: KidPlaybackPreferences
    private lateinit var watchHistoryRepository: WatchHistoryRepository
    private val watchedFlow = MutableStateFlow<Set<String>>(emptySet())
    private val testDispatcher = StandardTestDispatcher()

    private val playlistId = "curated:profile-1:retro-kids"

    private val cachedVideos = listOf(
        PlaylistVideo("m1", "Meena - Contando galinhas (Dublado) [1ª Temp. | Ep. 1]", "https://img/m1.jpg", "Desenhos Culturais", 0),
        PlaylistVideo("m2", "MEENA - Quem tem medo do valentão! (1992)", "https://img/m2.jpg", "Nautisynkkaanima", 1),
        PlaylistVideo("m3", "Meena - Dividindo a manga (Dublado) [1ª Temp. | Ep. 2]", "https://img/m3.jpg", "Desenhos Culturais", 2),
        PlaylistVideo("x1", "X-Tudo | TV Rá-Tim-Bum | 02", "https://img/x1.jpg", "Diegomedd", 3)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        channelVideoCacheRepository = mockk()
        youTubeApiRepository = mockk()
        playbackPreferences = mockk(relaxed = true)
        watchHistoryRepository = mockk(relaxed = true)
        every { watchHistoryRepository.getWatchedVideoIds(any()) } returns watchedFlow
        every { playbackPreferences.shuffleCurated } returns MutableStateFlow(false)
        every { channelVideoCacheRepository.getVideos(playlistId) } returns flowOf(cachedVideos)
        coEvery { youTubeApiRepository.getVideoById(any()) } returns AppResult.Error("offline")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(groupKey: String) = CuratedShowViewModel(
        channelVideoCacheRepository = channelVideoCacheRepository,
        youTubeApiRepository = youTubeApiRepository,
        playbackPreferences = playbackPreferences,
        watchHistoryRepository = watchHistoryRepository,
        ioDispatcher = testDispatcher,
        profileId = "profile-1",
        playlistId = playlistId,
        playlistTitle = "Retro Kids",
        groupKey = groupKey
    )

    @Test
    fun `loads only the episodes of the tapped show`() = runTest(testDispatcher) {
        val viewModel = createViewModel(groupKey = "meena")

        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.videos.map { it.videoId }).containsExactly("m1", "m2", "m3").inOrder()
    }

    @Test
    fun `watched video ids are exposed from watch history`() = runTest(testDispatcher) {
        watchedFlow.value = setOf("m1", "x1")
        val viewModel = createViewModel(groupKey = "meena")

        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.watchedVideoIds).containsExactly("m1", "x1")
    }

    @Test
    fun `toggleShuffle persists preference and restores order when turned off`() = runTest(testDispatcher) {
        val viewModel = createViewModel(groupKey = "meena")
        testDispatcher.scheduler.advanceUntilIdle()
        assertThat(viewModel.uiState.value.isShuffled).isFalse()

        viewModel.toggleShuffle()
        coVerify { playbackPreferences.setShuffleCurated(true) }
        assertThat(viewModel.uiState.value.isShuffled).isTrue()
        assertThat(viewModel.uiState.value.videos.map { it.videoId })
            .containsExactlyElementsIn(listOf("m1", "m2", "m3"))

        viewModel.toggleShuffle()
        coVerify { playbackPreferences.setShuffleCurated(false) }
        assertThat(viewModel.uiState.value.isShuffled).isFalse()
        assertThat(viewModel.uiState.value.videos.map { it.videoId })
            .containsExactly("m1", "m2", "m3").inOrder()
    }

    @Test
    fun `mixed group loads the ungrouped videos`() = runTest(testDispatcher) {
        val viewModel = createViewModel(groupKey = "mixed")

        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.videos.map { it.videoId }).containsExactly("x1")
    }
}
