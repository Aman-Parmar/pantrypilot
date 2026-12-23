package com.singhsec.pantrypilot.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import androidx.wear.tiles.TileService
import android.content.ComponentName
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

class WearDataListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == "/pantry/state") {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                WearState.save(applicationContext,
                    map.getString("list", ""), map.getString("expiring", ""))
                TileService.getUpdater(applicationContext)
                    .requestUpdate(ExpiringTileService::class.java)
                try {
                    ComplicationDataSourceUpdateRequester.create(
                        applicationContext,
                        ComponentName(applicationContext, ListComplicationService::class.java)
                    ).requestUpdateAll()
                } catch (_: Exception) { }
            }
        }
    }
}
