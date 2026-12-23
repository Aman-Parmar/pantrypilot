package com.singhsec.pantrypilot.data

import com.singhsec.pantrypilot.domain.canonicalCategory
import com.singhsec.pantrypilot.domain.canonicalLocation
import com.singhsec.pantrypilot.domain.canonicalUnit
import org.json.JSONArray
import org.json.JSONObject

/** Hand-rolled CSV/JSON export+import. Export is always free, never paywalled. */

fun pantryToCsv(items: List<PantryItem>): String {
    val sb = StringBuilder("name,quantity,unit,location,category,expiry_epoch_day,low_threshold,barcode,last_price_cents,notes,photo_uri\n")
    for (i in items) {
        sb.append(listOf(i.name, i.quantity.toString(), i.unit, i.location, i.category,
            i.expiryEpochDay?.toString() ?: "", i.lowThreshold.toString(), i.barcode ?: "",
            i.lastPriceCents?.toString() ?: "", i.notes, i.photoUri ?: "")
            .joinToString(",") { csvEscape(it) }).append('\n')
    }
    return sb.toString()
}

fun csvEscape(raw: String): String {
    // Spreadsheet formula injection: a leading =,+,-,@ would execute when
    // the CSV is opened in a spreadsheet. Prefix an apostrophe (stripped
    // again on import) so the cell stays text.
    val s = if (raw.trimStart().firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r'))
        "'" + raw else raw
    return if (s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r'))
        "\"" + s.replace("\"", "\"\"") + "\"" else s
}

internal fun csvUnescape(s: String): String =
    if (s.length > 1 && s[0] == '\'' && s[1] in listOf('=', '+', '-', '@', '\t', '\r'))
        s.drop(1) else s

fun parseCsv(rawText: String): List<List<String>> {
    val text = rawText.removePrefix("\uFEFF")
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
        return csvUnescape(r.getOrElse(if (idx >= 0) idx else fallback) { "" }.trim())
    }
    return rows.drop(start).mapNotNull { r ->
        val name = col(r, "name", 0); if (name.isBlank()) return@mapNotNull null
        PantryItem(
            name = name,
            quantity = saneQty(col(r, "quantity", 1).toDoubleOrNull() ?: 1.0),
            unit = canonicalUnit(col(r, "unit", 2).ifBlank { "item" }),
            location = canonicalLocation(col(r, "location", 3).ifBlank { "Pantry" }),
            category = canonicalCategory(col(r, "category", 4).ifBlank { "Other" }),
            expiryEpochDay = saneEpochDay(col(r, "expiry_epoch_day", 5).toLongOrNull()),
            lowThreshold = saneQty(col(r, "low_threshold", 6).toDoubleOrNull() ?: 0.0, 0.0),
            barcode = col(r, "barcode", 7).ifBlank { null },
            lastPriceCents = saneCents(col(r, "last_price_cents", 8).toLongOrNull()),
            notes = col(r, "notes", 9),
            photoUri = col(r, "photo_uri", 10).ifBlank { null }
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
        i.photoUri?.let { put("photoUri", it) }
        i.lastPriceCents?.let { put("lastPriceCents", it) }; put("notes", i.notes)
    }) } })
    root.put("lists", JSONArray().apply { lists.forEach { l -> put(JSONObject().apply {
        put("id", l.id); put("name", l.name); put("isTemplate", l.isTemplate)
    }) } })
    root.put("listItems", JSONArray().apply { listItems.forEach { i -> put(JSONObject().apply {
        put("listId", i.listId); put("name", i.name); put("quantity", i.quantity)
        put("unit", i.unit); put("category", i.category)
        i.priceCents?.let { put("priceCents", it) }; put("checked", i.checked)
        put("sortOrder", i.sortOrder)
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
    val root = JSONObject(text.removePrefix("\uFEFF").trim())
    val pantry = mutableListOf<PantryItem>()
    root.optJSONArray("pantry")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue
            pantry += PantryItem(
                name = o.optString("name").trim(), quantity = saneQty(o.optDouble("quantity", 1.0)),
                unit = canonicalUnit(o.optString("unit", "item").ifBlank { "item" }),
                location = canonicalLocation(o.optString("location", "Pantry").ifBlank { "Pantry" }),
                category = canonicalCategory(o.optString("category", "Other").ifBlank { "Other" }),
                expiryEpochDay = saneEpochDay(if (o.has("expiryEpochDay")) o.optLong("expiryEpochDay") else null),
                lowThreshold = saneQty(o.optDouble("lowThreshold", 0.0), 0.0),
                barcode = o.optString("barcode").ifBlank { null },
                photoUri = o.optString("photoUri").ifBlank { null },
                lastPriceCents = saneCents(if (o.has("lastPriceCents")) o.optLong("lastPriceCents") else null),
                notes = o.optString("notes"))
        }
    }
    val itemsByList = mutableMapOf<Long, MutableList<ListItem>>()
    root.optJSONArray("listItems")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue
            val lid = o.optLong("listId")
            itemsByList.getOrPut(lid) { mutableListOf() } += ListItem(
                listId = 0, name = o.optString("name").trim(), quantity = saneQty(o.optDouble("quantity", 1.0)),
                unit = canonicalUnit(o.optString("unit", "item").ifBlank { "item" }),
                category = canonicalCategory(o.optString("category", "Other").ifBlank { "Other" }),
                priceCents = saneCents(if (o.has("priceCents")) o.optLong("priceCents") else null),
                checked = o.optBoolean("checked"),
                sortOrder = o.optInt("sortOrder", 0))
        }
    }
    val lists = mutableListOf<Pair<ShoppingList, List<ListItem>>>()
    root.optJSONArray("lists")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue
            lists += ShoppingList(name = o.optString("name", "List").ifBlank { "List" },
                isTemplate = o.optBoolean("isTemplate")) to
                (itemsByList[o.optLong("id")] ?: emptyList()).filter { it.name.isNotBlank() }
        }
    }
    val recipes = mutableListOf<Recipe>()
    root.optJSONArray("recipes")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue
            recipes += Recipe(title = o.optString("title").trim(), ingredients = o.optString("ingredients"), notes = o.optString("notes"))
        }
    }
    val waste = mutableListOf<WasteEntry>()
    root.optJSONArray("waste")?.let { arr ->
        for (i in 0 until arr.length()) { val o = arr.optJSONObject(i) ?: continue
            waste += WasteEntry(itemName = o.optString("itemName").trim(), thrownAway = o.optBoolean("thrownAway"),
                valueCents = saneCents(if (o.has("valueCents")) o.optLong("valueCents") else null),
                atEpochDay = o.optLong("atEpochDay"))
        }
    }
    return ImportBundle(
        pantry.filter { it.name.isNotBlank() }, lists,
        recipes.filter { it.title.isNotBlank() },
        waste.filter { it.itemName.isNotBlank() && it.atEpochDay in 1..100_000L })
}
