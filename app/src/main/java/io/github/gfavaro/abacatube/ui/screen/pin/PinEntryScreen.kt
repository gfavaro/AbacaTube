package io.github.gfavaro.abacatube.ui.screen.pin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.gfavaro.abacatube.R

@Composable
fun PinEntryScreen(
    onPinVerified: () -> Unit,
    onCancel: () -> Unit,
    viewModel: PinEntryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isVerified) {
        if (uiState.isVerified) {
            onPinVerified()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // Remotes/keyboards with number keys type the PIN directly.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val digit = when (event.key) {
                    Key.Zero, Key.NumPad0 -> 0
                    Key.One, Key.NumPad1 -> 1
                    Key.Two, Key.NumPad2 -> 2
                    Key.Three, Key.NumPad3 -> 3
                    Key.Four, Key.NumPad4 -> 4
                    Key.Five, Key.NumPad5 -> 5
                    Key.Six, Key.NumPad6 -> 6
                    Key.Seven, Key.NumPad7 -> 7
                    Key.Eight, Key.NumPad8 -> 8
                    Key.Nine, Key.NumPad9 -> 9
                    else -> null
                }
                when {
                    digit != null -> { viewModel.onDigitEntered(digit); true }
                    event.key == Key.Backspace || event.key == Key.Delete -> {
                        viewModel.onBackspace(); true
                    }
                    else -> false
                }
            }
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.pin_entry_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.pin_entry_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        PinDots(pinLength = uiState.pin.length)

        Spacer(modifier = Modifier.height(16.dp))

        uiState.error?.let { error ->
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        PinKeypad(
            onDigit = viewModel::onDigitEntered,
            onBackspace = viewModel::onBackspace,
            onSubmit = viewModel::onSubmit,
            submitEnabled = uiState.pin.length >= 4 && !uiState.isLockedOut
        )

        Spacer(modifier = Modifier.height(24.dp))

        TextButton(onClick = onCancel) {
            Text(text = stringResource(R.string.cancel))
        }
    }
}
