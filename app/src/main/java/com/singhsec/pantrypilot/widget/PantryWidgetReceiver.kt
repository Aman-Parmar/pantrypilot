package com.singhsec.pantrypilot.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.singhsec.pantrypilot.MainActivity
import com.singhsec.pantrypilot.data.PantryDatabase
import com.singhsec.pantrypilot.domain.ExpiryStatus
import com.singhsec.pantrypilot.domain.PantrySnapshot
import com.singhsec.pantrypilot.domain.expiryLabel
import com.singhsec.pantrypilot.domain.expiryStatus
import com.singhsec.pantrypilot.domain.useFirstItems

/** Fresh-market widget: deep leaf panel, cream type, expiry color dots. */
class PantryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = PantryDatabase.get(context)
        val pantry = db.pantry().allOnce()
        val expiring = useFirstItems(pantry.map {
            PantrySnapshot(it.id, it.name, it.quantity, it.unit, it.category,
                it.expiryEpochDay, it.lowThreshold, it.lastPriceCents)
        }, withinDays = 7, limit = 4)
        val templateIds = db.lists().allListsOnce().filter { it.isTemplate }.map { it.id }.toSet()
        val openListCount = db.lists().allItemsOnce()
            .count { !it.checked && it.listId !in templateIds }
        provideContent {
            WidgetContent(
                expiring.map {
                    Triple(it.name, expiryLabel(it.expiryEpochDay), expiryStatus(it.expiryEpochDay))
                },
                openListCount)
        }
    }
}

private val LeafDeep = ColorProvider(Color(0xFF14532D))
private val Cream = ColorProvider(Color(0xFFFFF8EE))
private val CreamSoft = ColorProvider(Color(0xFFC9DCC2))
private val Amber = ColorProvider(Color(0xFFFFC46B))
private val Ripe = ColorProvider(Color(0xFFFF9E4F))
private val Sprout = ColorProvider(Color(0xFF9BD18B))
private val Clay = ColorProvider(Color(0xFFFF9270))

@Composable
private fun WidgetContent(
    expiring: List<Triple<String, String, ExpiryStatus>>, openListCount: Int
) {
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(LeafDeep)
            .cornerRadius(20.dp).padding(16.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Text("USE FIRST", style = TextStyle(
            fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Amber))
        Spacer(GlanceModifier.height(6.dp))
        if (expiring.isEmpty()) {
            Text("Nothing expiring soon.", style = TextStyle(
                fontSize = 14.sp, color = Cream))
            Text("The shelf is in good shape.", style = TextStyle(
                fontSize = 12.sp, color = CreamSoft))
        } else {
            expiring.forEach { (name, label, status) ->
                val dot = when (status) {
                    ExpiryStatus.EXPIRED -> Clay
                    ExpiryStatus.TODAY -> Ripe
                    ExpiryStatus.SOON -> Amber
                    else -> Sprout
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● ", style = TextStyle(fontSize = 11.sp, color = dot))
                    Text(name, style = TextStyle(
                        fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Cream),
                        maxLines = 1, modifier = GlanceModifier.defaultWeight())
                    Text(label, style = TextStyle(fontSize = 12.sp, color = dot),
                        maxLines = 1)
                }
                Spacer(GlanceModifier.height(3.dp))
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        Text("$openListCount to get on the shopping list",
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Amber))
    }
}

class PantryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PantryWidget()
}
