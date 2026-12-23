package com.singhsec.pantrypilot.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.*
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WearApp() }
    }
}

@Composable
fun WearApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(WearState.listItems(context)) }
    var expiring by remember { mutableStateOf(WearState.expiring(context)) }
    var showExpiring by remember { mutableStateOf(false) }
    val listState = rememberScalingLazyListState()

    suspend fun sendCheck(check: PendingCheck): Boolean {
        return try {
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            if (nodes.isEmpty()) return false
            val payload = "${check.id}:${if (check.checked) 1 else 0}:${check.name}".toByteArray()
            nodes.forEach { node ->
                Wearable.getMessageClient(context)
                    .sendMessage(node.id, "/pantry/check", payload).await()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    // Flush check-offs queued while the phone was unreachable.
    LaunchedEffect(Unit) {
        WearState.pendingChecks(context).forEach { pending ->
            if (sendCheck(pending)) WearState.clearPending(context, pending.id)
        }
    }
    // Refresh live when the phone pushes new state while this app is open.
    DisposableEffect(Unit) {
        val listener = DataClient.OnDataChangedListener { events ->
            for (event in events) {
                if (event.type == DataEvent.TYPE_CHANGED &&
                    event.dataItem.uri.path == "/pantry/state") {
                    val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                    items = WearState.parseListItems(map.getString("list", ""))
                    expiring = WearState.parseExpiring(map.getString("expiring", ""))
                }
            }
        }
        Wearable.getDataClient(context).addListener(listener)
        onDispose { Wearable.getDataClient(context).removeListener(listener) }
    }

    val marketColors = Colors(
        primary = Color(0xFF9BD18B), primaryVariant = Color(0xFF2E7D4F),
        secondary = Color(0xFFFF9E4F), secondaryVariant = Color(0xFFB94A00),
        background = Color(0xFF0E1F14), surface = Color(0xFF142A1B),
        error = Color(0xFFFF9270),
        onPrimary = Color(0xFF0E1F14), onSecondary = Color(0xFF3A1E05),
        onBackground = Color(0xFFF3EEDF), onSurface = Color(0xFFF3EEDF),
        onSurfaceVariant = Color(0xFFB9C6AC), onError = Color(0xFF3A1408),
    )
    MaterialTheme(colors = marketColors, typography = wearTypography()) {
        Scaffold(timeText = { TimeText() }, vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }) {
            ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(if (showExpiring) "Use first" else "The list",
                        style = MaterialTheme.typography.title2)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(onClick = { showExpiring = false },
                            label = { Text("List (${items.count { !it.checked }})") },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = if (!showExpiring) Color(0xFF14532D)
                                    else MaterialTheme.colors.surface,
                                contentColor = if (!showExpiring) Color(0xFFFFF8EE)
                                    else MaterialTheme.colors.onSurface))
                        Chip(onClick = { showExpiring = true },
                            label = { Text("Use first") },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = if (showExpiring) Color(0xFF14532D)
                                    else MaterialTheme.colors.surface,
                                contentColor = if (showExpiring) Color(0xFFFFF8EE)
                                    else MaterialTheme.colors.onSurface))
                    }
                }
                if (showExpiring) {
                    if (expiring.isEmpty()) {
                        item { Text("Nothing expiring soon. Open PantryLedger on your phone to sync.",
                            style = MaterialTheme.typography.body2) }
                    } else {
                        items(expiring) { (name, label) ->
                            Card(onClick = {},
                                backgroundPainter = CardDefaults.cardBackgroundPainter(
                                    startBackgroundColor = Color(0xFF142A1B),
                                    endBackgroundColor = Color(0xFF142A1B)),
                                contentColor = MaterialTheme.colors.onSurface) {
                                Column {
                                    Text(name, style = MaterialTheme.typography.title3)
                                    Text(label, style = MaterialTheme.typography.body2,
                                        color = MaterialTheme.colors.secondary,
                                        fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                } else {
                    if (items.isEmpty()) {
                        item { Text("No list yet. Add items on your phone and they appear here — no account, no server.",
                            style = MaterialTheme.typography.body2) }
                    } else {
                        items(items, key = { it.id }) { item ->
                            ToggleChip(
                                checked = item.checked,
                                onCheckedChange = { checked ->
                                    items = items.map { if (it.id == item.id) it.copy(checked = checked) else it }
                                    WearState.setCheckedLocal(context, item.id, checked)
                                    val check = PendingCheck(item.id, checked, item.name)
                                    scope.launch {
                                        // Queue if the phone is unreachable; flushed
                                        // next time the watch app opens near the phone.
                                        if (sendCheck(check)) {
                                            WearState.clearPending(context, item.id)
                                        } else {
                                            WearState.queuePending(context, check)
                                        }
                                    }
                                },
                                label = { Text(item.name) },
                                secondaryLabel = { Text("${item.qty} ${item.unit}") },
                                toggleControl = { Checkbox(checked = item.checked) },
                                colors = ToggleChipDefaults.toggleChipColors(
                                    checkedStartBackgroundColor = Color(0xFF1C4A2E),
                                    checkedEndBackgroundColor = Color(0xFF1C4A2E),
                                    uncheckedStartBackgroundColor = Color(0xFF142A1B),
                                    uncheckedEndBackgroundColor = Color(0xFF142A1B),
                                    checkedContentColor = Color(0xFFB9C6AC),
                                    uncheckedContentColor = Color(0xFFF3EEDF),
                                    checkedSecondaryContentColor = Color(0xFF8FA583),
                                    uncheckedSecondaryContentColor = Color(0xFFB9C6AC)),
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTextApi::class)
private fun wearTypography(): Typography {
    val newsreader = FontFamily(
        Font(R.font.newsreader_var, FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(600), FontVariation.Setting("opsz", 24f))),
        Font(R.font.newsreader_var, FontWeight.Bold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(700), FontVariation.Setting("opsz", 24f))),
    )
    val plexSans = FontFamily(
        Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
        Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
        Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
        Font(R.font.ibm_plex_sans_semibold, FontWeight.Bold),
    )
    val plexMono = FontFamily(
        Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
        Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
        Font(R.font.ibm_plex_mono_medium, FontWeight.Bold),
    )
    val base = Typography()
    return Typography(
        display1 = base.display1.copy(fontFamily = newsreader, fontWeight = FontWeight.SemiBold),
        display2 = base.display2.copy(fontFamily = newsreader, fontWeight = FontWeight.SemiBold),
        display3 = base.display3.copy(fontFamily = newsreader, fontWeight = FontWeight.SemiBold),
        title1 = base.title1.copy(fontFamily = newsreader, fontWeight = FontWeight.SemiBold),
        title2 = base.title2.copy(fontFamily = newsreader, fontWeight = FontWeight.SemiBold),
        title3 = base.title3.copy(fontFamily = plexSans, fontWeight = FontWeight.SemiBold),
        body1 = base.body1.copy(fontFamily = plexSans),
        body2 = base.body2.copy(fontFamily = plexSans),
        button = base.button.copy(fontFamily = plexSans, fontWeight = FontWeight.SemiBold),
        caption1 = base.caption1.copy(fontFamily = plexMono, fontWeight = FontWeight.Medium),
        caption2 = base.caption2.copy(fontFamily = plexMono, fontWeight = FontWeight.Medium),
        caption3 = base.caption3.copy(fontFamily = plexMono, fontWeight = FontWeight.Medium),
    )
}
