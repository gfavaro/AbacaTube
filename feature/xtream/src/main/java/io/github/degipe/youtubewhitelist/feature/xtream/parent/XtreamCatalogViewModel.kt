package io.github.degipe.youtubewhitelist.feature.xtream.parent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.common.model.WhitelistItemType
import io.github.degipe.youtubewhitelist.core.common.model.XtreamWhitelistIds
import io.github.degipe.youtubewhitelist.core.common.result.AppResult
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.xtream.XtreamApiService
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCategoryFilter
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentials
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import io.github.degipe.youtubewhitelist.core.xtream.XtreamSeries
import io.github.degipe.youtubewhitelist.core.xtream.XtreamSeriesCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class XtreamCatalogUiState(
    val isConfigured: Boolean = true,
    val isLoading: Boolean = true,
    val categories: List<XtreamSeriesCategory> = emptyList(),
    val selectedCategory: XtreamSeriesCategory? = null,
    val series: List<XtreamSeries> = emptyList(),
    val whitelistedSeriesIds: Set<String> = emptySet(),
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel(assistedFactory = XtreamCatalogViewModel.Factory::class)
class XtreamCatalogViewModel @AssistedInject constructor(
    private val store: XtreamCredentialsStore,
    private val api: XtreamApiService,
    private val whitelistRepository: WhitelistRepository,
    @Assisted private val profileId: String
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(profileId: String): XtreamCatalogViewModel
    }

    private val _uiState = MutableStateFlow(XtreamCatalogUiState())
    val uiState: StateFlow<XtreamCatalogUiState> = _uiState.asStateFlow()

    init {
        observeWhitelist()
        observeCredentials()
    }

    fun retry() {
        val category = _uiState.value.selectedCategory
        if (category == null) loadCategories() else selectCategory(category)
    }

    fun selectCategory(category: XtreamSeriesCategory) {
        val creds = store.credentials.value ?: return
        _uiState.update { it.copy(selectedCategory = category, series = emptyList(), isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val series = api.getSeries(creds, category.id)
                _uiState.update { it.copy(series = series, isLoading = false) }
            } catch (e: IOException) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Network error") }
            }
        }
    }

    fun clearCategory() {
        _uiState.update { it.copy(selectedCategory = null, series = emptyList(), error = null) }
    }

    fun addSeries(series: XtreamSeries) {
        viewModelScope.launch {
            val message = when (val result = whitelistRepository.addXtreamSeries(
                profileId, series.seriesId, series.name, series.coverUrl
            )) {
                is AppResult.Success -> "Added ${series.name}"
                is AppResult.Error -> result.message
            }
            _uiState.update { it.copy(message = message) }
        }
    }

    fun dismissMessage() = _uiState.update { it.copy(message = null) }

    /** Reloads when the parent connects, changes or removes the server (e.g. via the settings screen). */
    private fun observeCredentials() {
        viewModelScope.launch {
            store.credentials.collectLatest { creds ->
                if (creds == null) {
                    _uiState.value = XtreamCatalogUiState(
                        isConfigured = false,
                        isLoading = false,
                        whitelistedSeriesIds = _uiState.value.whitelistedSeriesIds
                    )
                } else {
                    loadCategories(creds)
                }
            }
        }
    }

    private fun loadCategories() {
        val creds = store.credentials.value ?: return
        viewModelScope.launch { loadCategories(creds) }
    }

    private suspend fun loadCategories(creds: XtreamCredentials) {
        _uiState.update {
            it.copy(
                isConfigured = true,
                isLoading = true,
                error = null,
                categories = emptyList(),
                selectedCategory = null,
                series = emptyList()
            )
        }
        try {
            val categories = XtreamCategoryFilter.filterSafe(api.getSeriesCategories(creds))
            _uiState.update { it.copy(categories = categories, isLoading = false) }
        } catch (e: IOException) {
            _uiState.update { it.copy(isLoading = false, error = e.message ?: "Network error") }
        }
    }

    private fun observeWhitelist() {
        viewModelScope.launch {
            whitelistRepository.getItemsByProfileAndType(profileId, WhitelistItemType.XTREAM_SERIES)
                .collect { items ->
                    val ids = items.mapNotNull { XtreamWhitelistIds.seriesIdOrNull(it.youtubeId) }.toSet()
                    _uiState.update { it.copy(whitelistedSeriesIds = ids) }
                }
        }
    }
}
