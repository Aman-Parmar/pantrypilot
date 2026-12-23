package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.pantrypilot.data.ListItem
import com.singhsec.pantrypilot.data.PantryItem
import com.singhsec.pantrypilot.data.ShoppingList
import com.singhsec.pantrypilot.domain.*
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private fun todayLine(): String {
    val today = LocalDate.now()
    val dow = today.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.getDefault())
    val month = today.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
    return "$dow · ${today.dayOfMonth} $month"
}

// ------------------------------------------------------------------ Home

/**
 * Home = the "use first" shelf. Masthead, ledger figures, scan hero, then
 * items grouped onto their location shelves with expiry dials.
 */
@Composable
fun HomeScreen(pantry: List<PantryItem>, openListCount: Int, isPro: Boolean,
               onItem: (PantryItem) -> Unit, onUseOne: (PantryItem) -> Unit,
               onAutoList: () -> Unit, onGoLists: () -> Unit, onGoPantry: () -> Unit,
               onScan: () -> Unit = {}) {
    val p = market()
    val useFirst = pantry.filter { it.expiryEpochDay != null }
        .sortedBy { it.expiryEpochDay }.take(9)
    val expiringSoon = pantry.count {
        val d = daysUntil(it.expiryEpochDay); d != null && d in 0..3
    }
    val expired = pantry.count {
        val d = daysUntil(it.expiryEpochDay); d != null && d < 0
    }
    val low = pantry.count { it.lowThreshold > 0 && it.quantity <= it.lowThreshold }
    // Group onto shelves, most urgent shelf first.
    val shelves = useFirst.groupBy { it.location }.entries
        .sortedBy { (_, items) -> items.minOf { it.expiryEpochDay ?: Long.MAX_VALUE } }

    LazyColumn(Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Masthead(
                eyebrow = "PantryLedger · ${todayLine()}",
                title = "Use first,\nwaste less.",
                standfirst = when {
                    expired > 0 -> if (expired == 1)
                        "1 item past its date — check it first. Everything stays on this phone."
                    else "$expired items past their dates — check them first. Everything stays on this phone."
                    expiringSoon > 0 -> if (expiringSoon == 1)
                        "1 item wants using in the next 3 days. Everything stays on this phone."
                    else "$expiringSoon items want using in the next 3 days. Everything stays on this phone."
                    pantry.isEmpty() -> "Your shelves are bare. Stock the first one and dates sort themselves."
                    else -> "Nothing urgent. The shelf is in good shape — everything stays on this phone."
                })
        }
        item {
            LedgerStats(listOf(
                Triple("$expiringSoon", "use in 3 days", p.ripe),
                Triple("$low", "running low", p.amber),
                Triple("$openListCount", "on the list", p.sprout),
            ))
        }
        item { ScanHero(onClick = onScan, proLocked = !isPro) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RipeButton(if (isPro) "Auto-build list" else "Auto-build (Pro)",
                    onAutoList, Modifier.weight(1f), Icons.Filled.AutoAwesome)
                QuietButton("Shopping list", onGoLists, Modifier.weight(1f),
                    Icons.Filled.ShoppingBasket)
            }
        }
        item {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("The use-first shelf", style = MaterialTheme.typography.headlineMedium,
                    color = p.ink, modifier = Modifier.weight(1f))
                Text("soonest first", style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
            }
        }
        if (useFirst.isEmpty()) {
            item {
                EmptyShelf("No dated items yet.",
                    "Add pantry items with expiry dates and the ones to use first will line up on this shelf.",
                    onGoPantry, "Stock the shelf")
            }
        } else {
            shelves.forEach { (location, items) ->
                item(key = "shelf-$location") { ShelfSectionHeader(location, items.size) }
                items(items, key = { it.id }) { item ->
                    ShelfRow(item, { onItem(item) }, { onUseOne(item) },
                        Modifier.animateItem())
                }
            }
        }
        item {
            Text("Dates are a guide — the printed package date always wins.",
                style = MaterialTheme.typography.bodySmall, color = p.inkSoft,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

// ------------------------------------------------------------------ Pantry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryScreen(pantry: List<PantryItem>, isPro: Boolean,
                 onItem: (PantryItem) -> Unit, onUseOne: (PantryItem) -> Unit,
                 onAdd: () -> Unit, onScan: () -> Unit) {
    val p = market()
    var query by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("All") }
    val locations = listOf("All") + LOCATIONS +
        pantry.map { it.location }.distinct().filter { it !in LOCATIONS }
    val filtered = pantry.filter {
        (location == "All" || it.location == location) &&
            (query.isBlank() || it.name.contains(query, ignoreCase = true) ||
                it.category.contains(query, ignoreCase = true))
    }.sortedWith(compareBy<PantryItem> { it.expiryEpochDay == null }
        .thenBy { it.expiryEpochDay }.thenBy { it.name })
    val grouped = location == "All" && query.isBlank()
    val shelves = if (grouped) {
        LOCATIONS.mapNotNull { loc ->
            filtered.filter { it.location == loc }.takeIf { it.isNotEmpty() }?.let { loc to it }
        } + filtered.filter { it.location !in LOCATIONS }
            .groupBy { it.location }.entries.map { it.key to it.value }
    } else emptyList()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Masthead(
                eyebrow = "Every shelf, one ledger",
                title = "The pantry",
                standfirst = "${counted(pantry.size, "item")} stocked" +
                    if (!isPro) " · free plan holds $FREE_PANTRY_LIMIT" else " · Pro, unlimited")
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Search the shelves…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true, shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = p.paper, unfocusedContainerColor = p.paper,
                    focusedBorderColor = p.leaf, unfocusedBorderColor = p.line))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                locations.forEach { loc ->
                    MarketChip(loc, selected = location == loc, onClick = { location = loc },
                        dotColor = if (loc == "All") null else locationColor(loc, p))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LeafButton("Add item", onAdd, Modifier.weight(1f), Icons.Filled.Add)
                RipeButton(if (isPro) "Scan barcode" else "Scan (Pro)", onScan,
                    Modifier.weight(1f), Icons.Filled.QrCodeScanner)
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.padding(horizontal = 20.dp)) {
                if (pantry.isEmpty()) {
                    EmptyShelf("Nothing on the shelves yet.",
                        "Add what is in your fridge, freezer and pantry. Expiry dates sort the shelf so nothing gets forgotten at the back.",
                        onAdd, "Add your first item")
                } else {
                    EmptyShelf("Nothing matches.",
                        "No items match that search on this shelf. Try a different name or location.")
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (grouped) {
                    shelves.forEach { (loc, items) ->
                        item(key = "shelf-$loc") {
                            Box(Modifier.padding(top = 8.dp)) {
                                ShelfSectionHeader(loc, items.size)
                            }
                        }
                        items(items, key = { it.id }) { item ->
                            ShelfRow(item, { onItem(item) }, { onUseOne(item) },
                                Modifier.animateItem())
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        ShelfRow(item, { onItem(item) }, { onUseOne(item) },
                            Modifier.animateItem())
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

// ------------------------------------------------------------------ Lists (receipt)

@Composable
fun ListsScreen(lists: List<ShoppingList>, selectedId: Long?, items: List<ListItem>, isPro: Boolean,
                onSelect: (Long) -> Unit, onCreateList: (String, Boolean) -> Boolean,
                onDeleteList: (ShoppingList) -> Unit, onAddItem: (String) -> Unit,
                onToggle: (ListItem) -> Unit, onDeleteItem: (ListItem) -> Unit,
                onClearChecked: () -> Unit, onAutoList: () -> Unit,
                onApplyTemplate: (ShoppingList) -> Unit, onPriceCalc: () -> Unit) {
    val p = market()
    var newItem by rememberSaveable { mutableStateOf("") }
    var showNewList by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteList by rememberSaveable { mutableStateOf(false) }
    val realLists = lists.filter { !it.isTemplate }
    val templates = lists.filter { it.isTemplate }
    val current = lists.firstOrNull { it.id == selectedId } ?: realLists.firstOrNull()
    val openItems = items.filter { !it.checked }
    val total = openItems.sumOf { ((it.priceCents ?: 0) * it.quantity).toLong() }
    val grouped = items.groupBy { it.category }.entries.sortedBy { aisleOrder(it.key) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Masthead(
                eyebrow = "Receipt · grouped by aisle",
                title = "The list",
                standfirst = "Check things off as they land in the basket — here or on your watch.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())) {
                realLists.forEach { list ->
                    MarketChip(list.name, selected = current?.id == list.id,
                        onClick = { onSelect(list.id) })
                }
                MarketChip("+ List", selected = false, onClick = { showNewList = true })
            }
            if (templates.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Eyebrow("Templates", p.amber)
                    templates.forEach { t ->
                        MarketChip("Use ${t.name}", selected = false,
                            onClick = { onApplyTemplate(t) })
                        MarketChip("Edit ${t.name}", selected = current?.id == t.id,
                            onClick = { onSelect(t.id) })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RipeButton("Auto-add staples", onAutoList, Modifier.weight(1f),
                    Icons.Filled.AutoAwesome)
                QuietButton("Price compare", onPriceCalc)
            }
        }

        // The receipt itself: paper, monospace, dotted leaders.
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(p.paper)
            .border(1.dp, p.line, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))) {
            LazyColumn(Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()) {
                        Text("PANTRYLEDGER MARKET", fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp, color = p.ink)
                        MonoText("${current?.name ?: "Groceries"} · ${todayLine()}",
                            11, p.inkSoft, FontWeight.Normal)
                        Spacer(Modifier.height(10.dp))
                        DashedDivider()
                        Spacer(Modifier.height(10.dp))
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(newItem, { newItem = it }, Modifier.weight(1f),
                            placeholder = {
                                Text("add an item…", fontFamily = FontFamily.Monospace)
                            },
                            singleLine = true, shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = p.cream,
                                unfocusedContainerColor = p.cream,
                                focusedBorderColor = p.leaf,
                                unfocusedBorderColor = p.line))
                        RipeButton("Add", {
                            if (newItem.isNotBlank()) { onAddItem(newItem); newItem = "" }
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (items.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShelfIllustration(sparse = true)
                            Text("A blank receipt.",
                                style = MaterialTheme.typography.headlineSmall, color = p.ink)
                            Text("Add items above, or auto-add what is low or expiring from your pantry.",
                                style = MaterialTheme.typography.bodyMedium, color = p.inkSoft)
                        }
                    }
                }
                grouped.forEach { (category, groupItems) ->
                    item(key = "aisle-$category") {
                        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(categoryColor(category, p)))
                            Text(category.uppercase(), fontSize = 11.sp,
                                fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp,
                                color = categoryColor(category, p))
                            Box(Modifier.weight(1f).height(1.dp).background(p.line))
                        }
                    }
                    items(groupItems, key = { it.id }) { item ->
                        Row(Modifier.fillMaxWidth().animateItem(),
                            verticalAlignment = Alignment.CenterVertically) {
                            ReceiptCheck(item.checked, { onToggle(item) }, item.name)
                            Column(Modifier.weight(1f, fill = false)) {
                                SweepText(item.name, item.checked, p.ink)
                                MonoText("${formatQty(item.quantity)} ${item.unit}",
                                    11, p.inkSoft, FontWeight.Normal)
                            }
                            DottedLeader(Modifier.weight(1f).padding(horizontal = 8.dp))
                            MonoText(item.priceCents?.let { formatMoney(it) } ?: "—",
                                14, if (item.checked) p.inkSoft else p.ink)
                            IconButton(onClick = { onDeleteItem(item) },
                                modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Filled.Close, tint = p.inkSoft,
                                    contentDescription = "Remove ${item.name}",
                                    modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }
        }

        // Pinned till total, like the foot of a receipt.
        Column(Modifier.fillMaxWidth().background(p.leafDeep)
            .padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("EST. TOTAL · LAST PRICES", fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp,
                        color = p.amber)
                    Row(verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(formatMoney(total), fontFamily = FontFamily.Monospace,
                            fontSize = 28.sp, fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color(0xFFFFF6E8))
                        Text("${openItems.size} to get · ${items.size - openItems.size} in basket",
                            style = MaterialTheme.typography.bodySmall,
                            color = androidx.compose.ui.graphics.Color(0xFFC9DCC2))
                    }
                }
                TextButton(onClick = onClearChecked) {
                    Text("Clear checked", color = p.amber)
                }
                if (current != null && (current.isTemplate || realLists.size > 1)) {
                    TextButton(onClick = { confirmDeleteList = true }) {
                        Text(if (current.isTemplate) "Delete template" else "Delete list",
                            color = androidx.compose.ui.graphics.Color(0xFFC9DCC2))
                    }
                }
            }
            if (!isPro) {
                Text("Free plan: 1 list. Pro adds unlimited lists, templates and auto-list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color(0xFFC9DCC2))
            }
        }
    }

    if (confirmDeleteList && current != null) {
        AlertDialog(onDismissRequest = { confirmDeleteList = false },
            title = { Text("Delete ${current.name}?") },
            text = { Text("The list and its items will be removed. This cannot be undone.") },
            confirmButton = {
                Button(onClick = { onDeleteList(current); confirmDeleteList = false }) {
                    Text("Delete")
                }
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
                    OutlinedTextField(name, { name = it }, label = { Text("Name") },
                        singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(asTemplate, { asTemplate = it })
                        Text("Save as template (Pro)")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onCreateList(name, asTemplate)) showNewList = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewList = false }) { Text("Cancel") }
            })
    }
}
