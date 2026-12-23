package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.singhsec.pantrypilot.data.ListItem
import com.singhsec.pantrypilot.data.PantryItem
import com.singhsec.pantrypilot.data.ShoppingList
import com.singhsec.pantrypilot.domain.*

@Composable
fun ExpiryChip(item: PantryItem) {
    val status = expiryStatus(item.expiryEpochDay)
    val (bg, fg) = when (status) {
        ExpiryStatus.EXPIRED -> ExpiredRed to Color.White
        ExpiryStatus.TODAY -> SoonOrange to Color.White
        ExpiryStatus.SOON -> Amber to Color(0xFF3A2A00)
        ExpiryStatus.OK -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ExpiryStatus.NONE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(expiryLabel(item.expiryEpochDay), color = fg,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

@Composable
fun PantryRow(item: PantryItem, onClick: () -> Unit, onUseOne: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)
        .semantics { contentDescription = "${item.name}, ${formatQty(item.quantity)} ${item.unit}, ${item.location}, ${expiryLabel(item.expiryEpochDay)}" }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${formatQty(item.quantity)} ${item.unit} · ${item.location} · ${item.category}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.lowThreshold > 0 && item.quantity <= item.lowThreshold) {
                    Text("Low stock", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(6.dp))
                ExpiryChip(item)
            }
            IconButton(onClick = onUseOne) {
                Icon(Icons.Filled.RemoveCircleOutline,
                    contentDescription = "Use ${formatQty(useStep(item.unit))} ${item.unit} of ${item.name}")
            }
        }
    }
}

@Composable
fun HomeScreen(pantry: List<PantryItem>, openListCount: Int, isPro: Boolean,
               onItem: (PantryItem) -> Unit, onUseOne: (PantryItem) -> Unit,
               onAutoList: () -> Unit, onGoLists: () -> Unit, onGoPantry: () -> Unit) {
    val useFirst = pantry.filter { it.expiryEpochDay != null }.sortedBy { it.expiryEpochDay }.take(6)
    val expiringSoon = pantry.count {
        val d = daysUntil(it.expiryEpochDay); d != null && d in 0..3
    }
    val low = pantry.count { it.lowThreshold > 0 && it.quantity <= it.lowThreshold }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Use first, waste less.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Everything is on this phone. No account, no server.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Modifier.weight(1f), "$expiringSoon", "to use in 3 days")
                StatCard(Modifier.weight(1f), "$low", "low stock")
                StatCard(Modifier.weight(1f), "$openListCount", "on shopping list")
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onAutoList, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPro) "Auto-build list" else "Auto-build (Pro)")
                }
                OutlinedButton(onClick = onGoLists, modifier = Modifier.weight(1f)) { Text("Shopping list") }
            }
        }
        item { Text("Use first", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (useFirst.isEmpty()) {
            item { EmptyCard("No dated items yet.", "Add pantry items with expiry dates and the ones to use first will line up here.", onGoPantry, "Add items") }
        } else {
            items(useFirst, key = { it.id }) { PantryRow(it, { onItem(it) }, { onUseOne(it) }) }
        }
    }
}

@Composable
fun StatCard(modifier: Modifier, value: String, label: String) {
    Card(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun EmptyCard(title: String, body: String, onAction: (() -> Unit)? = null, actionLabel: String = "") {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (onAction != null) Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryScreen(pantry: List<PantryItem>, isPro: Boolean,
                 onItem: (PantryItem) -> Unit, onUseOne: (PantryItem) -> Unit,
                 onAdd: () -> Unit, onScan: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("All") }
    val locations = listOf("All") + LOCATIONS + pantry.map { it.location }.distinct().filter { it !in LOCATIONS }
    val filtered = pantry.filter {
        (location == "All" || it.location == location) &&
            (query.isBlank() || it.name.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true))
    }.sortedWith(compareBy<PantryItem> { it.expiryEpochDay == null }.thenBy { it.expiryEpochDay }.thenBy { it.name })
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pantry", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("${pantry.size} item(s)" + if (!isPro) " · free plan holds $FREE_PANTRY_LIMIT" else "",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Search food, category…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                locations.forEach { loc ->
                    FilterChip(selected = location == loc, onClick = { location = loc }, label = { Text(loc) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onAdd, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Add item")
                }
                OutlinedButton(onClick = onScan, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null); Spacer(Modifier.width(6.dp))
                    Text(if (isPro) "Scan barcode" else "Scan (Pro)")
                }
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                EmptyCard("Nothing here yet.", "Add what is in your fridge, freezer and pantry. Expiry dates sort the list so nothing gets forgotten at the back.", onAdd, "Add your first item")
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { PantryRow(it, { onItem(it) }, { onUseOne(it) }) }
            }
        }
    }
}

@Composable
fun ListsScreen(lists: List<ShoppingList>, selectedId: Long?, items: List<ListItem>, isPro: Boolean,
                onSelect: (Long) -> Unit, onCreateList: (String, Boolean) -> Boolean,
                onDeleteList: (ShoppingList) -> Unit, onAddItem: (String) -> Unit,
                onToggle: (ListItem) -> Unit, onDeleteItem: (ListItem) -> Unit,
                onClearChecked: () -> Unit, onAutoList: () -> Unit,
                onApplyTemplate: (ShoppingList) -> Unit, onPriceCalc: () -> Unit) {
    var newItem by rememberSaveable { mutableStateOf("") }
    var showNewList by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteList by rememberSaveable { mutableStateOf(false) }
    val realLists = lists.filter { !it.isTemplate }
    val templates = lists.filter { it.isTemplate }
    val current = lists.firstOrNull { it.id == selectedId } ?: realLists.firstOrNull()
    val total = items.filter { !it.checked }.sumOf { ((it.priceCents ?: 0) * it.quantity).toLong() }
    val grouped = items.groupBy { it.category }.entries.sortedBy { aisleOrder(it.key) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Shopping list", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Grouped by aisle. Estimated total ${formatMoney(total)} from last prices.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())) {
                realLists.forEach { list ->
                    FilterChip(selected = current?.id == list.id, onClick = { onSelect(list.id) },
                        label = { Text(list.name) })
                }
                AssistChip(onClick = { showNewList = true }, label = { Text("+ List") })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onAutoList, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null); Spacer(Modifier.width(6.dp))
                    Text("Auto-add low + expiring")
                }
                OutlinedButton(onClick = onPriceCalc) { Text("Price compare") }
            }
        }
        if (templates.isNotEmpty()) {
            item {
                Text("Templates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    templates.forEach { t ->
                        AssistChip(onClick = { onApplyTemplate(t) }, label = { Text("Use ${t.name}") })
                        AssistChip(onClick = { onSelect(t.id) }, label = { Text("Edit ${t.name}") })
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(newItem, { newItem = it }, Modifier.weight(1f),
                    placeholder = { Text("Add to list…") }, singleLine = true)
                Button(onClick = { if (newItem.isNotBlank()) { onAddItem(newItem); newItem = "" } }) { Text("Add") }
            }
        }
        if (items.isEmpty()) {
            item { EmptyCard("List is empty.", "Add items above, or auto-add what is low or expiring from your pantry.") }
        }
        grouped.forEach { (category, groupItems) ->
            item(key = "cat-$category") {
                Text(category, style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            items(groupItems, key = { it.id }) { item ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.checked, onCheckedChange = { onToggle(item) },
                            modifier = Modifier.semantics { contentDescription = "Check off ${item.name}" })
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else null)
                            Text("${formatQty(item.quantity)} ${item.unit}" +
                                (item.priceCents?.let { " · ${formatMoney(it)}" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteItem(item) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove ${item.name}")
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onClearChecked, modifier = Modifier.weight(1f)) { Text("Clear checked") }
                if (current != null && (current.isTemplate || realLists.size > 1)) {
                    OutlinedButton(onClick = { confirmDeleteList = true }) {
                        Text(if (current.isTemplate) "Delete template" else "Delete list")
                    }
                }
            }
            if (!isPro) Text("Free plan: 1 list. Pro adds unlimited lists, templates and auto-list.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (confirmDeleteList && current != null) {
        AlertDialog(onDismissRequest = { confirmDeleteList = false },
            title = { Text("Delete ${current.name}?") },
            text = { Text("The list and its items will be removed. This cannot be undone.") },
            confirmButton = {
                Button(onClick = { onDeleteList(current); confirmDeleteList = false }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteList = false }) { Text("Cancel") }
            })
    }
    if (showNewList) {
        var name by rememberSaveable { mutableStateOf("") }
        var asTemplate by rememberSaveable { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { showNewList = false },
            title = { Text("New list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(asTemplate, { asTemplate = it })
                        Text("Save as template (Pro)")
                    }
                }
            },
            confirmButton = { Button(onClick = {
                // Stay open if the free limit blocks creation, input intact.
                if (onCreateList(name, asTemplate)) showNewList = false
            }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showNewList = false }) { Text("Cancel") } })
    }
}
