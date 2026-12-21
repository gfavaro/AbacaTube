package io.github.gfavaro.abacatube.ui.screen.pin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.gfavaro.abacatube.core.data.model.PinVerificationResult
import io.github.gfavaro.abacatube.core.data.repository.PinRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PinEntryUiState(
    val pin: String = "",
    val error: String? = null,
    val isVerified: Boolean = false,
    val isLockedOut: Boolean = false,
    val lockoutSeconds: Int = 0,
    val attemptsRemaining: Int? = null
)

@HiltViewModel
class PinEntryViewModel @Inject constructor(
    private val pinRepository: PinRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PinEntryUiState())
    val uiState: StateFlow<PinEntryUiState> = _uiState.asStateFlow()

    fun onDigitEntered(digit: Int) {
        _uiState.update { state ->
            if (state.pin.length < MAX_PIN_LENGTH) {
                state.copy(pin = state.pin + digit, error = null)
            } else {
                state
            }
        }
    }

    fun onBackspace() {
        _uiState.update { state ->
            state.copy(pin = state.pin.dropLast(1), error = null)
        }
    }

    fun onSubmit() {
        val pin = _uiState.value.pin
        if (pin.length < MIN_PIN_LENGTH) return

        viewModelScope.launch {
            // Kiosk sync creates the local account without a PIN; the first
            // parent-mode entry defines it instead of verifying against "".
            if (!pinRepository.isPinSet()) {
                pinRepository.setupPin(pin)
                _uiState.update { it.copy(isVerified = true, error = null) }
                return@launch
            }
            when (val result = pinRepository.verifyPin(pin)) {
                is PinVerificationResult.Success -> {
                    _uiState.update { it.copy(isVerified = true, error = null) }
                }
                is PinVerificationResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            pin = "",
                            error = "Incorrect PIN. ${result.attemptsRemaining} attempts remaining.",
                            attemptsRemaining = result.attemptsRemaining
                        )
                    }
                }
                is PinVerificationResult.LockedOut -> {
                    _uiState.update {
                        it.copy(
                            pin = "",
                            isLockedOut = true,
                            lockoutSeconds = result.remainingSeconds,
                            error = "Too many attempts. Try again in ${result.remainingSeconds} seconds."
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val MIN_PIN_LENGTH = 4
        private const val MAX_PIN_LENGTH = 6
    }
}
