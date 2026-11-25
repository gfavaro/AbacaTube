package io.github.degipe.youtubewhitelist.feature.kid.ui.xtream

import com.google.common.truth.Truth.assertThat
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.xtream.XtreamApiService
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentials
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import io.github.degipe.youtubewhitelist.core.xtream.XtreamEpisode
import io.github.degipe.youtubewhitelist.core.xtream.XtreamSeason
import io.github.degipe.youtubewhitelist.core.xtream.XtreamSeriesDetail
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class XtreamSeriesDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val creds = XtreamCredentials("http://x.test", "kid", "pw")
    private lateinit var api: XtreamApiService
    private lateinit var whitelist: WhitelistRepository

    private class FakeStore(c: XtreamCredentials?) : XtreamCredentialsStore {
        override val credentials: StateFlow<XtreamCredentials?> = MutableStateFlow(c)
        override fun save(credentials: XtreamCredentials) {}
        override fun clear() {}
    }

    private fun ep(id: String, n: Int) = XtreamEpisode(id, n, "Ep $n", "mp4", "", 60)
    private val detail = XtreamSeriesDetail(
        "Bluey", "http://c", "plot",
        listOf(XtreamSeason(1, listOf(ep("a", 1), ep("b", 2))), XtreamSeason(2, listOf(ep("c", 1))))
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        whitelist = mockk()
        coEvery { whitelist.isAlreadyWhitelisted("p1", "xtream:series:99") } returns true
        coEvery { api.getSeriesInfo(creds, "99") } returns detail
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(c: XtreamCredentials? = creds, whitelistId: String = "xtream:series:99") =
        XtreamSeriesDetailViewModel(FakeStore(c), api, whitelist, "p1", whitelistId, "Bluey")

    @Test
    fun `loads seasons and selects the first`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val s = vm.uiState.value
        assertThat(s.isLoading).isFalse()
        assertThat(s.seasons.map { it.number }).containsExactly(1, 2).inOrder()
        assertThat(s.selectedSeason).isEqualTo(1)
        assertThat(s.episodes.map { it.id }).containsExactly("a", "b").inOrder()
    }

    @Test
    fun `selecting a season switches episodes`() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.selectSeason(2)
        assertThat(vm.uiState.value.episodes.map { it.id }).containsExactly("c")
    }

    @Test
    fun `series that is not whitelisted is refused without calling the api`() = runTest(dispatcher) {
        coEvery { whitelist.isAlreadyWhitelisted("p1", "xtream:series:99") } returns false
        val vm = vm()
        advanceUntilIdle()
        assertThat(vm.uiState.value.error).isNotNull()
        coVerify(exactly = 0) { api.getSeriesInfo(any(), any()) }
    }

    @Test
    fun `not configured shows an error`() = runTest(dispatcher) {
        val vm = vm(c = null)
        advanceUntilIdle()
        assertThat(vm.uiState.value.error).isNotNull()
        coVerify(exactly = 0) { api.getSeriesInfo(any(), any()) }
    }

    @Test
    fun `non xtream id is refused`() = runTest(dispatcher) {
        coEvery { whitelist.isAlreadyWhitelisted("p1", "dQw4w9WgXcQ") } returns true
        val vm = vm(whitelistId = "dQw4w9WgXcQ")
        advanceUntilIdle()
        assertThat(vm.uiState.value.error).isNotNull()
    }

    @Test
    fun `network error is shown and password never leaks`() = runTest(dispatcher) {
        coEvery { api.getSeriesInfo(creds, "99") } throws IOException("Xtream API error: 500")
        val vm = vm()
        advanceUntilIdle()
        assertThat(vm.uiState.value.error).contains("500")
        assertThat(vm.uiState.value.error).doesNotContain("pw")
    }
}
