package com.droidramlab.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LabGreen = Color(0xFF3DDC84)      // Android-зелёный
val LabAmber = Color(0xFFFFB300)      // предупреждения (root/TCG)
val LabRed = Color(0xFFE53935)        // опасные действия
val LabBlue = Color(0xFF448AFF)       // «только гид»
val SurfaceDark = Color(0xFF101418)

private val DarkScheme = darkColorScheme(
    primary = LabGreen,
    secondary = LabAmber,
    error = LabRed,
    background = SurfaceDark,
    surface = Color(0xFF1A2026),
    onBackground = Color(0xFFE8EAED),
    onSurface = Color(0xFFE8EAED),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF00875A),
    secondary = Color(0xFFB27400),
    error = Color(0xFFC62828),
)

@Composable
fun DroidRamLabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content,
    )
}
