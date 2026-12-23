package com.singhsec.pantrypilot

import com.singhsec.pantrypilot.billing.OfferInfo
import com.singhsec.pantrypilot.billing.Products
import com.singhsec.pantrypilot.billing.grantsPro
import com.singhsec.pantrypilot.domain.*
import com.singhsec.pantrypilot.data.Recipe
import com.singhsec.pantrypilot.ui.priceOptionInput
import com.singhsec.pantrypilot.ui.recipeFromInput
import com.singhsec.pantrypilot.ui.sortOffers
import com.singhsec.pantrypilot.wear.WearSync
import com.singhsec.pantrypilot.wear.parseCheckPayload
import com.singhsec.pantrypilot.data.ListItem
import com.singhsec.pantrypilot.data.PantryItem
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/** Exhaustive functional QA: boundaries and regressions. */
class QaLogicTest {
    private val today = LocalDate.of(2026, 12, 23)
    private fun day(offset: Long) = today.plusDays(offset).toEpochDay()
    private fun snap(id: Long, name: String, qty: Double = 1.0, unit: String = "item",
                     expiry: Long? = null, low: Double = 0.0, price: Long? = null) =
        PantrySnapshot(id, name, qty, unit, "Other", expiry, low, price)

    @Test fun expiryBoundariesEveryBranch() {
        assertEquals(-1L, daysUntil(day(-1), today))
        assertNull(daysUntil(null, today))
        assertEquals(ExpiryStatus.EXPIRED, expiryStatus(day(-30), today = today))
        assertEquals(ExpiryStatus.SOON, expiryStatus(day(1), today = today))
        assertEquals(ExpiryStatus.SOON, expiryStatus(day(7), soonDays = 7, today = today))
        assertEquals(ExpiryStatus.OK, expiryStatus(day(8), soonDays = 7, today = today))
        assertEquals(ExpiryStatus.OK, expiryStatus(day(1), soonDays = 0, today = today))
        assertEquals("No date", expiryLabel(null, today))
        assertEquals("Expired 2 days ago", expiryLabel(day(-2), today))
        assertEquals("Expired yesterday", expiryLabel(day(-1), today))
        assertEquals("Use today", expiryLabel(day(0), today))
        assertEquals("Use in 30 days", expiryLabel(day(30), today))
        assertEquals("Good for 31 days", expiryLabel(day(31), today))
        // Leap day / year boundary epoch math.
        val leap = LocalDate.of(2028, 2, 28)
        assertEquals(2L, daysUntil(LocalDate.of(2028, 3, 1).toEpochDay(), leap))
        assertEquals(1L, daysUntil(LocalDate.of(2027, 1, 1).toEpochDay(), LocalDate.of(2026, 12, 31)))
    }

    @Test fun datePickerUtcConversionIsZoneIndependent() {
        for (d in listOf(
            LocalDate.of(2026, 3, 8),   // US DST spring forward
            LocalDate.of(2026, 11, 1),  // US DST fall back
            LocalDate.of(2028, 2, 29),  // leap day
            LocalDate.of(2026, 12, 23))) {
            assertEquals(d.toEpochDay(), epochDayFromUtcMillis(utcMillisFromEpochDay(d.toEpochDay())))
        }
    }

    @Test fun shelfLifeEveryCategoryAndLocation() {
        for (cat in CATEGORIES + "Unknown") for (loc in LOCATIONS + "Garage") {
            val days = suggestedShelfLifeDays(cat, loc)
            assertTrue("$cat/$loc=$days", days in 3..365)
            if (loc == "Freezer") assertTrue(days >= 90)
            if (loc == "Fridge") assertTrue(days in 3..21)
        }
        assertEquals(3, suggestedShelfLifeDays("Meat & seafood", "Fridge"))
        assertEquals(365, suggestedShelfLifeDays("Household", "Pantry"))
        assertEquals(30, suggestedShelfLifeDays("Unknown", "Garage"))
    }

    @Test fun conversionsAndPricingEdges() {
        assertEquals(16.0, convertUnit(1.0, "lb", "oz")!!, 0.001)
        assertEquals(1000.0, convertUnit(1.0, "L", "ml")!!, 0.001)
        assertEquals(0.0, convertUnit(0.0, "kg", "g")!!, 0.001)
        assertNull(convertUnit(1.0, "g", "ml"))
        assertNull(convertUnit(1.0, "can", "jar"))
        assertNull(pricePer100(499, 0.0, "g"))
        assertNull(pricePer100(499, -1.0, "g"))
        assertNull(pricePer100(null, 500.0, "g"))
        assertEquals(0.0, pricePer100(0, 500.0, "g")!!, 0.001)
        // Tie keeps the first; empty and all-invalid have no winner.
        assertEquals(0, cheapestOption(listOf(
            PriceOption("A", 100, 100.0, "g"), PriceOption("B", 200, 200.0, "g"))))
        assertEquals(-1, cheapestOption(emptyList()))
        assertEquals(-1, cheapestOption(listOf(PriceOption("A", -5, 100.0, "g"))))
        assertEquals(-1, cheapestOption(listOf(
            PriceOption("A", 100, 1.0, "dozen"), PriceOption("B", 10, 1.0, "item"))))
        // Free option wins.
        assertEquals(1, cheapestOption(listOf(
            PriceOption("A", 100, 100.0, "g"), PriceOption("B", 0, 100.0, "g"))))
    }

    @Test fun priceParsing() {
        assertEquals(499L, priceStringToCents(" 4.99 "))
        assertEquals(499L, priceStringToCents("4,99"))
        assertEquals(499L, priceStringToCents("$4.99"))
        assertEquals(99L, priceStringToCents(".99"))
        assertEquals(0L, priceStringToCents("0"))
        assertNull(priceStringToCents(""))
        assertNull(priceStringToCents("1e20"))
        assertNull(priceStringToCents("99999999"))
        assertNull(priceStringToCents("NaN"))
        assertNull(priceStringToCents("Infinity"))
    }

    @Test fun formattingIsLocaleIndependent() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY) // decimal comma locale
            assertEquals("1.5", formatQty(1.5))
            assertEquals("0.25", formatQty(0.25))
            assertEquals("2", formatQty(2.0))
            assertEquals("0", formatQty(Double.POSITIVE_INFINITY))
            assertEquals("-$1.23", formatMoney(-123))
            assertEquals("$0.00", formatMoney(0))
            assertEquals("$1000.00", formatMoney(100000))
        } finally { Locale.setDefault(previous) }
    }

    @Test fun estimatedTotalRoundsOnceAndSkipsChecked() {
        // 199c x 0.5 twice = 199c; per-item truncation would give 198c.
        assertEquals(199L, estimatedTotalCents(listOf(
            Triple(199L, 0.5, false), Triple(199L, 0.5, false))))
        assertEquals(0L, estimatedTotalCents(listOf(Triple(199L, 1.0, true))))
        assertEquals(0L, estimatedTotalCents(listOf(
            Triple(null, 1.0, false), Triple(-5L, 1.0, false),
            Triple(100L, Double.NaN, false), Triple(100L, 0.0, false))))
        assertEquals(0L, estimatedTotalCents(emptyList()))
    }

    @Test fun autoListEdges() {
        val pantry = listOf(
            snap(1, "Empty jar", qty = 0.0, unit = "jar"),               // out of stock, no threshold
            snap(2, "Soon milk", expiry = day(2), price = 429),           // window edge
            snap(3, "Later milk", expiry = day(3)),                       // outside window
            snap(4, "Old cheese", expiry = day(-3)),                      // window edge
            snap(5, "Ancient cheese", expiry = day(-4)),                  // too old
            snap(6, "No date rice", expiry = null),
            snap(7, "Dup milk", qty = 0.0), snap(8, "dup  Milk", qty = 0.0) // dedupe
        )
        val names = autoListSuggestions(pantry, emptySet(), today = today).map { it.name }
        assertEquals(listOf("Empty jar", "Soon milk", "Old cheese", "Dup milk"), names)
        val soon = autoListSuggestions(pantry, emptySet(), today = today)
            .first { it.name == "Soon milk" }
        assertEquals(429L, soon.estPriceCents)
        assertTrue(autoListSuggestions(emptyList(), emptySet(), today = today).isEmpty())
        // Already-on-list matching is normalized.
        assertTrue(autoListSuggestions(listOf(snap(1, "Milk", qty = 0.0)),
            setOf("milk"), today = today).isEmpty())
    }

    @Test fun recipePluralsAndDiacritics() {
        val (have, missing) = recipeMatch(
            listOf("Tomatoes", "Berries", "Crème fraîche", "Eggs", "Glass noodles"),
            listOf("Tomato", "Berry", "Creme fraiche", "Egg", "Glass noodle"))
        assertEquals(5, have.size); assertTrue(missing.isEmpty())
        val (h2, m2) = recipeMatch(listOf("", "  ", "Saffron"), listOf("Rice"))
        assertTrue(h2.isEmpty()); assertEquals(listOf("Saffron"), m2)
        assertEquals("creme brulee", normalizeName("  Crème   Brûlée "))
    }

    @Test fun wasteEdges() {
        assertEquals(0, wasteStats(listOf(true to 100L)).usedPercent)
        assertEquals(100, wasteStats(listOf(false to 100L)).usedPercent)
        assertEquals(67, wasteStats(listOf(false to null, false to null, true to null)).usedPercent)
        // Negative imported values never subtract from thrown value.
        assertEquals(0L, wasteStats(listOf(true to -500L)).thrownValueCents)
    }

    @Test fun gatingRules() {
        assertFalse(pantryAddBlocked(isPro = false, currentCount = 49, limit = 50, merging = false))
        assertTrue(pantryAddBlocked(isPro = false, currentCount = 50, limit = 50, merging = false))
        assertFalse(pantryAddBlocked(isPro = false, currentCount = 500, limit = 50, merging = true))
        assertFalse(pantryAddBlocked(isPro = true, currentCount = 500, limit = 50, merging = false))
        assertFalse(listCreateBlocked(false, 0, 1, isTemplate = false))
        assertTrue(listCreateBlocked(false, 1, 1, isTemplate = false))
        assertTrue(listCreateBlocked(false, 0, 1, isTemplate = true))
        assertFalse(listCreateBlocked(true, 9, 1, isTemplate = true))
    }

    @Test fun useOneAndMerge() {
        assertEquals(1.0, useOneRemaining(2.0, "item")!!, 0.001)
        assertNull(useOneRemaining(1.0, "item"))
        assertNull(useOneRemaining(0.0, "item"))
        assertEquals(400.0, useOneRemaining(500.0, "g")!!, 0.001)
        assertNull(useOneRemaining(50.0, "g"))
        val m = mergeFields(2.0, day(10), null, 499, 1.0, day(3), "123", null)
        assertEquals(3.0, m.quantity, 0.001)
        assertEquals(day(3), m.expiryEpochDay)
        assertEquals("123", m.barcode)
        assertEquals(499L, m.lastPriceCents)
        val m2 = mergeFields(1.0, null, "999", null, 1.0, null, "123", 100)
        assertEquals("999", m2.barcode); assertNull(m2.expiryEpochDay)
    }

    @Test fun listResolutionAndDedupe() {
        val lists = listOf(1L to false, 2L to true, 3L to false)
        assertEquals(2L, resolveListId(lists, 2L))       // template being edited
        assertEquals(1L, resolveListId(lists, 99L))      // stale id falls back
        assertEquals(1L, resolveListId(lists, null))
        assertEquals(1L, realListId(lists, 2L))          // template never targets watch
        assertEquals(3L, realListId(lists, 3L))
        assertNull(resolveListId(emptyList(), 1L))
        assertNull(realListId(listOf(2L to true), 2L))
        assertEquals(listOf("Eggs", "Milk"),
            namesToAdd(listOf(" Eggs ", "eggs", "", "Milk", "Rice"), setOf("rice")))
    }

    @Test fun reminderAndUseFirstSelection() {
        val pantry = listOf(
            snap(1, "Expired recent", expiry = day(-3)),
            snap(2, "Expired ancient", expiry = day(-30)),
            snap(3, "Due in 2", expiry = day(2)),
            snap(4, "Due in 5", expiry = day(5)),
            snap(5, "Low eggs", qty = 1.0, low = 6.0),
            snap(6, "Low and expiring", qty = 1.0, low = 6.0, expiry = day(1)),
            snap(7, "No date", expiry = null)
        )
        val sel = reminderSelection(pantry, daysBefore = 2, today = today)
        assertEquals(listOf("Expired recent", "Low and expiring", "Due in 2"),
            sel.expiring.map { it.name })
        assertEquals(listOf("Low eggs"), sel.low.map { it.name })
        val widget = useFirstItems(pantry, withinDays = 7, limit = 4, today = today)
        assertEquals(listOf("Expired ancient", "Expired recent", "Low and expiring", "Due in 2"),
            widget.map { it.name })
        assertTrue(useFirstItems(emptyList(), today = today).isEmpty())
    }

    @Test fun canonicalNames() {
        assertEquals("kg", canonicalUnit(" KG "))
        assertEquals("L", canonicalUnit("l"))
        assertEquals("fl oz", canonicalUnit("FL OZ"))
        assertEquals("crate", canonicalUnit(" crate "))
        assertEquals("Fridge", canonicalLocation("fridge"))
        assertEquals("Garage", canonicalLocation("Garage"))
        assertEquals("Dairy & eggs", canonicalCategory("dairy & eggs"))
        assertEquals("Other", canonicalCategory("other"))
    }

    @Test fun billingEntitlementRule() {
        assertTrue(grantsPro(listOf(Products.MONTHLY), purchased = true))
        assertTrue(grantsPro(listOf(Products.ANNUAL), purchased = true))
        assertTrue(grantsPro(listOf(Products.LIFETIME), purchased = true))
        assertFalse(grantsPro(listOf(Products.ANNUAL), purchased = false)) // pending
        assertFalse(grantsPro(listOf("someone_elses_product"), purchased = true))
        assertFalse(grantsPro(emptyList(), purchased = true))
    }

    @Test fun offerSortingAndPriceInput() {
        val offers = listOf(
            OfferInfo(Products.LIFETIME, "Lifetime", "$39.99", null, false),
            OfferInfo("unknown_product", "?", "$1", null, false),
            OfferInfo(Products.MONTHLY, "Monthly", "$3.99", "t", true),
            OfferInfo(Products.ANNUAL, "Annual", "$19.99", "t", true, hasFreeTrial = true))
        assertEquals(listOf(Products.ANNUAL, Products.MONTHLY, Products.LIFETIME, "unknown_product"),
            sortOffers(offers).map { it.productId })
        assertNotNull(priceOptionInput("A", "4,99", "500", "g"))
        assertNull(priceOptionInput("A", "abc", "500", "g"))
        assertNull(priceOptionInput("A", "4.99", "0", "g"))
        assertNull(priceOptionInput("A", "4.99", "-5", "g"))
        assertNull(priceOptionInput("A", "-1", "500", "g"))
    }

    @Test fun wearPayloadEncoding() {
        val items = listOf(
            ListItem(1, 1, "Milk\twhole\n2%", 1.5, "bottle", "Dairy & eggs", null, false),
            ListItem(2, 1, "Eggs", 6.0, "item", "Dairy & eggs", null, true))
        val encoded = WearSync.encodeListItems(items)
        assertEquals("1\tMilk whole 2%\t1.5\tbottle\t0\n2\tEggs\t6\titem\t1", encoded)
        assertEquals("", WearSync.encodeListItems(emptyList()))
        val pantry = (1..10).map {
            PantryItem(it.toLong(), "Item $it", 1.0, "item", "Fridge", "Other",
                expiryEpochDay = LocalDate.now().plusDays(it - 1L).toEpochDay())
        } + PantryItem(99, "Far future", 1.0, "item", "Pantry", "Other",
            expiryEpochDay = LocalDate.now().plusDays(90).toEpochDay())
        val expiring = WearSync.encodeExpiring(pantry).lines()
        assertEquals(8, expiring.size) // capped, far future excluded
        assertTrue(expiring.first().startsWith("Item 1\t"))
    }

    @Test fun checkPayloadParsing() {
        assertEquals(Triple(7L, true, "Milk: oat"), parseCheckPayload("7:1:Milk: oat"))
        assertEquals(Triple(7L, false, ""), parseCheckPayload("7:0:"))
        assertEquals(Triple(7L, false, ""), parseCheckPayload("7"))
        assertNull(parseCheckPayload("abc:1:Milk"))
        assertNull(parseCheckPayload(""))
    }

    @Test fun recipeFromInputMapping() {
        val blank = recipeFromInput(Recipe(title = ""), "  ", "Flour\nEggs", "note")
        assertEquals("Untitled", blank.title)
        assertEquals("Flour\nEggs", blank.ingredients)
        val edit = recipeFromInput(Recipe(id = 7, title = "Soup"), " Stew ", "Rice", "")
        assertEquals(7L, edit.id)
        assertEquals("Stew", edit.title)
    }

    @Test fun aisleAndCountedEdges() {
        assertEquals(0, aisleOrder("Produce"))
        assertTrue(aisleOrder("Unknown") > aisleOrder("Other"))
        assertEquals("1 day", counted(1, "day"))
        assertEquals("-1 items", counted(-1, "item"))
    }
}
