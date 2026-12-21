package io.github.gfavaro.abacatube.feature.kid.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True when the app runs as a kids' TV kiosk: a parent drives it, the kids only watch.
 * Search and the parent lock are hidden, since neither leads anywhere useful on a TV.
 */
val LocalKioskMode = staticCompositionLocalOf { false }
