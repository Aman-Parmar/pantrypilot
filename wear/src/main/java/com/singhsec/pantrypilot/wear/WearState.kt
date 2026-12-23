package com.singhsec.pantrypilot.wear

import android.content.Context

/** Watch-side cache of the phone payload (Data Layer, no server). */
data class WearListItem(val id: Long, val name: String, val qty: String, val unit: String, val checked: Boolean)

object WearState {
    private const val PREFS = "wear_state"
    fun save(context: Context, list: String, expiring: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("list", list).putString("expiring", expiring).apply()
    }
    fun listItems(context: Context): List<WearListItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("list", "") ?: ""
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 5) null else WearListItem(
                p[0].toLongOrNull() ?: return@mapNotNull null, p[1], p[2], p[3], p[4] == "1")
        }
    }
    fun expiring(context: Context): List<Pair<String, String>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("expiring", "") ?: ""
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 2) null else p[0] to p[1]
        }
    }
    fun setCheckedLocal(context: Context, id: Long, checked: Boolean) {
        val items = listItems(context).map { if (it.id == id) it.copy(checked = checked) else it }
        val raw = items.joinToString("\n") {
            "${it.id}\t${it.name}\t${it.qty}\t${it.unit}\t${if (it.checked) 1 else 0}"
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("list", raw).apply()
    }
}
