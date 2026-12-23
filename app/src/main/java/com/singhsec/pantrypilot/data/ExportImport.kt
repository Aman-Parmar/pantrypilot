package com.singhsec.pantrypilot.data

import org.json.JSONArray
import org.json.JSONObject

/** Hand-rolled CSV/JSON export+import. Export is always free, never paywalled. */

fun pantryToCsv(items: List<PantryItem>): String {
    val sb = StringBuilder("name,quantity,unit,location,category,expiry_epoch_day,low_threshold,barcode,last_price_cents,notes\n")
    for (i in items) {
        sb.append(listOf(i.name, i.quantity.toString(), i.unit, i.location, i.category,
            i.expiryEpochDay?.toString() ?: "", i.lowThreshold.toString(), i.barcode ?: "",
            i.lastPriceCents?.toString() ?: "", i.notes).joinToString(",") { csvEscape(it) }).append('\n')
    }
    return sb.toString()
}

fun csvEscape(s: String): String =
    if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s

fun parseCsv(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>(); var field = StringBuilder(); var inQuotes = false
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { field.append('"'); i++ }
            c == '"' && (inQuotes || field.isEmpty()) -> inQuotes = !inQuotes
            !inQuotes && c == ',' -> { row += field.toString(); field = StringBuilder() }
            !inQuotes && (c == '\n' || c == '\r') -> {
                if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                row += field.toString(); field = StringBuilder()
                if (row.any { it.isNotBlank() }) rows += row
                row = mutableListOf()
            }
            else -> field.append(c)
        }
        i++
    }
    if (field.isNotEmpty() || row.isNotEmpty()) { row += field.toString(); if (row.any { it.isNotBlank() }) rows += row }
    return rows
}

/** Imported files are untrusted: clamp numbers to sane finite ranges. */
internal fun saneQty(v: Double, fallback: Double = 1.0): Double =
    if (v.isFinite()) v.coerceIn(0.0, 1_000_000.0) else fallback
internal fun saneCents(v: Long?): Long? = v?.takeIf { it in 0..100_000_000L }
internal fun saneEpochDay(v: Long?): Long? = v?.takeIf { it in 0..100_000L }

fun pantryFromCsv(text: String): List<PantryItem> {
    val rows = parseCsv(text)
    if (rows.isEmpty()) return emptyList()
    val header = rows.first().map { it.trim().lowercase() }
    val start = if (header.contains("name")) 1 else 0
    fun col(r: List<String>, name: String, fallback: Int): String {
        val idx = header.indexOf(name)
        return r.getOrElse(if (idx >= 0) idx else fallback) { "" }.trim()
    }
    return rows.drop(start).mapNotNull { r ->
        val name = col(r, "name", 0); if (name.isBlank()) return@mapNotNull null
        PantryItem(
            name = name,
            quantity = saneQty(col(r, "quantity", 1).toDoubleOrNull() ?: 1.0),
            unit = col(r, "unit", 2).ifBlank { "item" },
            location = col(r, "location", 3).ifBlank { "Pantry" },
            category = col(r, "category", 4).ifBlank { "Other" },
            expiryEpochDay = saneEpochDay(col(r, "expiry_epoch_day", 5).toLongOrNull()),
            lowThreshold = saneQty(col(r, "low_threshold", 6).toDoubleOrNull() ?: 0.0, 0.0),
            barcode = col(r, "barcode", 7).ifBlank { null },
            lastPriceCents = saneCents(col(r, "last_price_cents", 8).toLongOrNull()),
            notes = col(r, "notes", 9)
        )
    }
}

fun exportJson(
    pantry: List<PantryItem>, lists: List<ShoppingList>, listItems: List<ListItem>,
    recipes: List<Recipe>, waste: List<WasteEntry>
): String {
    val root = JSONObject()
    root.put("app", "PantryLedger"); root.put("version", 1)
    root.put("pantry", JSONArray().apply { pantry.forEach { i -> put(JSONObject().apply {
        put("name", i.name); put("quantity", i.quantity); put("unit", i.unit)
        put("location", i.location); put("category", i.category)
        i.expiryEpochDay?.let { put("expiryEpochDay", it) }
        put("lowThreshold", i.lowThreshold); i.barcode?.let { put("barcode", it) }
        i.lastPriceCents?.let { put("lastPriceCents", it) }; put("notes", i.notes)
    }) } })
    root.put("lists", JSONArray().apply { lists.forEach { l -> put(JSONObject().apply {
        put("id", l.id); put("name", l.name); put("isTemplate", l.isTemplate)
    }) } })
    root.put("listItems", JSONArray().apply { listItems.forEach { i -> put(JSONObject().apply {
        put("listId", i.listId); put("name", i.name); put("quantity", i.quantity)
        put("unit", i.unit); put("category", i.category)
        i.priceCents?.let { put("priceCents", it) }; put("checked", i.checked)
    }) } })
    root.put("recipes", JSONArray().apply { recipes.forEach { r -> put(JSONObject().apply {
        put("title", r.title); put("ingredients", r.ingredients); put("notes", r.notes)
    }) } })
    root.put("waste", JSONArray().apply { waste.forEach { w -> put(JSONObject().apply {
        put("itemName", w.itemName); put("thrownAway", w.thrownAway)
        w.valueCents?.let { put("valueCents", it) }; put("atEpochDay", w.atEpochDay)
    }) } })
    return root.toString(2)
}

data class ImportBundle(
    val pantry: List<PantryItem>, val lists: List<Pair<ShoppingList, List<ListItem>>>,
    val recipes: List<Recipe>, val waste: List<WasteEntry>
)

fun importJson(text: String): ImportBundle {
    val root = JSONObject(text)
    val pantry = mutableListOf<PantryItem>()
    root.optJSONArray("pantry")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i)
            pantry += PantryItem(
                name = o.optString("name"), quantity = saneQty(o.optDouble("quantity", 1.0)),
                unit = o.optString("unit", "item").ifBlank { "item" },
                location = o.optString("location", "Pantry").ifBlank { "Pantry" },
                category = o.optString("category", "Other").ifBlank { "Other" },
                expiryEpochDay = saneEpochDay(if (o.has("expiryEpochDay")) o.optLong("expiryEpochDay") else null),
                lowThreshold = saneQty(o.optDouble("lowThreshold", 0.0), 0.0),
                barcode = o.optString("barcode").ifBlank { null },
                lastPriceCents = saneCents(if (o.has("lastPriceCents")) o.optLong("lastPriceCents") else null),
                notes = o.optString("notes"))
        }
    }
    val itemsByList = mutableMapOf<Long, MutableList<ListItem>>()
    root.optJSONArray("listItems")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i)
            val lid = o.optLong("listId")
            itemsByList.getOrPut(lid) { mutableListOf() } += ListItem(
                listId = 0, name = o.optString("name"), quantity = saneQty(o.optDouble("quantity", 1.0)),
                unit = o.optString("unit", "item").ifBlank { "item" },
                category = o.optString("category", "Other").ifBlank { "Other" },
                priceCents = saneCents(if (o.has("priceCents")) o.optLong("priceCents") else null),
                checked = o.optBoolean("checked"))
        }
    }
    val lists = mutableListOf<Pair<ShoppingList, List<ListItem>>>()
    root.optJSONArray("lists")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i)
            lists += ShoppingList(name = o.optString("name", "List").ifBlank { "List" },
                isTemplate = o.optBoolean("isTemplate")) to
                (itemsByList[o.optLong("id")] ?: emptyList()).filter { it.name.isNotBlank() }
        }
    }
    val recipes = mutableListOf<Recipe>()
    root.optJSONArray("recipes")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i)
            recipes += Recipe(title = o.optString("title"), ingredients = o.optString("ingredients"), notes = o.optString("notes"))
        }
    }
    val waste = mutableListOf<WasteEntry>()
    root.optJSONArray("waste")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i)
            waste += WasteEntry(itemName = o.optString("itemName"), thrownAway = o.optBoolean("thrownAway"),
                valueCents = if (o.has("valueCents")) o.optLong("valueCents") else null,
                atEpochDay = o.optLong("atEpochDay"))
        }
    }
    return ImportBundle(
        pantry.filter { it.name.isNotBlank() }, lists,
        recipes.filter { it.title.isNotBlank() },
        waste.filter { it.itemName.isNotBlank() && it.atEpochDay in 1..100_000L })
}
