package com.singhsec.pantrypilot.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/** Pure logic: expiry math, units, pricing, auto-list, recipes, waste. Unit-tested. */

enum class ExpiryStatus { EXPIRED, TODAY, SOON, OK, NONE }

fun daysUntil(expiryEpochDay: Long?, today: LocalDate = LocalDate.now()): Long? =
    expiryEpochDay?.let { ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(it)) }

fun expiryStatus(expiryEpochDay: Long?, soonDays: Int = 3, today: LocalDate = LocalDate.now()): ExpiryStatus {
    val d = daysUntil(expiryEpochDay, today) ?: return ExpiryStatus.NONE
    return when {
        d < 0 -> ExpiryStatus.EXPIRED
        d == 0L -> ExpiryStatus.TODAY
        d <= soonDays -> ExpiryStatus.SOON
        else -> ExpiryStatus.OK
    }
}

fun expiryLabel(expiryEpochDay: Long?, today: LocalDate = LocalDate.now()): String {
    val d = daysUntil(expiryEpochDay, today) ?: return "No date"
    return when {
        d < -1 -> "Expired ${-d} days ago"
        d == -1L -> "Expired yesterday"
        d == 0L -> "Use today"
        d == 1L -> "Use tomorrow"
        d <= 30 -> "Use in $d days"
        else -> "Good for $d days"
    }
}

val LOCATIONS = listOf("Fridge", "Freezer", "Pantry", "Counter", "Cellar")
val CATEGORIES = listOf(
    "Produce", "Dairy & eggs", "Meat & seafood", "Bakery", "Frozen",
    "Pantry staples", "Drinks", "Snacks", "Household", "Other"
)
val UNITS = listOf("item", "pack", "g", "kg", "oz", "lb", "ml", "L", "fl oz", "can", "jar", "bottle", "box", "bag", "dozen")

/**
 * Typical shelf-life suggestions in days, by category + location.
 * These are rough household estimates to pre-fill a date the user can edit —
 * the printed package date always wins. Labelled as estimates in the UI.
 */
fun suggestedShelfLifeDays(category: String, location: String): Int {
    val base = when (category) {
        "Produce" -> 7
        "Dairy & eggs" -> 14
        "Meat & seafood" -> 3
        "Bakery" -> 5
        "Frozen" -> 90
        "Pantry staples" -> 180
        "Drinks" -> 30
        "Snacks" -> 60
        "Household" -> 365
        else -> 30
    }
    return when (location) {
        "Freezer" -> maxOf(base, 90)
        "Fridge" -> minOf(base, 21).coerceAtLeast(3)
        else -> base
    }
}

/** Convert quantity between compatible units; null if incompatible. */
fun convertUnit(qty: Double, from: String, to: String): Double? {
    if (from == to) return qty
    val grams = mapOf("g" to 1.0, "kg" to 1000.0, "oz" to 28.349523125, "lb" to 453.59237)
    val ml = mapOf("ml" to 1.0, "L" to 1000.0, "fl oz" to 29.5735295625)
    fun conv(table: Map<String, Double>): Double? {
        val f = table[from] ?: return null
        val t = table[to] ?: return null
        return qty * f / t
    }
    return conv(grams) ?: conv(ml)
}

/** Price per 100 base units (100 g / 100 ml) or per item; null if unknown. */
fun pricePer100(priceCents: Long?, qty: Double, unit: String): Double? {
    if (priceCents == null || qty <= 0) return null
    val inBase = convertUnit(qty, unit, "g") ?: convertUnit(qty, unit, "ml")
    return if (inBase != null && inBase > 0) priceCents / inBase * 100.0
    else priceCents / qty // per item/pack/etc.
}

data class PriceOption(val label: String, val priceCents: Long, val qty: Double, val unit: String)

/** Returns index of cheapest per-unit option, or -1 if not comparable. */
fun cheapestOption(options: List<PriceOption>): Int {
    var best = -1; var bestVal = Double.MAX_VALUE
    options.forEachIndexed { i, o ->
        val v = pricePer100(o.priceCents, o.qty, o.unit) ?: return@forEachIndexed
        if (v < bestVal) { bestVal = v; best = i }
    }
    return best
}

fun formatMoney(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val a = kotlin.math.abs(cents)
    return "$sign$${a / 100}.${(a % 100).toString().padStart(2, '0')}"
}

fun formatQty(qty: Double): String =
    if (qty == qty.roundToLong().toDouble()) qty.roundToLong().toString()
    else ("%.2f".format(qty)).trimEnd('0').trimEnd('.')

fun normalizeName(name: String): String =
    name.trim().lowercase().replace(Regex("\\s+"), " ")

/** Duplicate-merge key: same normalized name + unit + location merges quantities. */
fun mergeKey(name: String, unit: String, location: String): String =
    "${normalizeName(name)}|${unit.lowercase()}|${location.lowercase()}"

data class PantrySnapshot(
    val id: Long, val name: String, val qty: Double, val unit: String,
    val category: String, val expiryEpochDay: Long?, val lowThreshold: Double,
    val lastPriceCents: Long?
)

fun isLowStock(item: PantrySnapshot): Boolean =
    item.lowThreshold > 0 && item.qty <= item.lowThreshold

/**
 * Auto shopping list: low-stock items plus staples expiring within [expiringDays]
 * (so a replacement is bought before the current one is gone). Names already on
 * the list are skipped. Returns suggested list entries.
 */
data class AutoSuggestion(val name: String, val qty: Double, val unit: String,
                          val category: String, val reason: String, val estPriceCents: Long?)

fun autoListSuggestions(
    pantry: List<PantrySnapshot>,
    alreadyOnList: Set<String>,
    expiringDays: Int = 2,
    today: LocalDate = LocalDate.now()
): List<AutoSuggestion> {
    val out = mutableListOf<AutoSuggestion>()
    for (item in pantry) {
        if (normalizeName(item.name) in alreadyOnList) continue
        val d = daysUntil(item.expiryEpochDay, today)
        when {
            isLowStock(item) -> out += AutoSuggestion(
                item.name, 1.0, item.unit, item.category,
                if (item.qty <= 0) "Out of stock" else "Low stock (${formatQty(item.qty)} ${item.unit} left)",
                item.lastPriceCents)
            d != null && d in 0..expiringDays.toLong() && item.qty > 0 -> out += AutoSuggestion(
                item.name, 1.0, item.unit, item.category,
                "Expiring ${expiryLabel(item.expiryEpochDay, today).lowercase()} — buy replacement",
                item.lastPriceCents)
        }
    }
    return out.distinctBy { normalizeName(it.name) }
}

/** Recipe-lite matching: ingredient present if a pantry item name contains it (or vice versa). */
fun recipeMatch(ingredients: List<String>, pantryNames: List<String>): Pair<List<String>, List<String>> {
    val normPantry = pantryNames.map { normalizeName(it) }
    val have = mutableListOf<String>(); val missing = mutableListOf<String>()
    for (ing in ingredients.map { it.trim() }.filter { it.isNotEmpty() }) {
        val n = normalizeName(ing)
        val found = normPantry.any { it == n || it.contains(n) || n.contains(it) }
        if (found) have += ing else missing += ing
    }
    return have to missing
}

data class WasteStats(val usedCount: Int, val thrownCount: Int, val thrownValueCents: Long) {
    val total: Int get() = usedCount + thrownCount
    /** Share used rather than thrown, 0..100; null when no data. */
    val usedPercent: Int? get() = if (total == 0) null else (usedCount * 100.0 / total).roundToLong().toInt()
}

fun wasteStats(entries: List<Pair<Boolean, Long?>>): WasteStats {
    // (thrownAway, valueCents)
    val thrown = entries.filter { it.first }
    return WasteStats(
        usedCount = entries.count { !it.first },
        thrownCount = thrown.size,
        thrownValueCents = thrown.sumOf { it.second ?: 0L }
    )
}

/** Aisle order for grouping a shopping list by category. */
fun aisleOrder(category: String): Int {
    val order = listOf("Produce", "Bakery", "Dairy & eggs", "Meat & seafood", "Frozen",
        "Pantry staples", "Snacks", "Drinks", "Household", "Other")
    val i = order.indexOf(category)
    return if (i >= 0) i else order.size
}
