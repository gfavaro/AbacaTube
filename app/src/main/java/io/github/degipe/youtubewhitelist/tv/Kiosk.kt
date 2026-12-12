package io.github.degipe.youtubewhitelist.tv

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import io.github.degipe.youtubewhitelist.BuildConfig

/** A TV with a list URL baked into the build: kids' kiosk mode (no sign-in, search or parent lock). */
fun isKioskBuild(context: Context): Boolean {
    val isTv = (context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)
        ?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    return isTv && BuildConfig.TV_LIST_URL.isNotEmpty()
}
