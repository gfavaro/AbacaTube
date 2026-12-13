package io.github.degipe.youtubewhitelist.feature.kid.ui.player

import android.content.Context
import android.os.Looper
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * The player must show one video at a time and move on to the next one on its own
 * (autoplay, next/previous, the up-next list). Every switch hands the player a new video id,
 * and the embedded player has to follow: a WebView that was torn down can never play again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class YouTubePlayerTest {

    /** Records what the player asks of its WebView instead of running a real one. */
    private class RecordingWebView(context: Context) : WebView(context) {
        val loadedHtml = mutableListOf<String>()
        val scripts = mutableListOf<String>()
        val bridges = mutableMapOf<String, Any>()
        var destroyed = false

        override fun loadDataWithBaseURL(
            baseUrl: String?,
            data: String,
            mimeType: String?,
            encoding: String?,
            historyUrl: String?
        ) {
            loadedHtml += data
        }

        override fun evaluateJavascript(script: String, resultCallback: ValueCallback<String>?) {
            scripts += script
        }

        override fun loadUrl(url: String) = Unit

        override fun addJavascriptInterface(bridge: Any, name: String) {
            bridges += name to bridge
        }

        override fun stopLoading() = Unit

        override fun clearHistory() = Unit

        override fun destroy() {
            destroyed = true
        }

        /** The bridge the player page calls to report playback events, e.g. "ended". */
        fun bridge(): VideoEndedBridge = bridges.getValue("AndroidBridge") as VideoEndedBridge

        /** The video the player page was built for, e.g. "videoA". */
        fun loadedVideoId(): String =
            loadedHtml.single().substringAfter("videoId: '").substringBefore("'")
    }

    @get:Rule
    val composeRule = createComposeRule()

    private val created = mutableListOf<RecordingWebView>()

    private var videoId by mutableStateOf("videoA")
    private var shouldPause by mutableStateOf(false)
    private var playerShown by mutableStateOf(true)

    private fun showPlayer() {
        composeRule.setContent {
            if (playerShown) {
                YouTubePlayer(
                    youtubeId = videoId,
                    shouldPause = shouldPause,
                    onVideoEnded = {},
                    onPlayingChanged = {},
                    onEnterFullscreen = { _, _ -> },
                    onExitFullscreen = {},
                    webViewFactory = { context ->
                        RecordingWebView(context).also(created::add)
                    }
                )
            }
        }
    }

    @Test
    fun `a new video id loads the new video in a fresh WebView`() {
        showPlayer()
        composeRule.waitForIdle()

        assertThat(created).hasSize(1)
        assertThat(created[0].loadedVideoId()).isEqualTo("videoA")

        videoId = "videoB"
        composeRule.waitForIdle()

        // The old view is released and the new video gets one of its own.
        assertThat(created).hasSize(2)
        assertThat(created[0].destroyed).isTrue()
        assertThat(created[1].destroyed).isFalse()
        assertThat(created[1].loadedVideoId()).isEqualTo("videoB")
    }

    @Test
    fun `several video switches in a row each get their own WebView`() {
        showPlayer()
        composeRule.waitForIdle()

        videoId = "videoB"
        composeRule.waitForIdle()
        videoId = "videoC"
        composeRule.waitForIdle()

        assertThat(created.map { it.loadedVideoId() })
            .containsExactly("videoA", "videoB", "videoC")
            .inOrder()
    }

    @Test
    fun `the same video id keeps its WebView`() {
        showPlayer()
        composeRule.waitForIdle()
        composeRule.waitForIdle()

        assertThat(created).hasSize(1)
        assertThat(created[0].destroyed).isFalse()
    }

    @Test
    fun `playback is paused when the screen should block it`() {
        showPlayer()
        composeRule.waitForIdle()
        assertThat(created[0].scripts).isEmpty()

        shouldPause = true
        composeRule.waitForIdle()

        assertThat(created[0].scripts.last()).contains("pauseVideo")
    }

    @Test
    fun `the ended video is covered until the next one starts`() {
        // Like the phone layout: the player sits in a column and does not fill the screen.
        var videoEnded = false
        composeRule.setContent {
            Column {
                YouTubePlayer(
                    youtubeId = videoId,
                    onVideoEnded = { videoEnded = true },
                    onPlayingChanged = {},
                    onEnterFullscreen = { _, _ -> },
                    onExitFullscreen = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    webViewFactory = { context ->
                        RecordingWebView(context).also(created::add)
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vídeo concluído!").assertDoesNotExist()

        // The embedded player reports the end of the video (YT.PlayerState.ENDED is 0).
        created[0].bridge().onStateChange(0)
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()

        assertThat(videoEnded).isTrue()
        // The cover has to lie over the player, not somewhere else on the screen.
        val cover = composeRule.onNodeWithText("Vídeo concluído!").fetchSemanticsNode().boundsInRoot
        val playerBottom = with(composeRule.density) { 200.dp.toPx() }
        assertThat(cover.center.y).isLessThan(playerBottom)

        videoId = "videoB"
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Vídeo concluído!").assertDoesNotExist()
    }

    @Test
    fun `leaving the player releases its WebView`() {
        showPlayer()
        composeRule.waitForIdle()

        playerShown = false
        composeRule.waitForIdle()

        assertThat(created[0].destroyed).isTrue()
    }
}
