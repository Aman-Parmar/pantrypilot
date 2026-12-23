package com.singhsec.pantrypilot.wear

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Use-first tile: top expiring items + open list count, from the phone sync cache. */
class ExpiringTileService : TileService() {
    override fun onTileRequest(request: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val expiring = WearState.expiring(this).take(3)
        val openCount = WearState.listItems(this).count { !it.checked }
        val body = when {
            expiring.isEmpty() -> "Nothing expiring soon"
            else -> expiring.joinToString("\n") { "${it.first} · ${it.second}" }
        }
        val clickable = ModifiersBuilders.Clickable.Builder()
            .setId("open")
            .setOnClick(ActionBuilders.LaunchAction.Builder()
                .setAndroidActivity(ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName("com.singhsec.pantrypilot.wear.WearMainActivity")
                    .build())
                .build())
            .build()

        fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
            LayoutElementBuilders.Text.Builder()
                .setText(value)
                .setMaxLines(4)
                .setFontStyle(LayoutElementBuilders.FontStyle.Builder()
                    .setSize(sp(size))
                    .setColor(argb(color))
                    .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD
                               else LayoutElementBuilders.FONT_WEIGHT_NORMAL)
                    .build())
                .build()

        val layout = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setModifiers(ModifiersBuilders.Modifiers.Builder()
                .setClickable(clickable)
                .setPadding(ModifiersBuilders.Padding.Builder()
                    .setStart(dp(24f)).setEnd(dp(24f)).setTop(dp(36f)).setBottom(dp(24f))
                    .build())
                .build())
            .addContent(text("Use-first shelf", 20f, 0xFF9BD18B.toInt(), bold = true))
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(8f)).build())
            .addContent(text(body, 15f, 0xFFF3EEDF.toInt()))
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(10f)).build())
            .addContent(text("$openCount to get on the list", 14f, 0xFFFF9E4F.toInt(), bold = true))
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion("1")
            .setFreshnessIntervalMillis(60 * 60 * 1000)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(request: RequestBuilders.ResourcesRequest):
        ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion("1").build())
}
