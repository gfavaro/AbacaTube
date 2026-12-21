package io.github.gfavaro.abacatube

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.gfavaro.abacatube.core.data.sleep.SleepTimerManager
import androidx.compose.runtime.CompositionLocalProvider
import io.github.gfavaro.abacatube.feature.kid.ui.LocalKioskMode
import io.github.gfavaro.abacatube.navigation.AppNavigation
import io.github.gfavaro.abacatube.tv.isKioskBuild
import io.github.gfavaro.abacatube.ui.theme.AbacaTubeTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var sleepTimerManager: SleepTimerManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val kiosk = isKioskBuild(this)
        setContent {
            CompositionLocalProvider(LocalKioskMode provides kiosk) {
                AbacaTubeTheme {
                    AppNavigation(sleepTimerManager = sleepTimerManager)
                }
            }
        }
    }
}
