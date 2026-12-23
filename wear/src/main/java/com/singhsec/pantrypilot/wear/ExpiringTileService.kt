package com.singhsec.pantrypilot.wear

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.tiles.TimelineBuilders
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
        val layout = PrimaryLayout.Builder(request.deviceConfiguration)
            .setPrimaryLabelTextContent(
                Text.Builder(this, "Use first").setTypography(Typography.TYPOGRAPHY_TITLE3).build())
            .setContent(Text.Builder(this, body).setTypography(Typography.TYPOGRAPHY_BODY2).build())
            .setPrimaryChipContent(
                CompactChip.Builder(this, "$openCount on list", clickable, request.deviceConfiguration)
                    .build())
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
