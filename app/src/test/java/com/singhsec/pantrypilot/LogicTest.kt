package com.singhsec.pantrypilot

import com.singhsec.pantrypilot.domain.*
import com.singhsec.pantrypilot.ui.perMonthLine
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

    @Test fun countedUsesProperPlurals() {
        assertEquals("0 items", counted(0, "item"))
        assertEquals("1 item", counted(1, "item"))
        assertEquals("3 items", counted(3, "item"))
        assertEquals("1 missing ingredient", counted(1, "missing ingredient"))
        assertEquals("2 recipes", counted(2, "recipe"))
    }

    @Test fun perMonthEquivalentIsHonest() {
        assertEquals("≈ $1.67/month, billed yearly.", perMonthLine("$19.99/year"))
        assertEquals("Billed yearly.", perMonthLine("price in Play"))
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

    @Test fun priceCompareRejectsMixedFamiliesAndBadInput() {
        // 500 g vs 1 pack is not comparable; negative/NaN never wins.
        assertEquals(-1, cheapestOption(listOf(
            PriceOption("A", 499, 500.0, "g"), PriceOption("B", 50, 1.0, "pack"))))
        assertNull(pricePer100(-100, 500.0, "g"))
        assertNull(pricePer100(499, Double.NaN, "g"))
        assertEquals(50.0, pricePer100(600, 1.0, "dozen")!!, 0.001) // 50c per egg
        assertEquals("per 100 g", pricePerUnitLabel("kg"))
        assertEquals("per 100 ml", pricePerUnitLabel("L"))
        assertEquals("per item", pricePerUnitLabel("item"))
        assertEquals(499L, priceStringToCents("4.99"))
        assertEquals(500L, priceStringToCents("4.999"))
        assertNull(priceStringToCents("-1"))
        assertNull(priceStringToCents("abc"))
    }

    @Test fun useStepAndBuyQtyByUnit() {
        assertEquals(100.0, useStep("g"), 0.001)
        assertEquals(0.1, useStep("kg"), 0.001)
        assertEquals(1.0, useStep("pack"), 0.001)
        assertEquals(500.0, suggestedBuyQty("g", 0.0), 0.001)
        assertEquals(16.0, suggestedBuyQty("fl oz", 0.0), 0.001)
        assertEquals(6.0, suggestedBuyQty("item", 6.0), 0.001)
        assertEquals("0", formatQty(Double.NaN))
    }

    @Test fun autoListSuggestsSensibleQuantitiesAndReplacements() {
        val pantry = listOf(
            PantrySnapshot(1, "Flour", 100.0, "g", "Pantry staples", null, 200.0, 349),
            PantrySnapshot(2, "Milk", 1.0, "bottle", "Dairy & eggs",
                today.minusDays(1).toEpochDay(), 0.0, 429),
            PantrySnapshot(3, "Ancient jam", 1.0, "jar", "Pantry staples",
                today.minusDays(90).toEpochDay(), 0.0, 299)
        )
        val suggestions = autoListSuggestions(pantry, emptySet(), today = today)
        assertEquals(500.0, suggestions.first { it.name == "Flour" }.qty, 0.001)
        assertTrue(suggestions.any { it.name == "Milk" && it.reason.contains("Expired") })
        assertFalse(suggestions.any { it.name == "Ancient jam" })
    }

    @Test fun recipeMatchingIsWholeWord() {
        val (have, missing) = recipeMatch(
            listOf("Egg", "Rice", "Spinach", "Eggs"),
            listOf("Eggplant", "Licorice", "Baby spinach"))
        assertEquals(listOf("Spinach"), have)
        assertEquals(listOf("Egg", "Rice", "Eggs"), missing)
    }
}
