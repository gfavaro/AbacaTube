package io.github.degipe.youtubewhitelist.feature.kid.ui.xtream

import com.google.common.truth.Truth.assertThat
import io.github.degipe.youtubewhitelist.core.data.repository.WatchHistoryRepository
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerManager
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerState
import io.github.degipe.youtubewhitelist.core.data.sleep.SleepTimerStatus
import io.github.degipe.youtubewhitelist.core.data.timelimit.TimeLimitChecker
import io.github.degipe.youtubewhitelist.core.data.timelimit.TimeLimitStatus
import io.github.degipe.youtubewhitelist.core.xtream.XtreamApiService
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentials
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import io.github.degipe.youtubewhitelist.core.xtream.XtreamEpisode
import io.github.degipe.youtubewhitelist.core.xtream.XtreamSeason
import io.github.degipe.youtubewhitelist.core.xtream.XtreamSeriesDetail
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class XtreamPlayerViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val creds = XtreamCredentials("http://x.test", "kid", "pw")
    private lateinit var api: XtreamApiService
    private lateinit var whitelist: WhitelistRepository
    private lateinit var history: WatchHistoryRepository
    private lateinit var timeLimit: TimeLimitChecker
    private lateinit var sleep: SleepTimerManager
    private val sleepState = MutableStateFlow(SleepTimerState())

    private class FakeStore(c: XtreamCredentials?) : XtreamCredentialsStore {
        override val credentials: StateFlow<XtreamCredentials?> = MutableStateFlow(c)
        override fun save(credentials: XtreamCredentials) {}
        override fun clear() {}
    }

    private fun ep(id: String, n: Int, ext: String = "mp4") = XtreamEpisode(id, n, "Ep $n", ext, "", 60)
    private val detail = XtreamSeriesDetail(
        "Bluey", "", "",
        listOf(XtreamSeason(1, listOf(ep("a", 1), ep("b", 2, "mkv"))), XtreamSeason(2, listOf(ep("c", 1))))
    )
    private val noLimit = TimeLimitStatus(null, 0, null, false)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        whitelist = mockk()
        history = mockk(relaxed = true)
        timeLimit = mockk()
        sleep = mockk()
        every { sleep.state } returns sleepState
        every { timeLimit.getTimeLimitStatus("p1") } returns flowOf(noLimit)
        coEvery { whitelist.isAlreadyWhitelisted("p1", "xtream:series:99") } returns true
        coEvery { api.getSeriesInfo(creds, "99") } returns detail
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(episodeId: String = "a", c: XtreamCredentials? = creds) = XtreamPlayerViewModel(
        FakeStore(c), api, whitelist, history, timeLimit, sleep, "p1", "xtream:series:99", episodeId
    )

    @Test
    fun `builds the stream url for the requested episode`() = runTest(dispatcher) {
        val vm = vm("b")
        advanceUntilIdle()
        assertThat(vm.uiState.value.streamUrl).isEqualTo("http://x.test/series/kid/pw/b.mkv")
        assertThat(vm.uiState.value.title).isEqualTo("Bluey - Ep 2")
        assertThat(vm.uiState.value.hasNext).isTrue()
        assertThat(vm.uiState.value.hasPrevious).isTrue()
    }

    @Test
    fun `episode outside the series is refused`() = runTest(dispatcher) {
        val vm = vm("zzz")
        advanceUntilIdle()
        assertThat(vm.uiState.value.streamUrl).isNull()
        assertThat(vm.uiState.value.error).isNotNull()
    }

    @Test
    fun `non whitelisted series is refused`() = runTest(dispatcher) {
        coEvery { whitelist.isAlreadyWhitelisted("p1", "xtream:series:99") } returns false
        val vm = vm()
        advanceUntilIdle()
        assertThat(vm.uiState.value.streamUrl).isNull()
        assertThat(vm.uiState.value.error).isNotNull()
        coVerify(exactly = 0) { api.getSeriesInfo(any(), any()) }
    }

    @Test
    fun `not configured gives no stream`() = runTest(dispatcher) {
        val vm = vm(c = null)
        advanceUntilIdle()
        assertThat(vm.uiState.value.streamUrl).isNull()
        assertThat(vm.uiState.value.error).isNotNull()
    }

    @Test
    fun `episode end records watch and advances across seasons`() = runTest(dispatcher) {
        val vm = vm("b")
        advanceUntilIdle()
        vm.onEpisodeEnded(120)
        advanceUntilIdle()
        coVerify { history.recordWatch("p1", "xtream:episode:b", "Bluey - Ep 2", 120) }
        assertThat(vm.uiState.value.streamUrl).isEqualTo("http://x.test/series/kid/pw/c.mp4")
        assertThat(vm.uiState.value.hasNext).isFalse()
    }

    @Test
    fun `last episode end records but stays put`() = runTest(dispatcher) {
        val vm = vm("c")
        advanceUntilIdle()
        vm.onEpisodeEnded(30)
        advanceUntilIdle()
        assertThat(vm.uiState.value.streamUrl).isEqualTo("http://x.test/series/kid/pw/c.mp4")
    }

    @Test
    fun `recordProgress records without advancing and ignores zero`() = runTest(dispatcher) {
        val vm = vm("a")
        advanceUntilIdle()
        vm.recordProgress(0)
        advanceUntilIdle()
        coVerify(exactly = 0) { history.recordWatch(any(), any(), any(), any()) }
        vm.recordProgress(45)
        advanceUntilIdle()
        coVerify { history.recordWatch("p1", "xtream:episode:a", "Bluey - Ep 1", 45) }
        assertThat(vm.uiState.value.streamUrl).isEqualTo("http://x.test/series/kid/pw/a.mp4")
    }

    @Test
    fun `playNext and playPrevious move through the flat episode list`() = runTest(dispatcher) {
        val vm = vm("a")
        advanceUntilIdle()
        vm.playNext()
        assertThat(vm.uiState.value.title).isEqualTo("Bluey - Ep 2")
        vm.playPrevious()
        assertThat(vm.uiState.value.title).isEqualTo("Bluey - Ep 1")
        vm.playPrevious()
        assertThat(vm.uiState.value.title).isEqualTo("Bluey - Ep 1")
    }

    @Test
    fun `time limit and sleep timer are reflected`() = runTest(dispatcher) {
        every { timeLimit.getTimeLimitStatus("p1") } returns flowOf(TimeLimitStatus(30, 1800, 0, true))
        val vm = vm()
        advanceUntilIdle()
        assertThat(vm.uiState.value.isTimeLimitReached).isTrue()
        sleepState.value = SleepTimerState(status = SleepTimerStatus.EXPIRED, profileId = "p1")
        advanceUntilIdle()
        assertThat(vm.uiState.value.isSleepTimerExpired).isTrue()
    }
}
