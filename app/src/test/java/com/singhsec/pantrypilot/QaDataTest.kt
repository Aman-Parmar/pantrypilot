package com.singhsec.pantrypilot

import android.content.Context
import androidx.room.Room
import com.singhsec.pantrypilot.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Room DAOs, settings persistence, export/import corruption handling. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QaDataTest {
    private lateinit var db: PantryDatabase
    private lateinit var context: Context

    @Before fun setUp() {
        context = org.robolectric.RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, PantryDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun tearDown() = db.close()

    @Test fun pantryCrudOrderingAndBarcode() = runBlocking {
        val noDate = db.pantry().insert(PantryItem(name = "Rice"))
        val soon = db.pantry().insert(PantryItem(name = "Milk", expiryEpochDay = 21000, barcode = "111"))
        val expired = db.pantry().insert(PantryItem(name = "Old yogurt", expiryEpochDay = 20000, barcode = "111"))
        assertEquals(3, db.pantry().count())
        // Soonest expiry first, no-date last.
        assertEquals(listOf(expired, soon, noDate), db.pantry().observeAll().first().map { it.id })
        // Duplicate barcodes: earliest expiry wins deterministically.
        assertEquals(expired, db.pantry().byBarcode("111")!!.id)
        assertNull(db.pantry().byBarcode("nope"))
        val milk = db.pantry().allOnce().first { it.id == soon }
        db.pantry().update(milk.copy(quantity = 0.0))
        assertEquals(0.0, db.pantry().allOnce().first { it.id == soon }.quantity, 0.001)
        db.pantry().delete(milk)
        assertEquals(2, db.pantry().count())
    }

    @Test fun listsCascadeClearCheckedAndOrdering() = runBlocking {
        val groceries = db.lists().insertList(ShoppingList(name = "Groceries"))
        val template = db.lists().insertList(ShoppingList(name = "Weekly", isTemplate = true))
        // Real lists sort before templates.
        assertEquals(listOf(groceries, template), db.lists().observeLists().first().map { it.id })
        db.lists().insertItem(ListItem(listId = groceries, name = "Zucchini", checked = true, sortOrder = 0))
        db.lists().insertItem(ListItem(listId = groceries, name = "Apples", sortOrder = 2))
        db.lists().insertItem(ListItem(listId = groceries, name = "Bread", sortOrder = 1))
        db.lists().insertItem(ListItem(listId = template, name = "Template milk"))
        // Unchecked first by sortOrder, checked last.
        assertEquals(listOf("Bread", "Apples", "Zucchini"),
            db.lists().observeItems(groceries).first().map { it.name })
        val bread = db.lists().observeItems(groceries).first().first()
        db.lists().updateItem(bread.copy(checked = true))
        db.lists().clearChecked(groceries)
        assertEquals(listOf("Apples"), db.lists().observeItems(groceries).first().map { it.name })
        // Deleting a list cascades to its items only.
        db.lists().deleteList(ShoppingList(id = groceries, name = "Groceries"))
        assertTrue(db.lists().observeItems(groceries).first().isEmpty())
        assertEquals(1, db.lists().observeItems(template).first().size)
        // Rename via update.
        db.lists().updateList(ShoppingList(id = template, name = "Monthly", isTemplate = true))
        assertEquals("Monthly", db.lists().allListsOnce().single().name)
    }

    @Test fun recipesAndWasteOrdering() = runBlocking {
        db.recipes().insert(Recipe(title = "Soup", ingredients = "Rice"))
        db.recipes().insert(Recipe(title = "Apple pie", ingredients = "Apples"))
        assertEquals(listOf("Apple pie", "Soup"), db.recipes().observeAll().first().map { it.title })
        val soup = db.recipes().allOnce().first { it.title == "Soup" }
        db.recipes().update(soup.copy(ingredients = "Rice\nStock"))
        assertEquals("Rice\nStock", db.recipes().allOnce().first { it.id == soup.id }.ingredients)
        db.recipes().delete(soup)
        assertEquals(1, db.recipes().allOnce().size)

        db.waste().insert(WasteEntry(itemName = "Milk", thrownAway = true, valueCents = 100, atEpochDay = 20000))
        db.waste().insert(WasteEntry(itemName = "Bread", thrownAway = false, atEpochDay = 20100))
        assertEquals(listOf("Bread", "Milk"), db.waste().observeAll().first().map { it.itemName })
        val milk = db.waste().allOnce().first { it.itemName == "Milk" }
        db.waste().delete(milk)
        assertEquals(1, db.waste().allOnce().size)
    }

    @Test fun settingsDefaultsAndPersistence() = runBlocking {
        val store = SettingsStore(context)
        val defaults = store.settings.first()
        assertFalse(defaults.onboarded)
        assertEquals("system", defaults.darkMode)
        assertTrue(defaults.remindersEnabled)
        assertEquals(2, defaults.reminderDaysBefore)
        assertFalse(defaults.proCached)
        store.setOnboarded(true); store.setDarkMode("dark"); store.setReminders(false)
        store.setReminderDays(5); store.setProCached(true)
        val saved = store.settings.first()
        assertTrue(saved.onboarded); assertEquals("dark", saved.darkMode)
        assertFalse(saved.remindersEnabled); assertEquals(5, saved.reminderDaysBefore)
        assertTrue(saved.proCached)
        // Pro lapse path: cache flips back off.
        store.setProCached(false)
        assertFalse(store.settings.first().proCached)
    }

    @Test fun csvFormulaInjectionAndCrAndPhoto() {
        val items = listOf(
            PantryItem(name = "=2+5", quantity = 1.0, notes = "@SUM(A1:A9)",
                photoUri = "content://media/1"),
            PantryItem(name = "-leading", quantity = 1.0, notes = "line\rbreak"))
        val csv = pantryToCsv(items)
        assertTrue(csv.contains("'=2+5"))
        assertTrue(csv.contains("'@SUM"))
        val parsed = pantryFromCsv(csv)
        assertEquals("=2+5", parsed[0].name)
        assertEquals("@SUM(A1:A9)", parsed[0].notes)
        assertEquals("content://media/1", parsed[0].photoUri)
        assertEquals("-leading", parsed[1].name)
        assertEquals("line\rbreak", parsed[1].notes)
    }

    @Test fun csvBomCrlfReorderedAndHeaderless() {
        val bom = pantryFromCsv("\uFEFFname,quantity,unit\r\nMilk,2,KG\r\n\r\n,5,item\r\n")
        assertEquals(1, bom.size)
        assertEquals("Milk", bom[0].name)
        assertEquals("kg", bom[0].unit) // canonicalized
        val reordered = pantryFromCsv("unit,quantity,name,location\nbottle,3,Milk,fridge\n")
        assertEquals("Milk", reordered[0].name)
        assertEquals(3.0, reordered[0].quantity, 0.001)
        assertEquals("Fridge", reordered[0].location)
        val headerless = pantryFromCsv("Rice,2,bag,Pantry,Pantry staples\n")
        assertEquals("Rice", headerless[0].name)
        assertEquals("bag", headerless[0].unit)
        assertTrue(pantryFromCsv("").isEmpty())
        assertTrue(pantryFromCsv("name,quantity\n").isEmpty())
    }

    @Test fun jsonRoundTripPreservesEverything() {
        val json = exportJson(
            pantry = listOf(PantryItem(name = "Milk", quantity = 1.5, unit = "bottle",
                location = "Fridge", category = "Dairy & eggs", expiryEpochDay = 21000,
                lowThreshold = 1.0, barcode = "111", photoUri = "content://m/2",
                lastPriceCents = 429, notes = "oat")),
            lists = listOf(ShoppingList(7, "Groceries"), ShoppingList(8, "Weekly", isTemplate = true)),
            listItems = listOf(
                ListItem(1, 7, "Bananas", 1.0, "bag", "Produce", 219, false, sortOrder = 3),
                ListItem(2, 8, "Milk", 2.0, "bottle", "Dairy & eggs", null, true, sortOrder = 0),
                ListItem(3, 999, "Orphan", 1.0, "item", "Other", null, false)),
            recipes = listOf(Recipe(title = "Soup", ingredients = "Rice\nStock", notes = "hot")),
            waste = listOf(WasteEntry(itemName = "Bread", thrownAway = false, valueCents = 650, atEpochDay = 20800)))
        val bundle = importJson(json)
        val milk = bundle.pantry.single()
        assertEquals("content://m/2", milk.photoUri)
        assertEquals("111", milk.barcode)
        assertEquals(1.5, milk.quantity, 0.001)
        assertEquals(2, bundle.lists.size)
        assertTrue(bundle.lists[1].first.isTemplate)
        assertEquals(3, bundle.lists[0].second.single().sortOrder)
        assertTrue(bundle.lists[1].second.single().checked)
        // Orphan list items (unknown list id) are dropped, not crashed on.
        assertEquals(2, bundle.lists.sumOf { it.second.size })
        assertEquals("hot", bundle.recipes.single().notes)
        assertEquals(650L, bundle.waste.single().valueCents)
    }

    @Test fun corruptedImportHandling() {
        // Non-object entries are skipped; valid siblings still import.
        val bundle = importJson(
            """{"pantry":[42,"junk",{"name":" Milk ","unit":"KG","location":"fridge"}],
               "lists":[{"id":1,"name":""},{"name":"Real"}],
               "recipes":[null,{"title":" Soup "}],
               "waste":[{"itemName":"X","valueCents":-50,"atEpochDay":20800},
                        {"itemName":"Y","valueCents":999999999,"atEpochDay":20800}]}""")
        assertEquals(1, bundle.pantry.size)
        assertEquals("Milk", bundle.pantry[0].name)
        assertEquals("kg", bundle.pantry[0].unit)
        assertEquals("Fridge", bundle.pantry[0].location)
        assertEquals("List", bundle.lists[0].first.name)
        assertEquals("Soup", bundle.recipes.single().title)
        assertNull(bundle.waste[0].valueCents)
        assertNull(bundle.waste[1].valueCents)
        // Empty / missing sections are fine.
        val empty = importJson("{}")
        assertTrue(empty.pantry.isEmpty() && empty.lists.isEmpty())
        // Garbage is rejected loudly (ViewModel turns this into a message).
        try {
            importJson("not json at all")
            fail("expected JSONException")
        } catch (_: JSONException) { }
        try {
            importJson("[1,2,3]")
            fail("expected JSONException for non-object root")
        } catch (_: JSONException) { }
    }
}
