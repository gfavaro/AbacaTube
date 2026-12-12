package io.github.degipe.youtubewhitelist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// AbacaTube "Avocado" palette: dark green shell, avocado-flesh accents.
private val AvocadoColorScheme = darkColorScheme(
    primary = Color(0xFF84A942),
    onPrimary = Color(0xFF121712),
    primaryContainer = Color(0xFF2B3A22),
    onPrimaryContainer = Color(0xFFC5E08B),
    secondary = Color(0xFFC5E08B),
    onSecondary = Color(0xFF121712),
    secondaryContainer = Color(0xFF2E3B25),
    onSecondaryContainer = Color(0xFFC5E08B),
    tertiary = Color(0xFF6E473B),
    onTertiary = Color(0xFFF2F5EC),
    background = Color(0xFF121712),
    onBackground = Color(0xFFF2F5EC),
    surface = Color(0xFF1C241B),
    onSurface = Color(0xFFF2F5EC),
    surfaceVariant = Color(0xFF263024),
    onSurfaceVariant = Color(0xFF9DA894),
    surfaceContainerLowest = Color(0xFF0E120E),
    surfaceContainerLow = Color(0xFF171E16),
    surfaceContainer = Color(0xFF1C241B),
    surfaceContainerHigh = Color(0xFF222C20),
    surfaceContainerHighest = Color(0xFF28342A),
    outline = Color(0xFF5E6B58),
    error = Color(0xFFE0877A)
)

@Composable
fun YouTubeWhitelistTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AvocadoColorScheme,
        content = content
    )
}
