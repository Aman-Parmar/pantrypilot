package com.singhsec.pantrypilot.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.singhsec.pantrypilot.data.PantryDatabase
import com.singhsec.pantrypilot.data.SettingsStore
import com.singhsec.pantrypilot.domain.normalizeName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Watch -> phone: check-off messages "/pantry/check", payload "itemId:0|1:name".
 * Watch check-off is a Pro feature, and the name is verified so a recycled
 * row id can never toggle the wrong item.
 */
/** Parse a watch check-off payload "itemId:0|1:name" (name may contain
 * colons); null when the id is not a number. */
internal fun parseCheckPayload(payload: String): Triple<Long, Boolean, String>? {
    val parts = payload.split(":", limit = 3)
    val id = parts.getOrNull(0)?.toLongOrNull() ?: return null
    return Triple(id, parts.getOrNull(1) == "1", parts.getOrNull(2).orEmpty())
}

class PhoneDataListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != "/pantry/check") return
        val (id, checked, name) = parseCheckPayload(String(event.data, Charsets.UTF_8)) ?: return
        CoroutineScope(Dispatchers.IO).launch {
            if (!SettingsStore(applicationContext).settings.first().proCached) return@launch
            val dao = PantryDatabase.get(applicationContext).lists()
            dao.allItemsOnce().firstOrNull {
                it.id == id && (name.isEmpty() || normalizeName(it.name) == normalizeName(name))
            }?.let { dao.updateItem(it.copy(checked = checked)) }
        }
    }
}
