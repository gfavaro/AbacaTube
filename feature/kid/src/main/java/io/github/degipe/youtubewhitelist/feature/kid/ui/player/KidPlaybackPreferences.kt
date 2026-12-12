package io.github.degipe.youtubewhitelist.feature.kid.ui.player

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kid-mode playback options that survive restarts:
 * - autoplay the next video when one ends (default on)
 * - play curated playlist episodes in random order (default off)
 */
@Singleton
class KidPlaybackPreferences @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _autoplayNext = MutableStateFlow(prefs.getBoolean(KEY_AUTOPLAY, true))
    val autoplayNext: StateFlow<Boolean> = _autoplayNext.asStateFlow()

    private val _shuffleCurated = MutableStateFlow(prefs.getBoolean(KEY_SHUFFLE, false))
    val shuffleCurated: StateFlow<Boolean> = _shuffleCurated.asStateFlow()

    fun setAutoplayNext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOPLAY, enabled).apply()
        _autoplayNext.value = enabled
    }

    fun setShuffleCurated(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHUFFLE, enabled).apply()
        _shuffleCurated.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "kid_playback"
        const val KEY_AUTOPLAY = "autoplay_next"
        const val KEY_SHUFFLE = "shuffle_curated"
    }
}
