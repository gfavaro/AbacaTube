package io.github.degipe.youtubewhitelist.feature.kid.ui.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.border
import io.github.degipe.youtubewhitelist.feature.kid.ui.LocalKioskMode
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.degipe.youtubewhitelist.core.data.model.WhitelistItem

@Composable
fun KidHomeScreen(
    viewModel: KidHomeViewModel,
    onParentAccess: () -> Unit,
    onSearchClick: () -> Unit,
    onChannelClick: (youtubeId: String, channelTitle: String, thumbnailUrl: String) -> Unit,
    onVideoClick: (videoId: String, videoTitle: String, channelTitle: String?) -> Unit,
    onPlaylistClick: (youtubeId: String, title: String, thumbnailUrl: String) -> Unit,
    onSeriesClick: ((whitelistId: String, title: String, thumbnailUrl: String) -> Unit)? = null,
    onCuratedShowClick: ((playlistId: String, playlistTitle: String, groupKey: String, groupTitle: String) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Block back button in kid mode — only parent can exit via PIN
    // On a TV the parent exits with Back; on a phone, Back is blocked so the child can't leave kid mode.
    BackHandler(enabled = !LocalKioskMode.current) { /* intentionally empty */ }

    Scaffold(
        floatingActionButton = {
            // Subtle in TV kiosk (still reachable with the remote); full-size on phones.
            FloatingActionButton(
                onClick = onParentAccess,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = if (LocalKioskMode.current) Modifier.alpha(0.55f) else Modifier
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Modo dos pais"
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.isEmpty -> {
                    EmptyContent(
                        profileName = uiState.profileName,
                        modifier = Modifier.padding(padding)
                    )
                }
                else -> {
                    KidHomeContent(
                        uiState = uiState,
                        onSearchClick = onSearchClick,
                        onChannelClick = onChannelClick,
                        onVideoClick = onVideoClick,
                        onPlaylistClick = onPlaylistClick,
                        onSeriesClick = onSeriesClick,
                        onCuratedShowClick = onCuratedShowClick,
                        modifier = Modifier.padding(padding)
                    )
                }
            }

            // Time's Up overlay
            if (uiState.isTimeLimitReached) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Acabou o tempo!",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "O tempo de tela de hoje acabou.\nPeça a um adulto para continuar.",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        if (!LocalKioskMode.current) {
                        FloatingActionButton(
                            onClick = onParentAccess,
                            containerColor = MaterialTheme.colorScheme.primary
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Modo dos pais")
                        }
                        }
                    }
                }
            }

            // Good Night overlay (sleep timer expired)
            if (uiState.isSleepTimerExpired) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A0A1A).copy(alpha = 0.98f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(80.dp),
                            tint = Color(0xFF7B68EE)
                        )
                        Text(
                            text = "Boa noite!",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color(0xFFB0B0D0)
                        )
                        Text(
                            text = "Hora de dormir.\nBons sonhos!",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = Color(0xFFB0B0D0).copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        if (!LocalKioskMode.current) {
                        FloatingActionButton(
                            onClick = onParentAccess,
                            containerColor = Color(0xFF7B68EE)
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "Modo dos pais",
                                tint = Color.White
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
private fun EmptyContent(profileName: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (profileName.isNotEmpty()) "Oi, $profileName!" else "Meus vídeos",
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Ainda não há vídeos. Peça a um adulto para adicionar!",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Logo: the avocado play icon followed by the AbacaTube wordmark, like the YouTube logo. */
@Composable
private fun AbacaTubeLogo() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(io.github.degipe.youtubewhitelist.feature.kid.R.drawable.ic_avocado),
            contentDescription = null,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Abaca",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Tube",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun KidHomeContent(
    uiState: KidHomeUiState,
    onSearchClick: () -> Unit,
    onChannelClick: (youtubeId: String, channelTitle: String, thumbnailUrl: String) -> Unit,
    onVideoClick: (videoId: String, videoTitle: String, channelTitle: String?) -> Unit,
    onPlaylistClick: (youtubeId: String, title: String, thumbnailUrl: String) -> Unit,
    onSeriesClick: ((whitelistId: String, title: String, thumbnailUrl: String) -> Unit)?,
    onCuratedShowClick: ((playlistId: String, playlistTitle: String, groupKey: String, groupTitle: String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting + Search
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (LocalKioskMode.current) {
                AbacaTubeLogo()
            } else {
                Text(
                    text = if (uiState.profileName.isNotEmpty()) "Oi, ${uiState.profileName}!" else "Meus vídeos",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            if (!LocalKioskMode.current) {
                IconButton(onClick = onSearchClick) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Buscar"
                    )
                }
            }
        }

        // Remaining time chip
        uiState.remainingTimeFormatted?.let { remaining ->
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tempo restante: $remaining",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Continue watching (most recently played, first row only)
        if (uiState.continueWatching.isNotEmpty()) {
            Text(
                text = "Continuar assistindo",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            ItemGrid(uiState.continueWatching.take(4)) { video ->
                onVideoClick(video.youtubeId, video.title, video.channelTitle)
            }
        }

        // Curated playlist shows (e.g. Retro Kids from the home server): one card
        // per show, like the channel tiles below. Tap a show to see its episodes.
        if (onCuratedShowClick != null) {
            uiState.curatedSections.forEach { section ->
                if (section.groups.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    section.groups.randomOrNull()?.let { group ->
                                        onCuratedShowClick(
                                            section.playlistId,
                                            section.title,
                                            group.key,
                                            group.title
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Casino,
                                    contentDescription = "Escolher um desenho aleatório",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        val perRow = if (LocalKioskMode.current) 4 else 2
                        Column(
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            section.groups.chunked(perRow).forEach { rowItems ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    rowItems.forEach { group ->
                                        ShowCard(
                                            title = group.title,
                                            thumbnailUrl = group.videos.firstOrNull()?.thumbnailUrl.orEmpty(),
                                            videoCount = group.videos.size,
                                            watchedCount = group.videos.count { it.youtubeId in uiState.watchedVideoIds },
                                            onClick = {
                                                onCuratedShowClick(
                                                    section.playlistId,
                                                    section.title,
                                                    group.key,
                                                    group.title
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(perRow - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Channels section
        if (uiState.channels.isNotEmpty()) {
            Text(
                text = "Canais",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            val perRow = if (LocalKioskMode.current) 4 else 2
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                uiState.channels.chunked(perRow).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { channel ->
                            ChannelCard(
                                channel = channel,
                                onClick = { onChannelClick(channel.youtubeId, channel.title, channel.thumbnailUrl) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Keep the last row's tiles the same width as the others
                        repeat(perRow - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Videos section — 4-column grid, no horizontal scrolling anywhere on home.
        if (uiState.recentVideos.isNotEmpty()) {
            Text(
                text = "Vídeos",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            ItemGrid(uiState.recentVideos) { video ->
                onVideoClick(video.youtubeId, video.title, video.channelTitle)
            }
        }

        // Playlists section (regular YouTube playlists; curated ones live in their own cards above)
        if (uiState.playlists.isNotEmpty()) {
            Text(
                text = "Playlists",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            ItemGrid(uiState.playlists) { playlist ->
                onPlaylistClick(playlist.youtubeId, playlist.title, playlist.thumbnailUrl)
            }
        }

        // Series section
        if (onSeriesClick != null && uiState.series.isNotEmpty()) {
            Text(
                text = "Series",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            ItemGrid(uiState.series) { series ->
                onSeriesClick(series.youtubeId, series.title, series.thumbnailUrl)
            }
        }

        Spacer(modifier = Modifier.height(72.dp))
    }
}

/** Fixed-column grid (4 on TV, 2 on phone) — the whole home page scrolls vertically only. */
@Composable
private fun ItemGrid(
    items: List<WhitelistItem>,
    onItemClick: (WhitelistItem) -> Unit
) {
    val perRow = if (LocalKioskMode.current) 4 else 2
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items.chunked(perRow).forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowItems.forEach { item ->
                    ChannelCard(
                        channel = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(perRow - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Channel tile: big 16:9 picture, name underneath. Grows slightly and gets a green ring when focused. */
@Composable
private fun ChannelCard(
    channel: WhitelistItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        label = "channelTileScale"
    )
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .then(
                if (focused) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
            )
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = channel.thumbnailUrl,
            contentDescription = channel.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
        Text(
            text = channel.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

/** Show tile for a curated playlist group: same style as [ChannelCard], with watched progress. */
@Composable
private fun ShowCard(
    title: String,
    thumbnailUrl: String,
    videoCount: Int,
    watchedCount: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        label = "showTileScale"
    )
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .then(
                if (focused) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
            )
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = thumbnailUrl,
            contentDescription = title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Text(
                text = if (watchedCount > 0) {
                    "$watchedCount de $videoCount assistidos"
                } else {
                    "$videoCount vídeos"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (watchedCount > 0 && videoCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(watchedCount.toFloat() / videoCount)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

