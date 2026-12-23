package com.singhsec.pantrypilot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createComposeRule
import com.singhsec.pantrypilot.data.*
import com.singhsec.pantrypilot.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Compose interaction QA for every screen/flow (Robolectric, no device). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class QaUiTest {
    @get:Rule val rule = createComposeRule()

    // AlertDialog windows never report idle under Robolectric (cursor blink
    // in a separate window), so dialog actions are invoked directly on the
    // semantics node instead of through Espresso-synced actions.
    private fun SemanticsNodeInteraction.clickDirect() {
        fetchSemanticsNode().config[SemanticsActions.OnClick].action?.invoke()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    private fun pumpFrames() {
        repeat(20) {
            rule.mainClock.advanceTimeByFrame()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }
    private fun unregisterIdling(): List<androidx.test.espresso.IdlingResource> {
        val registry = androidx.test.espresso.IdlingRegistry.getInstance()
        val resources = registry.resources.toList()
        resources.forEach { registry.unregister(it) }
        return resources
    }
    private fun restoreIdling(resources: List<androidx.test.espresso.IdlingResource>) {
        val registry = androidx.test.espresso.IdlingRegistry.getInstance()
        resources.forEach { registry.register(it) }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    private fun SemanticsNodeInteraction.setTextDirect(text: String) {
        fetchSemanticsNode().config[SemanticsActions.SetText].action
            ?.invoke(AnnotatedString(text))
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    private fun setScreen(content: @Composable () -> Unit) {
        rule.setContent {
            PantryTheme("light") {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    content()
                }
            }
        }
    }

    private fun item(id: Long, name: String, qty: Double = 1.0, unit: String = "item",
                     location: String = "Fridge", category: String = "Dairy & eggs",
                     expiryOffset: Long? = 5, low: Double = 0.0) = PantryItem(
        id = id, name = name, quantity = qty, unit = unit, location = location,
        category = category,
        expiryEpochDay = expiryOffset?.let { LocalDate.now().plusDays(it).toEpochDay() },
        lowThreshold = low)

    @Test fun onboardingChoices() {
        var starter = false; var empty = false
        setScreen { OnboardingScreen(onStarter = { starter = true }, onEmpty = { empty = true }) }
        rule.onNodeWithText("Know what\nyou have.").assertExists()
        rule.onNodeWithText("Stock my first shelf").performScrollTo().performClick()
        assertTrue(starter)
        rule.onNodeWithText("Skip — start empty").performScrollTo().performClick()
        assertTrue(empty)
    }

    @Test fun homeEmptyAndActions() {
        var scan = false; var auto = false; var lists = false; var pantry = false
        setScreen {
            HomeScreen(emptyList(), openListCount = 0, isPro = false,
                onItem = {}, onUseOne = {}, onAutoList = { auto = true },
                onGoLists = { lists = true }, onGoPantry = { pantry = true },
                onScan = { scan = true })
        }
        rule.onNodeWithText("Your shelves are bare.").assertExists()
        rule.onNodeWithText("No dated items yet.").assertExists()
        rule.onNodeWithText("Auto-build").performClick(); assertTrue(auto)
        rule.onNodeWithText("The list").performClick(); assertTrue(lists)
        rule.onNodeWithText("Stock the shelf").performScrollTo().performClick(); assertTrue(pantry)
    }

    @Test fun homeUseFirstRowActions() {
        var used: PantryItem? = null; var opened: PantryItem? = null
        val milk = item(1, "Milk", qty = 2.0, unit = "bottle", expiryOffset = 1)
        setScreen {
            HomeScreen(listOf(milk, item(2, "Rice", location = "Pantry",
                category = "Pantry staples", expiryOffset = 200)),
                openListCount = 3, isPro = true,
                onItem = { opened = it }, onUseOne = { used = it },
                onAutoList = {}, onGoLists = {}, onGoPantry = {}, onScan = {})
        }
        rule.onNodeWithText("1 item to use in the next 3 days.").assertExists()
        rule.onNodeWithContentDescription("Use 1 bottle of Milk").performScrollTo().performClick()
        assertEquals("Milk", used?.name)
        rule.onNodeWithContentDescription("Milk, 2 bottle", substring = true)
            .performScrollTo().performClick()
        assertEquals("Milk", opened?.name)
    }

    @Test fun pantrySearchFilterAndActions() {
        var add = false; var scan = false
        setScreen {
            PantryScreen(listOf(
                item(1, "Milk"), item(2, "Rice", location = "Pantry", category = "Pantry staples")),
                isPro = false, onItem = {}, onUseOne = {},
                onAdd = { add = true }, onScan = { scan = true })
        }
        rule.onNodeWithText("2 items stocked · free plan holds 50").assertExists()
        rule.onNodeWithText("Search the shelves…").performTextInput("milk")
        rule.mainClock.advanceTimeBy(2000) // let the row exit animation finish
        rule.onNodeWithText("Milk").assertExists()
        rule.onNodeWithText("Rice").assertDoesNotExist()
        rule.onNodeWithText("milk").performTextReplacement("zzz")
        rule.onNodeWithText("Nothing matches.").assertExists()
        rule.onNodeWithText("Add item").performClick(); assertTrue(add)
        rule.onNodeWithText("Scan").performClick(); assertTrue(scan)
    }

    @Test fun pantryEmptyState() {
        setScreen {
            PantryScreen(emptyList(), isPro = true, onItem = {}, onUseOne = {},
                onAdd = {}, onScan = {})
        }
        rule.onNodeWithText("Nothing on the shelves yet.").assertExists()
        rule.onNodeWithText("Add your first item").assertExists()
    }

    @Test fun listsFlow() {
        var added: String? = null; var toggled: ListItem? = null
        var deleted: ListItem? = null; var cleared = false; var auto = false
        val items = listOf(
            ListItem(1, 1, "Bananas", 1.0, "bag", "Produce", 219, false),
            ListItem(2, 1, "Greek yogurt", 2.0, "pack", "Dairy & eggs", 499, false),
            ListItem(3, 1, "Dish soap", 1.0, "bottle", "Household", 379, true))
        setScreen {
            ListsScreen(listOf(ShoppingList(1, "Groceries")), selectedId = 1, items = items,
                isPro = false, onSelect = {}, onCreateList = { _, _ -> true },
                onDeleteList = {}, onAddItem = { added = it }, onToggle = { toggled = it },
                onDeleteItem = { deleted = it }, onClearChecked = { cleared = true },
                onAutoList = { auto = true }, onApplyTemplate = {}, onPriceCalc = {})
        }
        // Open total only: 219 + 2*499 = 1217; checked soap excluded.
        rule.onNodeWithText("$12.17").assertExists()
        rule.onNodeWithText("2 to get · 1 in basket").assertExists()
        rule.onNodeWithText("add an item…").performTextInput("Eggs")
        rule.onNodeWithText("Add").performClick()
        assertEquals("Eggs", added)
        rule.onNodeWithContentDescription("Check off Bananas").performScrollTo().performClick()
        assertEquals("Bananas", toggled?.name)
        rule.onNodeWithContentDescription("Remove Greek yogurt").performScrollTo().performClick()
        assertEquals("Greek yogurt", deleted?.name)
        rule.onNodeWithText("Clear checked").performClick(); assertTrue(cleared)
        rule.onNodeWithText("Auto-add").performClick(); assertTrue(auto)
    }

    @Test fun listsNewListDialogBlockedStaysOpenAndTemplateChips() {
        rule.mainClock.autoAdvance = false // dialog cursor blink never idles
        var applied: ShoppingList? = null; var selected: Long? = null
        val template = ShoppingList(2, "Weekly", isTemplate = true)
        setScreen {
            ListsScreen(listOf(ShoppingList(1, "Groceries"), template), selectedId = 1,
                items = emptyList(), isPro = false, onSelect = { selected = it },
                onCreateList = { _, _ -> false }, // free limit blocks
                onDeleteList = {}, onAddItem = {}, onToggle = {}, onDeleteItem = {},
                onClearChecked = {}, onAutoList = {},
                onApplyTemplate = { applied = it }, onPriceCalc = {})
        }
        rule.onNodeWithText("A blank receipt.").assertExists()
        rule.onNodeWithContentDescription("Use Weekly").performClick()
        assertEquals("Weekly", applied?.name)
        rule.onNodeWithContentDescription("Edit Weekly").performClick()
        assertEquals(2L, selected)
        rule.onNodeWithContentDescription("+ List").clickDirect()
        pumpFrames()
        rule.onNodeWithText("New list").assertExists()
        rule.onNodeWithText("Create").clickDirect()
        pumpFrames()
        // Blocked creation keeps the dialog (and the typed name) alive.
        rule.onNodeWithText("New list").assertExists()
        rule.onNodeWithText("Cancel").clickDirect()
        pumpFrames()
        rule.onNodeWithText("New list").assertDoesNotExist()
    }

    @Test fun listsDeleteConfirm() {
        var deleted: ShoppingList? = null
        setScreen {
            ListsScreen(listOf(ShoppingList(1, "Groceries"), ShoppingList(2, "Party")),
                selectedId = 2, items = emptyList(), isPro = true, onSelect = {},
                onCreateList = { _, _ -> true }, onDeleteList = { deleted = it },
                onAddItem = {}, onToggle = {}, onDeleteItem = {}, onClearChecked = {},
                onAutoList = {}, onApplyTemplate = {}, onPriceCalc = {})
        }
        rule.onNodeWithText("Delete list").performClick()
        rule.onNodeWithText("Delete Party?").assertExists()
        rule.onNodeWithText("Delete").performClick()
        assertEquals("Party", deleted?.name)
    }

    @Test fun recipesFreeGateAndAddMissing() {
        var upgrade = false; var missing: List<String>? = null
        val recipe = Recipe(1, "Omelette", "Eggs\nMilk", "")
        setScreen {
            RecipesScreen(listOf(recipe), listOf(item(1, "Milk")), isPro = false,
                onSave = {}, onDelete = {}, onAddMissing = { missing = it },
                onUpgrade = { upgrade = true })
        }
        rule.onNodeWithText("1 of 2 ingredients in stock").assertExists()
        rule.onNodeWithText("Add 1 missing to list").performScrollTo().performClick()
        assertEquals(listOf("Eggs"), missing)
        rule.onNodeWithText("Save a recipe (Pro)").performScrollTo().performClick()
        assertTrue(upgrade)
    }

    @Test fun recipesCreateEditDelete() {
        rule.mainClock.autoAdvance = false // dialog cursor blink never idles
        var saved: Recipe? = null; var deleted: Recipe? = null
        setScreen {
            RecipesScreen(listOf(Recipe(1, "Soup", "Rice", "")), emptyList(), isPro = true,
                onSave = { saved = it }, onDelete = { deleted = it },
                onAddMissing = {}, onUpgrade = {})
        }
        rule.onNodeWithContentDescription("Delete Soup").clickDirect()
        pumpFrames()
        assertEquals("Soup", deleted?.title)
        rule.onNodeWithText("Save a recipe").clickDirect()
        pumpFrames()
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].setTextDirect("Pancakes")
        fields[1].setTextDirect("Flour\nEggs")
        pumpFrames()
        rule.onNodeWithText("Save").clickDirect()
        pumpFrames()
        assertEquals("Pancakes", saved?.title)
        assertEquals("Flour\nEggs", saved?.ingredients)
    }

    @Test fun wasteFreeGateAndProStats() {
        var upgrade = false
        val waste = listOf(
            WasteEntry(1, "Milk", false, 429, 20000),
            WasteEntry(2, "Cilantro", true, 99, 20001))
        setScreen { WasteScreen(waste, isPro = false, onUpgrade = { upgrade = true }) }
        rule.onNodeWithText("Waste stats are a Pro feature.").assertExists()
        rule.onNodeWithText("See Pro").performClick(); assertTrue(upgrade)
    }

    @Test fun wasteProAndEmpty() {
        val waste = listOf(
            WasteEntry(1, "Milk", false, 429, 20000),
            WasteEntry(2, "Cilantro", true, 99, 20001))
        setScreen { WasteScreen(waste, isPro = true, onUpgrade = {}) }
        rule.onNodeWithText("1 used up").assertExists()
        rule.onNodeWithText("1 thrown").assertExists()
        rule.onNodeWithText("$0.99").assertExists()
    }

    @Test fun priceCalcWinnerAndInvalid() {
        setScreen { PriceCalcScreen() }
        // Default: 4.99/500g vs 7.49/900g -> B wins.
        rule.onNodeWithText("Option B wins.").performScrollTo().assertExists()
        rule.onNodeWithText("4.99").performScrollTo().performTextReplacement("abc")
        rule.onNodeWithText("Option B wins.").assertDoesNotExist()
        rule.onNodeWithText("Enter a price and size").assertExists()
    }

    @Test fun paywallSelectBuyRestoreClose() {
        var bought: String? = null; var restored = false; var closed = false
        setScreen {
            PaywallScreen(offers = emptyList(), isPro = false,
                onBuy = { bought = it.productId }, onRestore = { restored = true },
                onClose = { closed = true })
        }
        rule.onNodeWithText("Barcode scanning").performScrollTo().assertExists()
        // Annual preselected with trial CTA.
        rule.onNodeWithText("Start 7-day free trial").performScrollTo().assertExists()
        rule.onNodeWithContentDescription("Pro Monthly, $3.99/month")
            .performScrollTo().performClick()
        rule.onNodeWithText("Get Pro · $3.99/month").performScrollTo().performClick()
        assertEquals("pantrypilot_pro_monthly", bought)
        rule.onNodeWithText("Restore purchases").performScrollTo().performClick()
        assertTrue(restored)
        rule.onNodeWithContentDescription("Close").performScrollTo().performClick()
        assertTrue(closed)
    }

    @Test fun paywallProActive() {
        setScreen { PaywallScreen(offers = emptyList(), isPro = true, onBuy = {}, onRestore = {}) }
        rule.onNodeWithText("Pro is active on this device. Thank you.")
            .performScrollTo().assertExists()
        rule.onNodeWithText("Start 7-day free trial").assertDoesNotExist()
    }

    @Test fun moreSettingsCallbacks() {
        var dark: String? = null; var reminders: Boolean? = null; var days: Int? = null
        var exportJson = false; var exportCsv = false; var import = false
        var waste = false; var price = false; var paywall = false; var notif = false
        setScreen {
            MoreScreen(AppSettings(onboarded = true), isPro = false,
                onDarkMode = { dark = it },
                onReminders = { reminders = it }, onReminderDays = { days = it },
                onExportJson = { exportJson = true }, onExportCsv = { exportCsv = true },
                onImport = { import = true }, onWaste = { waste = true },
                onPriceCalc = { price = true }, onPaywall = { paywall = true },
                onRequestNotifications = { notif = true })
        }
        rule.onNodeWithContentDescription("PantryLedger Pro").performClick()
        assertTrue(paywall)
        rule.onNodeWithContentDescription("Dark").performScrollTo().performClick()
        assertEquals("dark", dark)
        rule.onNode(isToggleable()).performScrollTo().performClick()
        assertEquals(false, reminders) // was on, toggled off, no permission ask
        assertFalse(notif)
        rule.onNodeWithContentDescription("5 days").performScrollTo().performClick()
        assertEquals(5, days)
        rule.onNodeWithText("Export everything (JSON)").performScrollTo().performClick()
        assertTrue(exportJson)
        rule.onNodeWithText("Export pantry (CSV)").performScrollTo().performClick()
        assertTrue(exportCsv)
        rule.onNodeWithText("Import JSON or CSV").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(import)
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Waste log"))
        rule.onNodeWithText("Waste log")
            .performSemanticsAction(SemanticsActions.OnClick); assertTrue(waste)
        rule.onNodeWithText("Price compare")
            .performSemanticsAction(SemanticsActions.OnClick); assertTrue(price)
    }

    @Test fun editorNewItemSave() {
        var saved: PantryItem? = null; var back = false
        setScreen {
            ItemEditorScreen(initial = null, scannedBarcode = "012345678905",
                onSave = { saved = it; true }, onDelete = {}, onFinish = { _, _ -> },
                onBack = { back = true })
        }
        rule.onNodeWithText("012345678905").assertExists()
        rule.onNodeWithText("Greek yogurt").performTextInput("Eggs")
        // Quantity stepper: 1 -> 2.
        rule.onNodeWithContentDescription("More").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Custom…").performScrollTo().performClick()
        // Fields: name, qty, custom location, price, threshold, notes.
        rule.onAllNodes(hasSetTextAction())[2].performScrollTo().performTextInput("Garage")
        rule.onNodeWithText("No date").performScrollTo().performClick()
        rule.onNodeWithText("Shelve Eggs").performClick()
        assertEquals("Eggs", saved?.name)
        assertEquals(2.0, saved!!.quantity, 0.001)
        assertEquals("Garage", saved?.location)
        assertNull(saved?.expiryEpochDay)
        assertEquals("012345678905", saved?.barcode)
        assertTrue(back)
    }

    @Test fun editorInvalidQuantityBlocksSave() {
        var saved = false
        setScreen {
            ItemEditorScreen(initial = item(1, "Milk", qty = 1.0, unit = "bottle"),
                scannedBarcode = null, onSave = { saved = true; true },
                onDelete = {}, onFinish = { _, _ -> }, onBack = {})
        }
        // Fields: name, qty, price, threshold, notes.
        rule.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextReplacement("abc")
        rule.onNodeWithText("Quantity, threshold and price must be numbers (0 or more).")
            .assertExists()
        rule.onNodeWithText("Shelve Milk").assertIsNotEnabled()
        assertFalse(saved)
    }

    @Test fun editorFinishAndDelete() {
        var finished: Pair<String, Boolean>? = null
        setScreen {
            ItemEditorScreen(initial = item(1, "Milk"), scannedBarcode = null,
                onSave = { true }, onDelete = {},
                onFinish = { it, thrown -> finished = it.name to thrown }, onBack = {})
        }
        rule.onNodeWithText("Thrown away").performScrollTo().performClick()
        assertEquals("Milk" to true, finished)
    }

    @Test fun editorDeleteConfirm() {
        var deleted: PantryItem? = null
        setScreen {
            ItemEditorScreen(initial = item(1, "Milk"), scannedBarcode = null,
                onSave = { true }, onDelete = { deleted = it },
                onFinish = { _, _ -> }, onBack = {})
        }
        rule.onNodeWithContentDescription("Delete item").performScrollTo().performClick()
        rule.onNodeWithText("Delete Milk?").assertExists()
        rule.onNodeWithText("Delete").performClick()
        assertEquals("Milk", deleted?.name)
    }

    @Test fun barcodePermissionDeniedManualPath() {
        var back = false
        setScreen { BarcodeScanScreen(onScanned = {}, onBack = { back = true }) }
        rule.onNodeWithText("Camera permission needed for scanning.").assertExists()
        rule.onNodeWithText("Add manually instead").performClick()
        assertTrue(back)
    }

    @Test fun navBarTabs() {
        var selected: Tab? = null
        setScreen {
            Scaffold(bottomBar = { MarketNavBar(Tab.HOME) { selected = it } }) { padding ->
                Box(Modifier.padding(padding))
            }
        }
        rule.onNodeWithContentDescription("Cook").performClick()
        assertEquals(Tab.RECIPES, selected)
        rule.onNodeWithContentDescription("List").performClick()
        assertEquals(Tab.LISTS, selected)
    }
}
