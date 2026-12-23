package com.singhsec.pantrypilot

import com.singhsec.pantrypilot.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExportTest {
    @Test fun csvRoundTripWithCommasAndQuotes() {
        val items = listOf(
            PantryItem(name = "Beans, black", quantity = 2.0, unit = "can", location = "Pantry",
                category = "Pantry staples", expiryEpochDay = 21000, lowThreshold = 1.0,
                barcode = "12345", lastPriceCents = 129, notes = "the \"good\" ones"),
            PantryItem(name = "Milk", quantity = 1.0, unit = "bottle", location = "Fridge",
                category = "Dairy & eggs")
        )
        val parsed = pantryFromCsv(pantryToCsv(items))
        assertEquals(2, parsed.size)
        assertEquals("Beans, black", parsed[0].name)
        assertEquals("the \"good\" ones", parsed[0].notes)
        assertEquals(21000L, parsed[0].expiryEpochDay)
        assertEquals("Milk", parsed[1].name)
        assertNull(parsed[1].expiryEpochDay)
    }

    @Test fun jsonRoundTrip() {
        val json = exportJson(
            pantry = listOf(PantryItem(1, "Rice", 1.0, "bag", "Pantry", "Pantry staples", 21500, 0.0)),
            lists = listOf(ShoppingList(7, "Groceries")),
            listItems = listOf(ListItem(1, 7, "Bananas", 1.0, "bag", "Produce", 219, false)),
            recipes = listOf(Recipe(1, "Soup", "Rice\nStock", "")),
            waste = listOf(WasteEntry(1, "Milk", true, 429, 20800))
        )
        val bundle = importJson(json)
        assertEquals(1, bundle.pantry.size)
        assertEquals("Rice", bundle.pantry[0].name)
        assertEquals(1, bundle.lists.size)
        assertEquals("Bananas", bundle.lists[0].second[0].name)
        assertEquals("Soup", bundle.recipes[0].title)
        assertEquals(429L, bundle.waste[0].valueCents)
    }

    @Test fun importSanitizesUntrustedNumbers() {
        val bundle = importJson(
            "{\"pantry\":[{\"name\":\"Milk\",\"quantity\":-5,\"expiryEpochDay\":-99," +
            "\"lastPriceCents\":-100,\"lowThreshold\":1e20}]," +
            "\"recipes\":[{\"title\":\"\"}],\"waste\":[{\"itemName\":\"X\",\"atEpochDay\":0}]}")
        assertEquals(1, bundle.pantry.size)
        assertEquals(0.0, bundle.pantry[0].quantity, 0.001)
        assertNull(bundle.pantry[0].expiryEpochDay)
        assertNull(bundle.pantry[0].lastPriceCents)
        assertTrue(bundle.pantry[0].lowThreshold <= 1_000_000.0)
        assertTrue(bundle.recipes.isEmpty())
        assertTrue(bundle.waste.isEmpty())
        val csv = pantryFromCsv("name,quantity\nFlour,notanumber\nRice,-2\n")
        assertEquals(1.0, csv[0].quantity, 0.001)
        assertEquals(0.0, csv[1].quantity, 0.001)
    }

    @Test fun csvQuoteInsideUnquotedFieldIsLiteral() {
        val rows = parseCsv("name,notes\nMilk,say \"hi\" ok\n")
        assertEquals("say \"hi\" ok", rows[1][1])
    }
}
