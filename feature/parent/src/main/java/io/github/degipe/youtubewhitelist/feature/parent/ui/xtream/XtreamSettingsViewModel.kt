package io.github.degipe.youtubewhitelist.feature.parent.ui.xtream

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentials
import io.github.degipe.youtubewhitelist.core.xtream.XtreamCredentialsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class XtreamSettingsUiState(
    val server: String = "",
    val username: String = "",
    val password: String = "",
    val isConfigured: Boolean = false,
    val error: String? = null,
    val isSaved: Boolean = false
)

@HiltViewModel
class XtreamSettingsViewModel @Inject constructor(
    private val store: XtreamCredentialsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<XtreamSettingsUiState> = _uiState.asStateFlow()

    fun onServerChange(value: String) = _uiState.update { it.copy(server = value, error = null, isSaved = false) }
    fun onUsernameChange(value: String) = _uiState.update { it.copy(username = value, error = null, isSaved = false) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, error = null, isSaved = false) }

    fun save() {
        val s = _uiState.value
        // A blank password means "keep the saved one"; it is never shown back in the form.
        val password = s.password.ifBlank { store.credentials.value?.password.orEmpty() }
        try {
            store.save(XtreamCredentials(s.server.trim(), s.username.trim(), password))
        } catch (e: IllegalArgumentException) {
            _uiState.update { it.copy(error = e.message ?: "Invalid settings", isSaved = false) }
            return
        }
        _uiState.update { it.copy(password = "", isConfigured = true, error = null, isSaved = true) }
    }

    fun disconnect() {
        store.clear()
        _uiState.value = XtreamSettingsUiState()
    }

    private fun initialState(): XtreamSettingsUiState {
        val saved = store.credentials.value ?: return XtreamSettingsUiState()
        return XtreamSettingsUiState(server = saved.baseUrl, username = saved.username, isConfigured = true)
    }
}
