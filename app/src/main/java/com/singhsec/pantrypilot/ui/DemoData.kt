package com.singhsec.pantrypilot.ui

import com.singhsec.pantrypilot.data.*
import java.time.LocalDate

/** Seeded demo pantry for screenshots and first-run preview. Fictional household data. */
object DemoData {
    private fun day(offset: Long) = LocalDate.now().plusDays(offset).toEpochDay()
    val pantry = listOf(
        PantryItem(1, "Greek yogurt", 2.0, "pack", "Fridge", "Dairy & eggs", day(1), 1.0, lastPriceCents = 499),
        PantryItem(2, "Chicken breast", 1.0, "pack", "Fridge", "Meat & seafood", day(0), 1.0, lastPriceCents = 899),
        PantryItem(3, "Spinach", 1.0, "bag", "Fridge", "Produce", day(2), 0.0, lastPriceCents = 349),
        PantryItem(4, "Milk", 1.0, "bottle", "Fridge", "Dairy & eggs", day(4), 1.0, lastPriceCents = 429),
        PantryItem(5, "Sourdough loaf", 1.0, "item", "Counter", "Bakery", day(3), 0.0, lastPriceCents = 650),
        PantryItem(6, "Cheddar", 1.0, "pack", "Fridge", "Dairy & eggs", day(12), 0.0, lastPriceCents = 575),
        PantryItem(7, "Frozen peas", 2.0, "bag", "Freezer", "Frozen", day(60), 1.0, lastPriceCents = 199),
        PantryItem(8, "Basmati rice", 1.0, "bag", "Pantry", "Pantry staples", day(240), 0.0, lastPriceCents = 899),
        PantryItem(9, "Pasta", 3.0, "box", "Pantry", "Pantry staples", day(300), 1.0, lastPriceCents = 179),
        PantryItem(10, "Canned tomatoes", 4.0, "can", "Pantry", "Pantry staples", day(400), 2.0, lastPriceCents = 129),
        PantryItem(11, "Olive oil", 1.0, "bottle", "Pantry", "Pantry staples", day(180), 0.0, lastPriceCents = 1099),
        PantryItem(12, "Eggs", 6.0, "item", "Fridge", "Dairy & eggs", day(9), 6.0, lastPriceCents = 599),
        PantryItem(13, "Leftover soup", 1.0, "jar", "Fridge", "Other", day(-1), 0.0)
    )
    val lists = listOf(ShoppingList(1, "Groceries"), ShoppingList(2, "Weekly staples", isTemplate = true))
    val listItems = listOf(
        ListItem(1, 1, "Bananas", 1.0, "bag", "Produce", 219, false),
        ListItem(2, 1, "Greek yogurt", 2.0, "pack", "Dairy & eggs", 499, false),
        ListItem(3, 1, "Chicken breast", 1.0, "pack", "Meat & seafood", 899, false),
        ListItem(4, 1, "Dish soap", 1.0, "bottle", "Household", 379, true),
        ListItem(5, 1, "Coffee beans", 1.0, "bag", "Drinks", 1299, false),
        ListItem(6, 1, "Tortillas", 1.0, "pack", "Bakery", 299, false)
    )
    val recipes = listOf(
        Recipe(1, "Chicken spinach pasta", "Chicken breast\nSpinach\nPasta\nOlive oil\nParmesan", "Weeknight staple."),
        Recipe(2, "Tomato rice soup", "Canned tomatoes\nBasmati rice\nOnion\nVegetable stock", ""),
        Recipe(3, "Yogurt parfait", "Greek yogurt\nGranola\nHoney", "")
    )
    val waste = listOf(
        WasteEntry(1, "Milk", false, 429, day(-3)),
        WasteEntry(2, "Bread", false, 650, day(-5)),
        WasteEntry(3, "Cilantro", true, 99, day(-2)),
        WasteEntry(4, "Yogurt", false, 499, day(-8)),
        WasteEntry(5, "Spinach", false, 349, day(-9)),
        WasteEntry(6, "Leftover rice", true, 200, day(-12))
    )
}
