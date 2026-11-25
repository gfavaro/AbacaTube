package io.github.degipe.youtubewhitelist.feature.kid.ui.xtream

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.common.model.XtreamWhitelistIds
import io.github.degipe.youtubewhitelist.core.data.repository.WhitelistRepository
import io.github.degipe.youtubewhitelist.core.xtream.XtreamApiService
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import io.github.degipe.youtubewhitelist.core.xtream.XtreamEpisode
import io.github.degipe.youtubewhitelist.core.xtream.XtreamSeason
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class XtreamSeriesDetailUiState(
    val title: String = "",
    val plot: String = "",
    val coverUrl: String = "",
    val isLoading: Boolean = true,
    val error: String? = null,
    val seasons: List<XtreamSeason> = emptyList(),
    val selectedSeason: Int? = null
) {
    val episodes: List<XtreamEpisode>
        get() = seasons.firstOrNull { it.number == selectedSeason }?.episodes.orEmpty()
}

@HiltViewModel(assistedFactory = XtreamSeriesDetailViewModel.Factory::class)
class XtreamSeriesDetailViewModel @AssistedInject constructor(
    private val store: XtreamCredentialsStore,
    private val api: XtreamApiService,
    private val whitelistRepository: WhitelistRepository,
    @Assisted("profileId") private val profileId: String,
    @Assisted("whitelistId") private val whitelistId: String,
    @Assisted("title") initialTitle: String
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("profileId") profileId: String,
            @Assisted("whitelistId") whitelistId: String,
            @Assisted("title") title: String
        ): XtreamSeriesDetailViewModel
    }

    private val _uiState = MutableStateFlow(XtreamSeriesDetailUiState(title = initialTitle))
    val uiState: StateFlow<XtreamSeriesDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun selectSeason(number: Int) = _uiState.update { it.copy(selectedSeason = number) }

    fun retry() = load()

    private fun load() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val creds = store.credentials.value
            if (creds == null) {
                fail("Series source is not connected")
                return@launch
            }
            // Kids may only open series a parent whitelisted for this profile.
            val seriesId = XtreamWhitelistIds.seriesIdOrNull(whitelistId)
            if (seriesId == null || !whitelistRepository.isAlreadyWhitelisted(profileId, whitelistId)) {
                fail("This series is not available")
                return@launch
            }
            try {
                val detail = api.getSeriesInfo(creds, seriesId)
                _uiState.update {
                    it.copy(
                        title = detail.title.ifBlank { it.title },
                        plot = detail.plot,
                        coverUrl = detail.coverUrl,
                        seasons = detail.seasons,
                        selectedSeason = detail.seasons.firstOrNull()?.number,
                        isLoading = false
                    )
                }
            } catch (e: IOException) {
                fail(e.message ?: "Network error")
            }
        }
    }

    private fun fail(message: String) = _uiState.update { it.copy(isLoading = false, error = message) }
}
