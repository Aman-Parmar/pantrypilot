package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.pantrypilot.R

/**
 * PantryLedger design language — "the fresh market shelf".
 * Deep leaf green + warm cream + ripe orange. Newsreader display, IBM Plex Sans body, IBM Plex Mono ledger numerals. Expiry urgency is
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
    cream = Color(0xFFFFF8EE),
    paper = Color(0xFFFFFDF7),
    paperAlt = Color(0xFFF3E8D2),
    ink = Color(0xFF1E2B1F),
    inkSoft = Color(0xFF5C6B5A),
    leaf = Color(0xFF14532D),
    leafDeep = Color(0xFF14532D),
    leafButton = Color(0xFF14532D),
    onLeafButton = Color(0xFFFFF8EE),
    sprout = Color(0xFF2F6B35),
    ripe = Color(0xFFB94A00),
    onRipe = Color(0xFFFFF8EE),
    amber = Color(0xFF8A5A00),
    clay = Color(0xFFA63A22),
    line = Color(0xFFE3D5B8),
)

val DarkMarket = MarketPalette(
    dark = true,
    cream = Color(0xFF0E1F14),       // deep green-black, never grey
    paper = Color(0xFF142A1B),
    paperAlt = Color(0xFF102417),
    ink = Color(0xFFF3EEDF),
    inkSoft = Color(0xFFB9C6AC),
    leaf = Color(0xFF9BD18B),
    leafDeep = Color(0xFF14532D),
    leafButton = Color(0xFF2E7D4F),
    onLeafButton = Color(0xFFF6EFDB),
    sprout = Color(0xFF9BD18B),
    ripe = Color(0xFFFF9E4F),
    onRipe = Color(0xFF3A1E05),
    amber = Color(0xFFFFC46B),
    clay = Color(0xFFFF9270),
    line = Color(0xFF2A4A34),
)

val LocalMarket = staticCompositionLocalOf { LightMarket }

@Composable
fun market(): MarketPalette = LocalMarket.current

// Legacy names kept for callers outside the UI package.
val LeafGreen = Color(0xFF14532D)
val DeepGreen = Color(0xFF14532D)
val Amber = Color(0xFF8A5A00)
val ExpiredRed = Color(0xFFA63A22)
val SoonOrange = Color(0xFFB94A00)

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

@OptIn(ExperimentalTextApi::class)
private fun newsreader(weight: FontWeight, opsz: Float) = Font(
    R.font.newsreader_var, weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", opsz),
    ),
)

val NewsreaderDisplay = FontFamily(
    newsreader(FontWeight.SemiBold, 40f),
    newsreader(FontWeight.Bold, 40f),
)
val NewsreaderHeadline = FontFamily(
    newsreader(FontWeight.SemiBold, 24f),
    newsreader(FontWeight.Bold, 24f),
)
val PlexSans = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.Bold),
)
val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_medium, FontWeight.SemiBold),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Bold),
)

/** Newsreader display, Plex Sans text, Plex Mono ledger labels/numerals. */
private val MarketTypography = Typography(
    displayLarge = TextStyle(fontFamily = NewsreaderDisplay, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 42.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = "tnum"),
    displayMedium = TextStyle(fontFamily = NewsreaderDisplay, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
    displaySmall = TextStyle(fontFamily = NewsreaderDisplay, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
    headlineLarge = TextStyle(fontFamily = NewsreaderHeadline, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = NewsreaderHeadline, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = NewsreaderHeadline, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
    titleLarge = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 23.sp),
    titleMedium = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = PlexSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.9.sp, fontFeatureSettings = "tnum"),
)

private val MarketShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(20.dp),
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
