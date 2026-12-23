package com.singhsec.pantrypilot.wear

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.ComplicationRequest

/** Watch-face complication: open shopping-list count, tap opens the watch app. */
class ListComplicationService : ComplicationDataSourceService() {

    override fun onComplicationRequest(
        request: ComplicationRequest,
        listener: ComplicationRequestListener
    ) {
        val openCount = WearState.listItems(this).count { !it.checked }
        listener.onComplicationData(shortText(openCount))
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData = shortText(5)

    private fun shortText(openCount: Int): ComplicationData {
        val tapIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, WearMainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return ShortTextComplicationData.Builder(
            PlainComplicationText.Builder("$openCount").build(),
            PlainComplicationText.Builder(
                if (openCount == 1) "1 item on your shopping list"
                else "$openCount items on your shopping list").build()
        )
            .setTitle(PlainComplicationText.Builder("to buy").build())
            .setTapAction(tapIntent)
            .build()
    }
}
