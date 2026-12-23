package com.singhsec.pantrypilot.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.*
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.singhsec.pantrypilot.MainActivity
import com.singhsec.pantrypilot.data.PantryDatabase
import com.singhsec.pantrypilot.domain.daysUntil
import com.singhsec.pantrypilot.domain.expiryLabel
import com.singhsec.pantrypilot.ui.DarkColorsForWidget
import com.singhsec.pantrypilot.ui.LightColorsForWidget

class PantryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = PantryDatabase.get(context)
        val pantry = db.pantry().allOnce()
        val expiring = pantry
            .filter { val d = daysUntil(it.expiryEpochDay); d != null && d <= 7 }
            .sortedBy { it.expiryEpochDay }.take(4)
        val templateIds = db.lists().allListsOnce().filter { it.isTemplate }.map { it.id }.toSet()
        val openListCount = db.lists().allItemsOnce()
            .count { !it.checked && it.listId !in templateIds }
        provideContent {
            GlanceTheme(colors = ColorProviders(LightColorsForWidget, DarkColorsForWidget)) {
                WidgetContent(expiring.map { it.name to expiryLabel(it.expiryEpochDay) }, openListCount)
            }
        }
    }
}

@Composable
private fun WidgetContent(expiring: List<Pair<String, String>>, openListCount: Int) {
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp).padding(14.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Text("Use first", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp,
            color = GlanceTheme.colors.onSurface))
        Spacer(GlanceModifier.height(6.dp))
        if (expiring.isEmpty()) {
            Text("Nothing expiring soon.", style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface))
        } else {
            expiring.forEach { (name, label) ->
                Text("$name · $label", style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface),
                    maxLines = 1)
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        Text("$openListCount item(s) on your shopping list",
            style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.primary))
    }
}

class PantryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PantryWidget()
}
