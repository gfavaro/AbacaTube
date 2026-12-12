package io.github.degipe.youtubewhitelist.tv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface TvSyncUiState {
    data object Loading : TvSyncUiState

    /** A list is available (fresh or cached): carry on to the kid home screen. */
    data object Ready : TvSyncUiState

    /** No list at all: show why, and let the parent retry. */
    data class Error(val message: String) : TvSyncUiState
}

@HiltViewModel
class TvSyncViewModel @Inject constructor(
    private val tvListSync: TvListSync
) : ViewModel() {

    private val _uiState = MutableStateFlow<TvSyncUiState>(TvSyncUiState.Loading)
    val uiState: StateFlow<TvSyncUiState> = _uiState.asStateFlow()

    init {
        sync()
    }

    fun sync() {
        viewModelScope.launch {
            _uiState.value = TvSyncUiState.Loading
            _uiState.value = when (val result = tvListSync.sync(BuildConfig.TV_LIST_URL)) {
                is TvListSync.Result.Synced, is TvListSync.Result.Cached -> TvSyncUiState.Ready
                is TvListSync.Result.Empty -> TvSyncUiState.Error(result.reason)
            }
        }
    }
}
