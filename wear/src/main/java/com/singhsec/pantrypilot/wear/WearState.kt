package com.singhsec.pantrypilot.wear

import android.content.Context

/** Watch-side cache of the phone payload (Data Layer, no server). */
data class WearListItem(val id: Long, val name: String, val qty: String, val unit: String, val checked: Boolean)

/** A check-off made while the phone was unreachable; flushed on next contact. */
data class PendingCheck(val id: Long, val checked: Boolean, val name: String)

object WearState {
    private const val PREFS = "wear_state"

    fun save(context: Context, list: String, expiring: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("list", list).putString("expiring", expiring).apply()
    }

    fun parseListItems(raw: String): List<WearListItem> =
        raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 5) null else WearListItem(
                p[0].toLongOrNull() ?: return@mapNotNull null, p[1], p[2], p[3], p[4] == "1")
        }

    fun parseExpiring(raw: String): List<Pair<String, String>> =
        raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 2) null else p[0] to p[1]
        }

    fun listItems(context: Context): List<WearListItem> =
        parseListItems(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("list", "") ?: "")

    fun expiring(context: Context): List<Pair<String, String>> =
        parseExpiring(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("expiring", "") ?: "")

    fun setCheckedLocal(context: Context, id: Long, checked: Boolean) {
        val items = listItems(context).map { if (it.id == id) it.copy(checked = checked) else it }
        val raw = items.joinToString("\n") {
            "${it.id}\t${it.name}\t${it.qty}\t${it.unit}\t${if (it.checked) 1 else 0}"
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("list", raw).apply()
    }

    // Pending check-offs, one per item id, encoded "id\tchecked\tname" per line.
    fun encodePending(pending: List<PendingCheck>): String =
        pending.joinToString("\n") {
            "${it.id}\t${if (it.checked) 1 else 0}\t${it.name.replace('\t', ' ').replace('\n', ' ')}"
        }

    fun decodePending(raw: String): List<PendingCheck> =
        raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 3) null else PendingCheck(
                p[0].toLongOrNull() ?: return@mapNotNull null, p[1] == "1", p[2])
        }

    fun pendingChecks(context: Context): List<PendingCheck> =
        decodePending(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("pending", "") ?: "")

    fun queuePending(context: Context, check: PendingCheck) {
        val next = pendingChecks(context).filter { it.id != check.id } + check
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("pending", encodePending(next)).apply()
    }

    fun clearPending(context: Context, id: Long) {
        val next = pendingChecks(context).filter { it.id != id }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("pending", encodePending(next)).apply()
    }
}
