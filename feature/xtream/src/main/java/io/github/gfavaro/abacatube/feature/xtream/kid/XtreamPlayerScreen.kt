package io.github.gfavaro.abacatube.feature.xtream.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@Composable
fun XtreamPlayerScreen(
    viewModel: XtreamPlayerViewModel,
    onNavigateBack: () -> Unit,
    onParentAccess: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val blocked = state.isTimeLimitReached || state.isSleepTimerExpired
    var playbackError by remember { mutableStateOf<String?>(null) }

    val player = remember { ExoPlayer.Builder(context).build() }

    // Playing time is accumulated here and reported to watch history / time limits.
    val tracker = remember { WatchTimeTracker() }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) tracker.start() else tracker.stop()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    tracker.stop()
                    viewModel.onEpisodeEnded(tracker.takeSeconds())
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = "Este episódio não pode ser reproduzido agora."
            }
        }
        player.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            // Free the server connection (accounts allow very few) as soon as the app leaves the screen.
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            tracker.stop()
            viewModel.recordProgress(tracker.takeSeconds())
            player.release()
        }
    }

    LaunchedEffect(state.streamUrl) {
        val url = state.streamUrl ?: return@LaunchedEffect
        playbackError = null
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(blocked) {
        if (blocked) player.pause()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            state.error != null || playbackError != null -> MessageOverlay(
                text = state.error ?: playbackError.orEmpty(),
                onBack = onNavigateBack
            )

            blocked -> MessageOverlay(
                text = if (state.isSleepTimerExpired) "Hora de dormir. Boa noite!" else "Acabou o tempo de hoje!",
                onBack = onNavigateBack
            )

            state.streamUrl == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            else -> {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            keepScreenOn = true
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(onClick = onNavigateBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                }
                if (state.hasNext || state.hasPrevious) {
                    Column(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                        if (state.hasPrevious) Button(onClick = viewModel::playPrevious) { Text("Anterior") }
                        if (state.hasNext) Button(onClick = viewModel::playNext) { Text("Próximo") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageOverlay(text: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        Button(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) { Text("Voltar") }
    }
}

/** Accumulates wall-clock seconds while the player is actually playing. */
internal class WatchTimeTracker(private val now: () -> Long = System::currentTimeMillis) {
    private var startedAt: Long? = null
    private var accumulatedMs: Long = 0

    fun start() {
        if (startedAt == null) startedAt = now()
    }

    fun stop() {
        startedAt?.let { accumulatedMs += now() - it }
        startedAt = null
    }

    /** Returns the whole seconds accumulated so far and resets the counter. */
    fun takeSeconds(): Int {
        stop()
        val seconds = (accumulatedMs / 1000).toInt()
        accumulatedMs = 0
        return seconds
    }
}
