package io.github.gfavaro.abacatube.feature.xtream.parent

import com.google.common.truth.Truth.assertThat
import io.github.gfavaro.abacatube.core.common.model.WhitelistItemType
import io.github.gfavaro.abacatube.core.common.result.AppResult
import io.github.gfavaro.abacatube.core.data.model.WhitelistItem
import io.github.gfavaro.abacatube.core.data.repository.WhitelistRepository
import io.github.gfavaro.abacatube.core.xtream.XtreamApiService
import io.github.gfavaro.abacatube.core.xtream.XtreamCredentials
import io.github.gfavaro.abacatube.core.xtream.XtreamCredentialsStore
import io.github.gfavaro.abacatube.core.xtream.XtreamSeries
import io.github.gfavaro.abacatube.core.xtream.XtreamSeriesCategory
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class XtreamCatalogViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val creds = XtreamCredentials("http://x.test", "kid", "pw")
    private lateinit var api: XtreamApiService
    private lateinit var whitelist: WhitelistRepository

    private class FakeStore(c: XtreamCredentials?) : XtreamCredentialsStore {
        val state = MutableStateFlow(c)
        override val credentials: StateFlow<XtreamCredentials?> = state
        override fun save(credentials: XtreamCredentials) { state.value = credentials }
        override fun clear() { state.value = null }
    }

    private val cats = listOf(
        XtreamSeriesCategory("1", "Desenhos"),
        XtreamSeriesCategory("2", "Adultos XXX")
    )
    private val bluey = XtreamSeries("99", "Bluey", "http://img/c.jpg", "", "", "1")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        api = mockk()
        whitelist = mockk(relaxed = true)
        every { whitelist.getItemsByProfileAndType("p1", WhitelistItemType.XTREAM_SERIES) } returns flowOf(emptyList())
        coEvery { api.getSeriesCategories(creds) } returns cats
        coEvery { api.getSeries(creds, "1") } returns listOf(bluey)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(c: XtreamCredentials? = creds) =
        XtreamCatalogViewModel(FakeStore(c), api, whitelist, "p1")

    @Test
    fun `not configured shows message and does not call api`() = runTest(testDispatcher) {
        val vm = vm(null)
        advanceUntilIdle()
        assertThat(vm.uiState.value.isConfigured).isFalse()
        coVerify(exactly = 0) { api.getSeriesCategories(any()) }
    }

    @Test
    fun `connecting a server after opening the screen loads the catalog`() = runTest(testDispatcher) {
        val store = FakeStore(null)
        val vm = XtreamCatalogViewModel(store, api, whitelist, "p1")
        advanceUntilIdle()
        assertThat(vm.uiState.value.isConfigured).isFalse()

        store.save(creds)
        advanceUntilIdle()

        assertThat(vm.uiState.value.isConfigured).isTrue()
        assertThat(vm.uiState.value.categories).containsExactly(XtreamSeriesCategory("1", "Desenhos"))
    }

    @Test
    fun `disconnecting clears the catalog and shows not configured`() = runTest(testDispatcher) {
        val store = FakeStore(creds)
        val vm = XtreamCatalogViewModel(store, api, whitelist, "p1")
        advanceUntilIdle()
        assertThat(vm.uiState.value.categories).isNotEmpty()

        store.clear()
        advanceUntilIdle()

        assertThat(vm.uiState.value.isConfigured).isFalse()
        assertThat(vm.uiState.value.categories).isEmpty()
    }

    @Test
    fun `loads categories and hides adult ones`() = runTest(testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertThat(vm.uiState.value.categories).containsExactly(XtreamSeriesCategory("1", "Desenhos"))
        assertThat(vm.uiState.value.isLoading).isFalse()
    }

    @Test
    fun `selecting a category loads its series`() = runTest(testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.selectCategory(XtreamSeriesCategory("1", "Desenhos"))
        advanceUntilIdle()
        assertThat(vm.uiState.value.selectedCategory?.name).isEqualTo("Desenhos")
        assertThat(vm.uiState.value.series).containsExactly(bluey)
    }

    @Test
    fun `back from category returns to category list`() = runTest(testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.selectCategory(XtreamSeriesCategory("1", "Desenhos"))
        advanceUntilIdle()
        vm.clearCategory()
        assertThat(vm.uiState.value.selectedCategory).isNull()
        assertThat(vm.uiState.value.series).isEmpty()
    }

    @Test
    fun `network error is surfaced without leaking credentials`() = runTest(testDispatcher) {
        coEvery { api.getSeriesCategories(creds) } throws IOException("Xtream API error: 403")
        val vm = vm()
        advanceUntilIdle()
        assertThat(vm.uiState.value.error).contains("403")
        assertThat(vm.uiState.value.error).doesNotContain("pw")
        assertThat(vm.uiState.value.isLoading).isFalse()
    }

    @Test
    fun `marks already whitelisted series`() = runTest(testDispatcher) {
        every { whitelist.getItemsByProfileAndType("p1", WhitelistItemType.XTREAM_SERIES) } returns flowOf(
            listOf(WhitelistItem("i", "p1", WhitelistItemType.XTREAM_SERIES, "xtream:series:99", "Bluey", "", null, 0L))
        )
        val vm = vm()
        advanceUntilIdle()
        assertThat(vm.uiState.value.whitelistedSeriesIds).containsExactly("99")
    }

    @Test
    fun `addSeries whitelists it and reports duplicate errors`() = runTest(testDispatcher) {
        coEvery { whitelist.addXtreamSeries("p1", "99", "Bluey", "http://img/c.jpg") } returns
            AppResult.Error("Already whitelisted")
        val vm = vm()
        advanceUntilIdle()
        vm.addSeries(bluey)
        advanceUntilIdle()
        coVerify { whitelist.addXtreamSeries("p1", "99", "Bluey", "http://img/c.jpg") }
        assertThat(vm.uiState.value.message).isEqualTo("Already whitelisted")
    }

    @Test
    fun `addSeries success reports added message`() = runTest(testDispatcher) {
        coEvery { whitelist.addXtreamSeries("p1", "99", "Bluey", "http://img/c.jpg") } returns
            AppResult.Success(WhitelistItem("i", "p1", WhitelistItemType.XTREAM_SERIES, "xtream:series:99", "Bluey", "", null, 0L))
        val vm = vm()
        advanceUntilIdle()
        vm.addSeries(bluey)
        advanceUntilIdle()
        assertThat(vm.uiState.value.message).isEqualTo("Adicionado à lista: Bluey")
        vm.dismissMessage()
        assertThat(vm.uiState.value.message).isNull()
    }

    @Test
    fun `filter narrows categories and series ignoring accents and case`() = runTest(testDispatcher) {
        val pocoyo = XtreamSeries("7", "Pocoyó", "", "", "", "1")
        coEvery { api.getSeries(creds, "1") } returns listOf(bluey, pocoyo)
        val vm = vm()
        advanceUntilIdle()

        vm.onQueryChanged("DESEN")
        assertThat(vm.uiState.value.visibleCategories.map { it.name }).containsExactly("Desenhos")
        vm.onQueryChanged("nada")
        assertThat(vm.uiState.value.visibleCategories).isEmpty()

        vm.clearQuery()
        vm.selectCategory(XtreamSeriesCategory("1", "Desenhos"))
        advanceUntilIdle()
        vm.onQueryChanged("pocoyo")
        assertThat(vm.uiState.value.visibleSeries).containsExactly(pocoyo)

        // Leaving the category clears the filter for the category list.
        vm.clearCategory()
        assertThat(vm.uiState.value.query).isEmpty()
        assertThat(vm.uiState.value.visibleCategories).isNotEmpty()
    }

    @Test
    fun `toggleSeries removes an already whitelisted series`() = runTest(testDispatcher) {
        val item = WhitelistItem("i", "p1", WhitelistItemType.XTREAM_SERIES, "xtream:series:99", "Bluey", "", null, 0L)
        every { whitelist.getItemsByProfileAndType("p1", WhitelistItemType.XTREAM_SERIES) } returns flowOf(listOf(item))
        val vm = vm()
        advanceUntilIdle()

        vm.toggleSeries(bluey)
        advanceUntilIdle()
        coVerify { whitelist.removeItem(item) }
        assertThat(vm.uiState.value.message).isEqualTo("Removido da lista: Bluey")
    }

    @Test
    fun `toggleSeries adds a series that is not whitelisted yet`() = runTest(testDispatcher) {
        coEvery { whitelist.addXtreamSeries("p1", "99", "Bluey", "http://img/c.jpg") } returns
            AppResult.Success(WhitelistItem("i", "p1", WhitelistItemType.XTREAM_SERIES, "xtream:series:99", "Bluey", "", null, 0L))
        val vm = vm()
        advanceUntilIdle()

        vm.toggleSeries(bluey)
        advanceUntilIdle()
        coVerify { whitelist.addXtreamSeries("p1", "99", "Bluey", "http://img/c.jpg") }
        coVerify(exactly = 0) { whitelist.removeItem(any()) }
    }
}
