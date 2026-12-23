package com.singhsec.pantrypilot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.singhsec.pantrypilot.data.AppSettings
import com.singhsec.pantrypilot.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi") // 1080x1920, Play 9:16
class ScreenshotTest {
    @get:Rule val composeRule = createComposeRule()

    private fun shot(name: String, tab: Tab? = null, content: @Composable () -> Unit) {
        composeRule.setContent {
            PantryTheme("light") {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Scaffold(bottomBar = {
                        if (tab != null) MarketNavBar(selected = tab, onSelect = {})
                    }) { padding -> Box(Modifier.padding(padding)) { content() } }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun onboarding() = shot("01-onboarding") {
        OnboardingScreen(onStarter = {}, onEmpty = {})
    }

    @Test fun home() = shot("02-home-use-first", Tab.HOME) {
        HomeScreen(DemoData.pantry, openListCount = 5, isPro = false,
            onItem = {}, onUseOne = {}, onAutoList = {}, onGoLists = {}, onGoPantry = {})
    }

    @Test fun pantry() = shot("03-pantry", Tab.PANTRY) {
        PantryScreen(DemoData.pantry, isPro = false, onItem = {}, onUseOne = {}, onAdd = {}, onScan = {})
    }

    @Test fun lists() = shot("04-shopping-list", Tab.LISTS) {
        ListsScreen(DemoData.lists, selectedId = 1, items = DemoData.listItems, isPro = true,
            onSelect = {}, onCreateList = { _, _ -> true }, onDeleteList = {}, onAddItem = {},
            onToggle = {}, onDeleteItem = {}, onClearChecked = {}, onAutoList = {},
            onApplyTemplate = {}, onPriceCalc = {})
    }

    @Test fun recipes() = shot("05-recipes", Tab.RECIPES) {
        RecipesScreen(DemoData.recipes, DemoData.pantry, isPro = true,
            onSave = {}, onDelete = {}, onAddMissing = {}, onUpgrade = {})
    }

    @Test fun waste() = shot("06-waste-log") {
        WasteScreen(DemoData.waste, isPro = true, onUpgrade = {})
    }

    @Test fun paywall() = shot("07-pro") {
        PaywallScreen(offers = emptyList(), isPro = false, onBuy = {}, onRestore = {})
    }

    @Test fun addItem() = shot("08-add-item") {
        ItemEditorScreen(initial = DemoData.pantry[0], scannedBarcode = "012345678905",
            onSave = { true }, onDelete = {}, onFinish = { _, _ -> }, onBack = {})
    }

    @Test fun priceCalc() = shot("09-price-compare") { PriceCalcScreen() }

    @Test fun more() = shot("10-settings", Tab.MORE) {
        MoreScreen(AppSettings(onboarded = true), isPro = false,
            onDarkMode = {}, onReminders = {}, onReminderDays = {},
            onExportJson = {}, onExportCsv = {}, onImport = {}, onWaste = {},
            onPriceCalc = {}, onPaywall = {}, onRequestNotifications = {})
    }

    @Test fun homeDark() {
        composeRule.setContent {
            PantryTheme("dark") {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Scaffold(bottomBar = { MarketNavBar(Tab.HOME, {}) }) { padding ->
                        Box(Modifier.padding(padding)) {
                            HomeScreen(DemoData.pantry, openListCount = 5, isPro = true,
                                onItem = {}, onUseOne = {}, onAutoList = {}, onGoLists = {},
                                onGoPantry = {}, onScan = {})
                        }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/12-home-dark.png")
    }


    /** Scanner viewfinder catching a barcode (real overlay, drawn product). */
    @Test fun scanner() = shot("02b-scanner") {
        val p = market()
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Masthead(eyebrow = "Barcode · on-device · free", title = "Scan to stock",
                standfirst = "On-device. Nothing is uploaded.")
            Box(Modifier.fillMaxWidth().weight(1f)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                .background(Color(0xFF0E1F14))) {
                // Product label with barcode, centred in the frame.
                Column(Modifier.align(Alignment.Center).width(210.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .background(Color(0xFFFFF8EE)).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Greek yogurt", fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge, color = Color(0xFF1E2B1F))
                    Canvas(Modifier.fillMaxWidth().height(84.dp)) {
                        val widths = listOf(4f,2f,6f,2f,3f,7f,2f,4f,2f,6f,3f,2f,5f,2f,4f,7f,2f,3f)
                        var x = 6f
                        widths.forEachIndexed { i, wdt ->
                            if (i % 2 == 0) drawRect(Color(0xFF1E2B1F),
                                Offset(x, 0f), Size(wdt * 2.4f, size.height))
                            x += wdt * 2.4f + 5f
                        }
                    }
                    Text("0 12345 67890 5", fontFamily = PlexMono,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1E2B1F))
                }
                ScanFrameOverlay(Modifier.fillMaxSize())
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .background(p.ripe).padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Text("Found · Greek yogurt", color = Color(0xFFFFF8EE),
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
            }
            QuietButton("Cancel", {}, Modifier.fillMaxWidth())
        }
    }

    /** Widget + watch check-off, shown on the phone canvas. */
    @Test fun widgetWatch() = shot("08-widget-watch", Tab.HOME) {
        val p = market()
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Masthead(eyebrow = "Widget · watch", title = "At the store")
            Column(Modifier.fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                .background(p.leafDeep).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("USE FIRST", color = Color(0xFFFFC46B), fontFamily = PlexMono,
                    fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.9.sp)
                listOf("Chicken breast · today" to Color(0xFFFF9E4F),
                    "Greek yogurt · tomorrow" to Color(0xFFFFC46B),
                    "Spinach · 2 days" to Color(0xFF9BD18B)).forEach { (line, dot) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
                        Spacer(Modifier.width(10.dp))
                        Text(line, color = Color(0xFFFFF8EE),
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
                Text("5 on the list", color = Color(0xFFD8E8D2),
                    style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(Modifier.size(238.dp).clip(CircleShape)
                    .background(Color(0xFF0E1F14))
                    .border(3.dp, p.line, CircleShape)
                    .padding(horizontal = 38.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("The list", color = Color(0xFFFFF8EE), fontFamily = NewsreaderHeadline,
                        fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleLarge)
                    DemoData.listItems.take(4).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (item.checked) Icons.Filled.CheckCircle
                                else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.checked) Color(0xFF9BD18B) else Color(0xFFB9C6AC))
                            Spacer(Modifier.width(9.dp))
                            Text(item.name, color = Color.White, maxLines = 1,
                                textDecoration = if (item.checked)
                                    TextDecoration.LineThrough else null,
                                style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Text("Check off on your watch. The list stays in sync.",
                style = MaterialTheme.typography.bodyMedium, color = p.inkSoft)
        }
    }

    /** Large-text pass (1.3x) on the home shelf. */
    @Test fun homeLargeText() {
        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalDensity provides Density(3f, 1.3f)) {
                PantryTheme("light") {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Scaffold(bottomBar = { MarketNavBar(Tab.HOME, {}) }) { padding ->
                            Box(Modifier.padding(padding)) {
                                HomeScreen(DemoData.pantry, openListCount = 5, isPro = false,
                                    onItem = {}, onUseOne = {}, onAutoList = {}, onGoLists = {},
                                    onGoPantry = {}, onScan = {})
                            }
                        }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/13-home-large-text.png")
    }

    /** Watch UI preview at watch size (round). Real Wear screenshots need a watch/emulator. */
    @Test fun watch() {
        composeRule.setContent {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.size(340.dp).clip(CircleShape).background(Color(0xFF0E1F14)).padding(horizontal = 52.dp, vertical = 44.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("The list", color = Color(0xFFFFF8EE), fontFamily = NewsreaderHeadline,
                        fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleLarge)
                    Text("5 TO GET · USE FIRST", color = Color(0xFFFF9E4F),
                        style = MaterialTheme.typography.bodyMedium)
                    DemoData.listItems.take(4).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (item.checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.checked) Color(0xFF9BD18B) else Color(0xFFB9C6AC))
                            Spacer(Modifier.width(10.dp))
                            Text(item.name, color = Color.White,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                                style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Text("Chicken breast · use today", color = Color(0xFFFFC46B),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/11-watch.png")
    }
}
