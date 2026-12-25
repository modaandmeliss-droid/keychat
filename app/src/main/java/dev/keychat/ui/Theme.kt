package dev.keychat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val graphite = darkColorScheme(
    primary = Color(0xFF25E04A),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF143D20),
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFF143D20),
    onSecondaryContainer = Color(0xFF25E04A),
    background = Color(0xFF1C1D1F),
    surface = Color(0xFF1C1D1F),
    surfaceContainerLow = Color(0xFF222325),
    surfaceContainer = Color(0xFF161718),
    surfaceContainerHigh = Color(0xFF292A2D),
    surfaceContainerHighest = Color(0xFF303236),
)

@Composable
fun KeyChatTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = graphite, content = content)
}
