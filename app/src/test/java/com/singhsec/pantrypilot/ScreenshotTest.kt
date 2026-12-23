package com.singhsec.pantrypilot

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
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
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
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
        HomeScreen(DemoData.pantry, openListCount = 5, isPro = true,
            onItem = {}, onUseOne = {}, onAutoList = {}, onGoLists = {}, onGoPantry = {})
    }

    @Test fun pantry() = shot("03-pantry", Tab.PANTRY) {
        PantryScreen(DemoData.pantry, isPro = true, onItem = {}, onUseOne = {}, onAdd = {}, onScan = {})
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

    /** Watch UI preview at watch size (round). Real Wear screenshots need a watch/emulator. */
    @Test fun watch() {
        composeRule.setContent {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.size(340.dp).clip(CircleShape).background(Color(0xFF0A2013)).padding(horizontal = 52.dp, vertical = 44.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("The list", color = Color(0xFFFFF6E8), fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Text("5 TO GET · USE FIRST", color = Color(0xFFFF9E4F),
                        style = MaterialTheme.typography.bodyMedium)
                    DemoData.listItems.take(4).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (item.checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.checked) Color(0xFF8FD694) else Color(0xFFB9C6AC))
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
