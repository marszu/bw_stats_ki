package com.bwstats.mapapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B4D3E),
    onPrimary = Color.White,
    secondary = Color(0xFF3E6373),
    tertiary = Color(0xFFB45309),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6DD5B4),
    onPrimary = Color(0xFF00382B),
    secondary = Color(0xFF9AC5D8),
    tertiary = Color(0xFFFBBF24),
)

@Composable
fun BwStatsMapTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
