package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LeafGreen = Color(0xFF1B7A43)
val DeepGreen = Color(0xFF14532D)
val Amber = Color(0xFFF59E0B)
val ExpiredRed = Color(0xFFC62828)
val SoonOrange = Color(0xFFBF360C) // white chip text stays >= 4.5:1

private val LightColors = lightColorScheme(
    primary = LeafGreen, onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2E2), onPrimaryContainer = DeepGreen,
    secondary = Color(0xFF8A6D00), secondaryContainer = Color(0xFFFFF0C2),
    background = Color(0xFFFFFBF2), surface = Color(0xFFFFFBF2),
    surfaceVariant = Color(0xFFF0EBDD), error = ExpiredRed,
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFF6E8),
    surfaceContainer = Color(0xFFF7EFDD), surfaceContainerHigh = Color(0xFFF0E6D2),
    surfaceContainerHighest = Color(0xFFEADFC8), onSurface = Color(0xFF1C2A1E),
    onSurfaceVariant = Color(0xFF4A5A4E), outline = Color(0xFF8A9A8E)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BD79B), onPrimary = Color(0xFF06301A),
    primaryContainer = Color(0xFF14532D), onPrimaryContainer = Color(0xFFD9F2E2),
    secondary = Color(0xFFFFD54F), secondaryContainer = Color(0xFF4A3A00),
    background = Color(0xFF101510), surface = Color(0xFF101510),
    surfaceVariant = Color(0xFF232B23), error = Color(0xFFFF8A80),
    surfaceContainerLowest = Color(0xFF0B0F0B), surfaceContainerLow = Color(0xFF161D16),
    surfaceContainer = Color(0xFF1C251C), surfaceContainerHigh = Color(0xFF232E23),
    surfaceContainerHighest = Color(0xFF2B382B), onSurface = Color(0xFFE4EFE4),
    onSurfaceVariant = Color(0xFFB9C9BB), outline = Color(0xFF5F7263)
)

@Composable
fun PantryTheme(darkMode: String = "system", content: @Composable () -> Unit) {
    val dark = when (darkMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

// Exposed for the Glance widget (same palette as the app theme).
val LightColorsForWidget = LightColors
val DarkColorsForWidget = DarkColors
