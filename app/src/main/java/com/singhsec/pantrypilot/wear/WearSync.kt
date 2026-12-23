package com.singhsec.pantrypilot.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.singhsec.pantrypilot.data.ListItem
import com.singhsec.pantrypilot.data.PantryItem
import com.singhsec.pantrypilot.domain.daysUntil
import com.singhsec.pantrypilot.domain.expiryLabel
import com.singhsec.pantrypilot.domain.formatQty

/**
 * Phone -> watch via Wearable Data Layer (no server). Payload is plain
 * newline/tab text so the watch module needs no shared code:
 * list items: id \t name \t qty \t unit \t checked(0/1)
 * expiring:   name \t label
 */
object WearSync {
    const val PATH = "/pantry/state"
    fun push(context: Context, pantry: List<PantryItem>, listItems: List<ListItem>) {
        try {
            fun clean(v: String) = v.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
            val listText = listItems.joinToString("\n") {
                "${it.id}\t${clean(it.name)}\t${formatQty(it.quantity)}\t${clean(it.unit)}\t${if (it.checked) 1 else 0}"
            }
            val expiringText = pantry
                .filter { val d = daysUntil(it.expiryEpochDay); d != null && d <= 7 }
                .sortedBy { it.expiryEpochDay }
                .take(8)
                .joinToString("\n") { "${clean(it.name)}\t${expiryLabel(it.expiryEpochDay)}" }
            val request = PutDataMapRequest.create(PATH).apply {
                dataMap.putString("list", listText)
                dataMap.putString("expiring", expiringText)
                dataMap.putLong("updatedAt", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(request)
        } catch (_: Exception) {
            // No watch paired / Play services unavailable: phone app works fully without it.
        }
    }
}
