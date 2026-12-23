package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * PantryLedger design language — "the fresh market shelf".
 * Deep leaf green + warm cream + ripe orange. Serif display type (market
 * signage), humanist sans body, monospace ledger numerals. Expiry urgency is
 * a consistent color language: sprout = fresh, amber = soon, ripe orange =
 * today, clay = expired (warm, never alarm-red panic).
 */
data class MarketPalette(
    val dark: Boolean,
    val cream: Color,       // app background
    val paper: Color,       // raised surface / shelf row
    val paperAlt: Color,    // recessed surface / ticket
    val ink: Color,
    val inkSoft: Color,
    val leaf: Color,        // primary brand green (text/icons on cream)
    val leafDeep: Color,    // hero panels
    val leafButton: Color,
    val onLeafButton: Color,
    val sprout: Color,      // fresh
    val ripe: Color,        // today / primary accent action
    val onRipe: Color,
    val amber: Color,       // soon
    val clay: Color,        // expired
    val line: Color,        // hairlines / shelf planks
)

val LightMarket = MarketPalette(
    dark = false,
    cream = Color(0xFFFFF6E8),
    paper = Color(0xFFFFFDF7),
    paperAlt = Color(0xFFF6EAD2),
    ink = Color(0xFF1D2B1E),
    inkSoft = Color(0xFF5D6C59),
    leaf = Color(0xFF14532D),
    leafDeep = Color(0xFF0B3D22),
    leafButton = Color(0xFF17663C),
    onLeafButton = Color(0xFFFFF6E8),
    sprout = Color(0xFF4C9455),
    ripe = Color(0xFFDE6412),
    onRipe = Color(0xFFFFF8EE),
    amber = Color(0xFFC9820A),
    clay = Color(0xFFB4482A),
    line = Color(0xFFE8DCC2),
)

val DarkMarket = MarketPalette(
    dark = true,
    cream = Color(0xFF0A2013),       // deep green-black, never grey
    paper = Color(0xFF122B1B),
    paperAlt = Color(0xFF0E2416),
    ink = Color(0xFFF2E9D3),
    inkSoft = Color(0xFFB9C6AC),
    leaf = Color(0xFF8FD694),
    leafDeep = Color(0xFF0E3520),
    leafButton = Color(0xFF2E7D4F),
    onLeafButton = Color(0xFFF6EFDB),
    sprout = Color(0xFF8FD694),
    ripe = Color(0xFFFF9E4F),
    onRipe = Color(0xFF3A1E05),
    amber = Color(0xFFFFC46B),
    clay = Color(0xFFFF9270),
    line = Color(0xFF274A34),
)

val LocalMarket = staticCompositionLocalOf { LightMarket }

@Composable
fun market(): MarketPalette = LocalMarket.current

// Legacy names kept for callers outside the UI package.
val LeafGreen = Color(0xFF17663C)
val DeepGreen = Color(0xFF0B3D22)
val Amber = Color(0xFFC9820A)
val ExpiredRed = Color(0xFFB4482A)
val SoonOrange = Color(0xFFDE6412)

private fun scheme(p: MarketPalette): ColorScheme =
    if (!p.dark) lightColorScheme(
        primary = p.leafButton, onPrimary = p.onLeafButton,
        primaryContainer = Color(0xFFDCEEDB), onPrimaryContainer = p.leafDeep,
        secondary = p.ripe, onSecondary = p.onRipe,
        secondaryContainer = Color(0xFFFFE3C2), onSecondaryContainer = Color(0xFF5C2E05),
        tertiary = p.amber, tertiaryContainer = Color(0xFFFFEFC4),
        onTertiaryContainer = Color(0xFF4A3400),
        background = p.cream, onBackground = p.ink,
        surface = p.paper, onSurface = p.ink,
        surfaceVariant = p.paperAlt, onSurfaceVariant = p.inkSoft,
        surfaceContainerLowest = Color.White, surfaceContainerLow = p.paper,
        surfaceContainer = Color(0xFFFAF0DC), surfaceContainerHigh = p.paperAlt,
        surfaceContainerHighest = Color(0xFFEFDFC0),
        outline = Color(0xFFB9AC8C), outlineVariant = p.line,
        error = p.clay, onError = Color.White,
        errorContainer = Color(0xFFF9DED2), onErrorContainer = Color(0xFF5C2412),
    ) else darkColorScheme(
        primary = p.sprout, onPrimary = Color(0xFF0A2E18),
        primaryContainer = Color(0xFF1C4A2E), onPrimaryContainer = Color(0xFFDCEEDB),
        secondary = p.ripe, onSecondary = p.onRipe,
        secondaryContainer = Color(0xFF5C3410), onSecondaryContainer = Color(0xFFFFE3C2),
        tertiary = p.amber, tertiaryContainer = Color(0xFF4A3400),
        onTertiaryContainer = Color(0xFFFFEFC4),
        background = p.cream, onBackground = p.ink,
        surface = p.paper, onSurface = p.ink,
        surfaceVariant = Color(0xFF1A3624), onSurfaceVariant = p.inkSoft,
        surfaceContainerLowest = Color(0xFF07170D), surfaceContainerLow = p.paperAlt,
        surfaceContainer = p.paper, surfaceContainerHigh = Color(0xFF183723),
        surfaceContainerHighest = Color(0xFF1F452C),
        outline = Color(0xFF4A6B52), outlineVariant = p.line,
        error = p.clay, onError = Color(0xFF3A1408),
        errorContainer = Color(0xFF5C2A18), onErrorContainer = Color(0xFFF9DED2),
    )

private val Serif = FontFamily.Serif
private val Sans = FontFamily.SansSerif

/** Serif market-signage display, sans body. Numerals opt into Monospace per-component. */
private val MarketTypography = Typography(
    displayLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 46.sp, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    displaySmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 33.sp, letterSpacing = (-0.3).sp),
    headlineLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 31.sp, letterSpacing = (-0.2).sp),
    headlineMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 27.sp),
    headlineSmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp),
)

private val MarketShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun PantryTheme(darkMode: String = "system", content: @Composable () -> Unit) {
    val dark = when (darkMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val palette = if (dark) DarkMarket else LightMarket
    CompositionLocalProvider(LocalMarket provides palette) {
        MaterialTheme(
            colorScheme = scheme(palette),
            typography = MarketTypography,
            shapes = MarketShapes,
            content = content,
        )
    }
}

// Exposed for the Glance widget (same palette as the app theme).
val LightColorsForWidget = scheme(LightMarket)
val DarkColorsForWidget = scheme(DarkMarket)
