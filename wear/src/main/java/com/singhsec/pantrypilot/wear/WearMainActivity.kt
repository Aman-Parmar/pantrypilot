package com.singhsec.pantrypilot.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.*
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
    val expiring = remember { WearState.expiring(context) }
    var showExpiring by remember { mutableStateOf(false) }
    val listState = rememberScalingLazyListState()

    MaterialTheme {
        Scaffold(timeText = { TimeText() }, vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }) {
            ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("PantryLedger", style = MaterialTheme.typography.title3, fontWeight = FontWeight.Bold)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(onClick = { showExpiring = false },
                            label = { Text("List (${items.count { !it.checked }})") },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = if (!showExpiring) MaterialTheme.colors.primary else MaterialTheme.colors.surface))
                        Chip(onClick = { showExpiring = true },
                            label = { Text("Use first") },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = if (showExpiring) MaterialTheme.colors.primary else MaterialTheme.colors.surface))
                    }
                }
                if (showExpiring) {
                    if (expiring.isEmpty()) {
                        item { Text("Nothing expiring soon. Open PantryLedger on your phone to sync.",
                            style = MaterialTheme.typography.body2) }
                    } else {
                        items(expiring) { (name, label) ->
                            Card(onClick = {}) {
                                Column {
                                    Text(name, style = MaterialTheme.typography.title3)
                                    Text(label, style = MaterialTheme.typography.body2)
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
                                    scope.launch {
                                        try {
                                            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
                                            val payload = "${item.id}:${if (checked) 1 else 0}".toByteArray()
                                            nodes.forEach { node ->
                                                Wearable.getMessageClient(context)
                                                    .sendMessage(node.id, "/pantry/check", payload).await()
                                            }
                                        } catch (_: Exception) { }
                                    }
                                },
                                label = { Text(item.name) },
                                secondaryLabel = { Text("${item.qty} ${item.unit}") },
                                toggleControl = { Checkbox(checked = item.checked) },
                                modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}
