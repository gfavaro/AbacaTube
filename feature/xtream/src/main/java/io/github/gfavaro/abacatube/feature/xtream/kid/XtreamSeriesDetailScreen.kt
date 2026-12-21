package io.github.gfavaro.abacatube.feature.xtream.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XtreamSeriesDetailScreen(
    viewModel: XtreamSeriesDetailViewModel,
    onNavigateBack: () -> Unit,
    onEpisodeClick: (episodeId: String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Land on the first episode, ready for OK; only once, so switching
    // season later does not steal focus from the season chip.
    val firstEpisodeFocus = remember { FocusRequester() }
    var initialFocusDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.isLoading, state.episodes.firstOrNull()?.id) {
        if (!state.isLoading && state.episodes.isNotEmpty() && !initialFocusDone) {
            initialFocusDone = true
            runCatching { firstEpisodeFocus.requestFocus() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                state.error != null -> Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(state.error.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = viewModel::retry) { Text("Tentar de novo") }
                }

                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = state.coverUrl,
                                    contentDescription = state.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(width = 96.dp, height = 144.dp).clip(RoundedCornerShape(8.dp))
                                )
                            }
                            if (state.plot.isNotBlank()) {
                                Text(
                                    state.plot,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 7,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (state.seasons.size > 1) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(state.seasons, key = { it.number }) { season ->
                                    FilterChip(
                                        selected = season.number == state.selectedSeason,
                                        onClick = { viewModel.selectSeason(season.number) },
                                        label = { Text("Temporada ${season.number}") }
                                    )
                                }
                            }
                        }
                    }
                    if (state.seasons.isEmpty()) {
                        item { Text("Ainda não há episódios aqui.", modifier = Modifier.padding(16.dp)) }
                    }
                    items(state.episodes, key = { it.id }) { episode ->
                        var focused by remember { mutableStateOf(false) }
                        ListItem(
                            headlineContent = {
                                Text("${episode.number}. ${episode.title}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                            },
                            leadingContent = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                            modifier = Modifier
                                .then(
                                    if (episode.id == state.episodes.firstOrNull()?.id)
                                        Modifier.focusRequester(firstEpisodeFocus) else Modifier
                                )
                                .onFocusChanged { focused = it.isFocused }
                                .background(
                                    if (focused) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .clickable { onEpisodeClick(episode.id) }
                        )
                    }
                }
            }
        }
    }
}
