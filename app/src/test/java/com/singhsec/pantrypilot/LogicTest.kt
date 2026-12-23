package com.singhsec.pantrypilot

import com.singhsec.pantrypilot.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LogicTest {
    private val today = LocalDate.of(2026, 12, 23)

    @Test fun expiryMath() {
        assertEquals(ExpiryStatus.EXPIRED, expiryStatus(today.minusDays(1).toEpochDay(), today = today))
        assertEquals(ExpiryStatus.TODAY, expiryStatus(today.toEpochDay(), today = today))
        assertEquals(ExpiryStatus.SOON, expiryStatus(today.plusDays(3).toEpochDay(), today = today))
        assertEquals(ExpiryStatus.OK, expiryStatus(today.plusDays(4).toEpochDay(), today = today))
        assertEquals(ExpiryStatus.NONE, expiryStatus(null, today = today))
        assertEquals("Use tomorrow", expiryLabel(today.plusDays(1).toEpochDay(), today))
        assertEquals("Expired 5 days ago", expiryLabel(today.minusDays(5).toEpochDay(), today))
    }

    @Test fun shelfLifeSuggestionsAreBounded() {
        assertTrue(suggestedShelfLifeDays("Meat & seafood", "Fridge") <= 7)
        assertTrue(suggestedShelfLifeDays("Frozen", "Freezer") >= 90)
        assertTrue(suggestedShelfLifeDays("Pantry staples", "Pantry") >= 90)
        assertTrue(suggestedShelfLifeDays("Dairy & eggs", "Fridge") in 3..21)
    }

    @Test fun unitConversions() {
        assertEquals(1000.0, convertUnit(1.0, "kg", "g")!!, 0.001)
        assertEquals(0.45359237, convertUnit(1.0, "lb", "kg")!!, 0.0001)
        assertEquals(29.5735, convertUnit(1.0, "fl oz", "ml")!!, 0.001)
        assertNull(convertUnit(1.0, "item", "g"))
        assertEquals(2.0, convertUnit(2.0, "pack", "pack")!!, 0.001)
    }

    @Test fun pricePerUnitAndCheapest() {
        // $4.99 / 500g = 99.8c per 100g ; $7.49 / 900g = 83.2c per 100g -> B wins
        val a = PriceOption("A", 499, 500.0, "g")
        val b = PriceOption("B", 749, 900.0, "g")
        assertEquals(99.8, pricePer100(a.priceCents, a.qty, a.unit)!!, 0.1)
        assertEquals(1, cheapestOption(listOf(a, b)))
        assertEquals("$4.99", formatMoney(499))
        assertEquals("$0.05", formatMoney(5))
    }

    @Test fun lowStockAndAutoList() {
        val pantry = listOf(
            PantrySnapshot(1, "Milk", 1.0, "bottle", "Dairy & eggs", today.plusDays(10).toEpochDay(), 1.0, 429),
            PantrySnapshot(2, "Rice", 5.0, "bag", "Pantry staples", today.plusDays(200).toEpochDay(), 1.0, 899),
            PantrySnapshot(3, "Yogurt", 2.0, "pack", "Dairy & eggs", today.plusDays(1).toEpochDay(), 0.0, 499),
            PantrySnapshot(4, "Eggs", 0.0, "item", "Dairy & eggs", null, 6.0, 599)
        )
        assertTrue(isLowStock(pantry[0]))
        assertFalse(isLowStock(pantry[1]))
        val suggestions = autoListSuggestions(pantry, alreadyOnList = setOf("eggs"), today = today)
        val names = suggestions.map { it.name }
        assertEquals(listOf("Milk", "Yogurt"), names)
        assertTrue(suggestions.first { it.name == "Yogurt" }.reason.contains("Expiring"))
    }

    @Test fun recipeMatching() {
        val (have, missing) = recipeMatch(
            listOf("Chicken breast", "Spinach", "Parmesan"),
            listOf("Chicken breast", "Baby spinach", "Pasta"))
        assertEquals(listOf("Chicken breast", "Spinach"), have)
        assertEquals(listOf("Parmesan"), missing)
    }

    @Test fun wasteStatsMath() {
        val stats = wasteStats(listOf(false to 429L, false to null, true to 99L, true to 200L))
        assertEquals(2, stats.usedCount)
        assertEquals(2, stats.thrownCount)
        assertEquals(299L, stats.thrownValueCents)
        assertEquals(50, stats.usedPercent)
        assertNull(wasteStats(emptyList()).usedPercent)
    }

    @Test fun duplicateMergeKeyNormalizes() {
        assertEquals(mergeKey(" Greek  Yogurt ", "Pack", "FRIDGE"),
            mergeKey("greek yogurt", "pack", "fridge"))
        assertNotEquals(mergeKey("Milk", "bottle", "Fridge"), mergeKey("Milk", "bottle", "Pantry"))
    }

    @Test fun aisleOrderPutsProduceFirst() {
        assertTrue(aisleOrder("Produce") < aisleOrder("Frozen"))
        assertTrue(aisleOrder("Frozen") < aisleOrder("Household"))
    }
}
