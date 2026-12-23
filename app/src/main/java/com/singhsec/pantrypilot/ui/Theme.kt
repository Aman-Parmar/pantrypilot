package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LeafGreen = Color(0xFF1B7A43)
val DeepGreen = Color(0xFF14532D)
val Amber = Color(0xFFF59E0B)
val ExpiredRed = Color(0xFFC62828)
val SoonOrange = Color(0xFFE65100)

private val LightColors = lightColorScheme(
    primary = LeafGreen, onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2E2), onPrimaryContainer = DeepGreen,
    secondary = Color(0xFF8A6D00), secondaryContainer = Color(0xFFFFF0C2),
    background = Color(0xFFFFFBF2), surface = Color(0xFFFFFBF2),
    surfaceVariant = Color(0xFFF0EBDD), error = ExpiredRed
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BD79B), onPrimary = Color(0xFF06301A),
    primaryContainer = Color(0xFF14532D), onPrimaryContainer = Color(0xFFD9F2E2),
    secondary = Color(0xFFFFD54F), secondaryContainer = Color(0xFF4A3A00),
    background = Color(0xFF101510), surface = Color(0xFF101510),
    surfaceVariant = Color(0xFF232B23), error = Color(0xFFFF8A80)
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
