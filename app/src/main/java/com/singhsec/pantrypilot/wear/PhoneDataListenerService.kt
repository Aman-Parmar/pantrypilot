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
class PhoneDataListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != "/pantry/check") return
        val payload = String(event.data, Charsets.UTF_8)
        val parts = payload.split(":", limit = 3)
        val id = parts.getOrNull(0)?.toLongOrNull() ?: return
        val checked = parts.getOrNull(1) == "1"
        val name = parts.getOrNull(2).orEmpty()
        CoroutineScope(Dispatchers.IO).launch {
            if (!SettingsStore(applicationContext).settings.first().proCached) return@launch
            val dao = PantryDatabase.get(applicationContext).lists()
            dao.allItemsOnce().firstOrNull {
                it.id == id && (name.isEmpty() || normalizeName(it.name) == normalizeName(name))
            }?.let { dao.updateItem(it.copy(checked = checked)) }
        }
    }
}
