package com.singhsec.pantrypilot.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.singhsec.pantrypilot.data.PantryDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Watch -> phone: check-off messages "/pantry/check" with payload "itemId:0|1". */
class PhoneDataListenerService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != "/pantry/check") return
        val payload = String(event.data, Charsets.UTF_8)
        val parts = payload.split(":")
        val id = parts.getOrNull(0)?.toLongOrNull() ?: return
        val checked = parts.getOrNull(1) == "1"
        CoroutineScope(Dispatchers.IO).launch {
            val dao = PantryDatabase.get(applicationContext).lists()
            dao.allItemsOnce().firstOrNull { it.id == id }?.let {
                dao.updateItem(it.copy(checked = checked))
            }
        }
    }
}
