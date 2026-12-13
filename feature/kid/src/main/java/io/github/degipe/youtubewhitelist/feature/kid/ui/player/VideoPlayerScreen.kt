package io.github.degipe.youtubewhitelist.feature.kid.ui.player

import io.github.degipe.youtubewhitelist.feature.kid.ui.LocalKioskMode
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.degipe.youtubewhitelist.core.data.model.WhitelistItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    viewModel: VideoPlayerViewModel,
    onNavigateBack: () -> Unit,
    onParentAccess: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val exitFullscreen: () -> Unit = {
        fullscreenView?.let { view ->
            (activity?.window?.decorView as? FrameLayout)?.removeView(view)
        }
        fullscreenCallback?.onCustomViewHidden()
        fullscreenView = null
        fullscreenCallback = null
        activity?.let { act ->
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.setDecorFitsSystemWindows(act.window, true)
            WindowInsetsControllerCompat(act.window, act.window.decorView).show(
                WindowInsetsCompat.Type.systemBars()
            )
        }
    }

    BackHandler(enabled = fullscreenView != null) {
        exitFullscreen()
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.onPlaybackStateChanged(false)
            if (fullscreenView != null) exitFullscreen()
        }
    }

    // Nobody touches the remote while the kids watch: keep the screen on while playing.
    DisposableEffect(activity) {
        activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // The queue is done: go back to the list rather than leaving the player's end screen up.
    LaunchedEffect(uiState.queueFinished) {
        if (uiState.queueFinished) onNavigateBack()
    }

    // When overlay appears (sleep timer or time limit), exit fullscreen
    val shouldBlock = uiState.isSleepTimerExpired || uiState.isTimeLimitReached
    LaunchedEffect(shouldBlock) {
        if (shouldBlock && fullscreenView != null) {
            exitFullscreen()
        }
    }

    // TV kiosk: the video fills the screen, with no title bar and no list underneath.
    val kiosk = LocalKioskMode.current

    Scaffold(
        containerColor = if (kiosk) androidx.compose.ui.graphics.Color.Black else MaterialTheme.colorScheme.background,
        topBar = {
            if (!kiosk) TopAppBar(
                title = {
                    Text(
                        text = uiState.videoTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    // Remaining time badge
                    uiState.remainingTimeFormatted?.takeIf { !kiosk }?.let { remaining ->
                        Text(
                            text = "Tempo restante: $remaining",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }

                    // YouTube Player WebView
                    YouTubePlayer(
                        youtubeId = uiState.youtubeId,
                        shouldPause = uiState.isSleepTimerExpired || uiState.isTimeLimitReached,
                        onVideoEnded = { viewModel.onPlaybackFinished() },
                        onEmbedError = { viewModel.onPlaybackFinished() },
                        onPlayingChanged = viewModel::onPlaybackStateChanged,
                        onEnterFullscreen = { view, callback ->
                            fullscreenView = view
                            fullscreenCallback = callback
                            activity?.let { act ->
                                view.setBackgroundColor(android.graphics.Color.BLACK)
                                (act.window.decorView as? FrameLayout)?.addView(
                                    view,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                )
                                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                WindowCompat.setDecorFitsSystemWindows(act.window, false)
                                WindowInsetsControllerCompat(act.window, act.window.decorView).apply {
                                    hide(WindowInsetsCompat.Type.systemBars())
                                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                }
                            }
                        },
                        onExitFullscreen = exitFullscreen,
                        modifier = if (kiosk) Modifier.fillMaxSize() else Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )

                    // Video info + controls
                    if (!kiosk) Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = uiState.videoTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Next/Previous controls
                        if (uiState.siblingVideos.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.playPrevious() },
                                    enabled = uiState.hasPrevious
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SkipPrevious,
                                        contentDescription = "Anterior",
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Text(
                                    text = "${uiState.currentIndex + 1} / ${uiState.siblingVideos.size}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                IconButton(
                                    onClick = { viewModel.playNext() },
                                    enabled = uiState.hasNext
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SkipNext,
                                        contentDescription = "Próximo",
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.setAutoplayEnabled(!uiState.autoplayEnabled) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlaylistPlay,
                                        contentDescription = "Reproduzir próximo automaticamente",
                                        tint = if (uiState.autoplayEnabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Up next list
                    if (!kiosk && uiState.siblingVideos.size > 1) {
                        Text(
                            text = "A seguir",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
                        ) {
                            val filteredSiblings = uiState.siblingVideos
                                .mapIndexed { index, item -> index to item }
                                .filterNot { it.second.youtubeId == uiState.youtubeId }
                            items(filteredSiblings, key = { it.second.id }) { (index, video) ->
                                UpNextCard(
                                    video = video,
                                    onClick = { viewModel.playVideoAt(index) }
                                )
                            }
                        }
                    }
                }
            }

            // Kiosk autoplay toggle (no top bar or controls row on TV)
            if (kiosk) {
                IconButton(
                    onClick = { viewModel.setAutoplayEnabled(!uiState.autoplayEnabled) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlaylistPlay,
                        contentDescription = "Reproduzir próximo automaticamente",
                        tint = if (uiState.autoplayEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.7f)
                        },
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Up-next card during the autoplay countdown
            uiState.nextUp?.let { next ->
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .fillMaxWidth(0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = next.thumbnailUrl,
                            contentDescription = next.title,
                            modifier = Modifier
                                .width(140.dp)
                                .aspectRatio(16f / 9f),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "A seguir",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = next.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { viewModel.confirmNextUp() }) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Reproduzir agora"
                            )
                        }
                        IconButton(onClick = { viewModel.cancelNextUp() }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancelar"
                            )
                        }
                    }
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
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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

@Keep
internal class VideoEndedBridge(
    private val onVideoEnded: () -> Unit,
    private val onEmbedError: () -> Unit,
    private val onPlayingChanged: (Boolean) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onStateChange(state: Int) {
        handler.post { onPlayingChanged(state == 1) }
        // YT.PlayerState.ENDED == 0
        if (state == 0) {
            handler.post { onVideoEnded() }
        }
    }

    @JavascriptInterface
    fun onError(errorCode: Int) {
        handler.post { onEmbedError() }
    }

    @JavascriptInterface
    fun onReady() { }
}

/** Pauses the embedded player; does nothing until the player script has loaded. */
private const val PAUSE_PLAYER_SCRIPT = "if(player && player.pauseVideo) player.pauseVideo();"

/** Unloads the page and destroys the view. A WebView must be out of the view tree by then. */
private fun releasePlayerWebView(webView: WebView) {
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.loadUrl("about:blank")
    webView.stopLoading()
    webView.clearHistory()
    webView.destroy()
}

private fun buildYouTubePlayerHtml(videoId: String, origin: String, showControls: Boolean): String {
    val controls = if (showControls) 1 else 0
    return """
        <!DOCTYPE html>
        <html>
        <style type="text/css">
            html, body {
                height: 100%;
                width: 100%;
                margin: 0;
                padding: 0;
                background-color: #000000;
                overflow: hidden;
                position: fixed;
            }
        </style>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <script defer src="https://www.youtube.com/iframe_api"></script>
        </head>
        <body>
            <div id="player"></div>
        </body>
        <script type="text/javascript">
            var player;
            function onYouTubeIframeAPIReady() {
                player = new YT.Player('player', {
                    height: '100%',
                    width: '100%',
                    videoId: '$videoId',
                    playerVars: {
                        autoplay: 1,
                        controls: $controls,
                        enablejsapi: 1,
                        fs: 1,
                        origin: '$origin',
                        rel: 0,
                        iv_load_policy: 3,
                        modestbranding: 1,
                        playsinline: 1
                    },
                    events: {
                        onReady: function(event) {
                            if (typeof AndroidBridge !== 'undefined') {
                                AndroidBridge.onReady();
                            }
                        },
                        onStateChange: function(event) {
                            // ENDED: stop the player so YouTube never draws its end screen.
                            if (event.data === 0) { try { player.stopVideo(); } catch (e) {} }
                            if (typeof AndroidBridge !== 'undefined') {
                                AndroidBridge.onStateChange(event.data);
                            }
                        },
                        onError: function(event) {
                            if (typeof AndroidBridge !== 'undefined') {
                                AndroidBridge.onError(event.data);
                            }
                        }
                    }
                });
            }
        </script>
        </html>
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YouTubePlayer(
    youtubeId: String,
    shouldPause: Boolean = false,
    onVideoEnded: () -> Unit,
    onEmbedError: () -> Unit = {},
    onPlayingChanged: (Boolean) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    webViewFactory: (Context) -> WebView = ::WebView
) {
    // Once the video ends, cover the player with our own screen so YouTube's end-screen
    // recommendations are never visible, however briefly, before the next video loads.
    var ended by remember(youtubeId) { mutableStateOf(false) }

    Box(modifier = modifier) {
        // One WebView per video. Autoplay, previous/next and the up-next list all switch videos
        // by changing the id, and every new id gets a view of its own while the old one is
        // released. A view cannot be reused for another video: the JavaScript bridge built in
        // the factory is bound to this video's callbacks.
        key(youtubeId) {
            AndroidView(
                factory = { ctx ->
                    webViewFactory(ctx).apply {
                        val origin = "https://${ctx.packageName}"

                        settings.javaScriptEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        addJavascriptInterface(
                            VideoEndedBridge(
                                onVideoEnded = {
                                    ended = true
                                    onVideoEnded()
                                },
                                onEmbedError = onEmbedError,
                                onPlayingChanged = onPlayingChanged
                            ),
                            "AndroidBridge"
                        )

                        webChromeClient = object : WebChromeClient() {
                            override fun getDefaultVideoPoster(): Bitmap? {
                                return super.getDefaultVideoPoster()
                                    ?: Bitmap.createBitmap(1, 1, Bitmap.Config.RGB_565)
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view != null && callback != null) {
                                    onEnterFullscreen(view, callback)
                                }
                            }

                            override fun onHideCustomView() {
                                onExitFullscreen()
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                // Block all navigation to prevent kids from escaping the app
                                // (e.g., "Watch on YouTube" links on embed-disabled videos)
                                return true
                            }
                        }

                        val html = buildYouTubePlayerHtml(youtubeId, origin, showControls = true)
                        loadDataWithBaseURL(origin, html, "text/html", "utf-8", null)
                }
            },
            // Runs right after the view is created and again on every recomposition, so the
            // pause request also reaches a player that was created while playback was blocked.
            update = { webView ->
                if (shouldPause) webView.evaluateJavascript(PAUSE_PLAYER_SCRIPT, null)
            },
            onRelease = ::releasePlayerWebView,
            modifier = Modifier.fillMaxSize()
            )
        }

        if (ended) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Vídeo concluído!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun UpNextCard(video: WhitelistItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = video.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
