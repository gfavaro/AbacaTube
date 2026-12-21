package io.github.gfavaro.abacatube.feature.xtream.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import io.github.gfavaro.abacatube.core.xtream.XtreamSeries

/**
 * Parent catalog: categories, then the series inside one. A filter field
 * narrows either list by name (categories are dozens, series are hundreds),
 * the whole series card is the add/remove target, and focus starts on the
 * first row/card and returns to the category the parent came from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XtreamCatalogScreen(
    viewModel: XtreamCatalogViewModel,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    val inCategory = state.selectedCategory != null
    val goBack = { if (inCategory) viewModel.clearCategory() else onNavigateBack() }
    BackHandler(enabled = inCategory) { viewModel.clearCategory() }

    // Focus: first category/series on entry, back to the opened category on return.
    var lastCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val focusTargetKey = when {
        state.isLoading || !state.isConfigured || state.error != null -> null
        inCategory -> state.visibleSeries.firstOrNull()?.let { "series:${it.seriesId}" }
        else -> (state.visibleCategories.firstOrNull { it.id == lastCategoryId }
            ?: state.visibleCategories.firstOrNull())?.let { "category:${it.id}" }
    }
    var focusRequestedFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(focusTargetKey, inCategory) {
        // Only grab focus when arriving at a list, not while filtering/typing.
        val arrivalKey = "${if (inCategory) "in" else "out"}:$focusTargetKey"
        if (focusTargetKey != null && state.query.isBlank() && focusRequestedFor != arrivalKey) {
            focusRequestedFor = arrivalKey
            runCatching { focusRequester.requestFocus() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.selectedCategory?.name ?: "Séries") },
                navigationIcon = {
                    IconButton(onClick = goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                !state.isConfigured -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Nenhuma fonte de séries conectada ainda.")
                    Spacer(Modifier.padding(8.dp))
                    Button(onClick = onOpenSettings) { Text("Conectar um servidor") }
                }

                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                state.error != null -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.padding(8.dp))
                    Button(onClick = viewModel::retry) { Text("Tentar de novo") }
                }

                else -> Column(Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::onQueryChanged,
                        placeholder = {
                            Text(if (inCategory) "Filtrar séries pelo nome" else "Filtrar categorias pelo nome")
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                IconButton(onClick = viewModel::clearQuery) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpar filtro")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    if (inCategory) {
                        Text(
                            text = "${state.visibleSeries.size} séries • OK adiciona ou remove da lista das crianças",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    when {
                        !inCategory && state.visibleCategories.isEmpty() ->
                            EmptyFilterText("Nenhuma categoria com esse nome.")
                        inCategory && state.visibleSeries.isEmpty() ->
                            EmptyFilterText(
                                if (state.series.isEmpty()) "Nenhuma série nesta categoria."
                                else "Nenhuma série com esse nome."
                            )
                        !inCategory -> LazyColumn(Modifier.fillMaxSize()) {
                            items(state.visibleCategories, key = { it.id }) { category ->
                                var focused by remember { mutableStateOf(false) }
                                ListItem(
                                    headlineContent = { Text(category.name) },
                                    modifier = Modifier
                                        .then(
                                            if ("category:${category.id}" == focusTargetKey)
                                                Modifier.focusRequester(focusRequester) else Modifier
                                        )
                                        .onFocusChanged { focused = it.isFocused }
                                        .background(
                                            if (focused) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surface
                                        )
                                        .clickable {
                                            lastCategoryId = category.id
                                            viewModel.selectCategory(category)
                                        }
                                )
                            }
                        }
                        else -> LazyVerticalGrid(
                            columns = GridCells.Adaptive(160.dp),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            gridItems(state.visibleSeries, key = { it.seriesId }) { series ->
                                SeriesCard(
                                    series = series,
                                    isWhitelisted = series.seriesId in state.whitelistedSeriesIds,
                                    isFocusTarget = "series:${series.seriesId}" == focusTargetKey,
                                    focusRequester = focusRequester,
                                    onToggle = { viewModel.toggleSeries(series) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFilterText(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SeriesCard(
    series: XtreamSeries,
    isWhitelisted: Boolean,
    isFocusTarget: Boolean,
    focusRequester: FocusRequester,
    onToggle: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Card(
        modifier = Modifier
            .then(if (isFocusTarget) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.hasFocus }
            .then(
                if (focused) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape)
                else Modifier
            )
            .clickable(onClick = onToggle)
    ) {
        Column {
            AsyncImage(
                model = series.coverUrl,
                contentDescription = series.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    series.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (isWhitelisted) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = if (isWhitelisted)
                        "Na lista das crianças. OK remove ${series.name}"
                    else
                        "OK adiciona ${series.name} à lista das crianças",
                    tint = if (isWhitelisted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
