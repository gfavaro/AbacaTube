package io.github.degipe.youtubewhitelist.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/** First screen on a TV: refreshes the allowlist from the home server, then moves on. */
@Composable
fun TvSyncScreen(
    onReady: () -> Unit,
    viewModel: TvSyncViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state) {
        if (state is TvSyncUiState.Ready) onReady()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.padding(48.dp)
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(
                    io.github.degipe.youtubewhitelist.feature.kid.R.drawable.ic_avocado
                ),
                contentDescription = null,
                modifier = Modifier.size(88.dp)
            )
            Text(
                text = "AbacaTube",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            when (val s = state) {
                is TvSyncUiState.Error -> {
                    Text("Ainda não há lista de vídeos", style = MaterialTheme.typography.headlineMedium)
                    Text(s.message, style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = viewModel::sync) { Text("Tentar de novo") }
                }
                else -> {
                    CircularProgressIndicator()
                    Text("Buscando a lista de vídeos…", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
