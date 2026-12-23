package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.singhsec.pantrypilot.billing.OfferInfo
import com.singhsec.pantrypilot.data.*
import com.singhsec.pantrypilot.domain.*

@Composable
fun RecipesScreen(recipes: List<Recipe>, pantry: List<PantryItem>, isPro: Boolean,
                  onSave: (Recipe) -> Unit, onDelete: (Recipe) -> Unit,
                  onAddMissing: (List<String>) -> Unit, onUpgrade: () -> Unit) {
    var editing by remember { mutableStateOf<Recipe?>(null) }
    var showNew by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Cook from pantry", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Your saved recipes, checked against what you actually have. No recipe database, no server.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Button(onClick = { if (isPro) showNew = true else onUpgrade() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp))
                Text(if (isPro) "Save a recipe" else "Save a recipe (Pro)")
            }
        }
        if (recipes.isEmpty()) {
            item { EmptyCard("No recipes saved yet.", "Save the meals you actually cook. PantryLedger shows what is in stock and adds the rest to your shopping list in one tap.") }
        }
        items(recipes, key = { it.id }) { recipe ->
            val ingredients = recipe.ingredients.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val (have, missing) = recipeMatch(ingredients, pantry.map { it.name })
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(recipe.title, style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { editing = recipe }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit ${recipe.title}")
                        }
                        IconButton(onClick = { onDelete(recipe) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${recipe.title}")
                        }
                    }
                    Text("${have.size} of ${ingredients.size} ingredients in stock",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    LinearProgressIndicator(
                        progress = { if (ingredients.isEmpty()) 0f else have.size.toFloat() / ingredients.size },
                        modifier = Modifier.fillMaxWidth())
                    if (have.isNotEmpty()) Text("Have: ${have.joinToString()}",
                        style = MaterialTheme.typography.bodySmall)
                    if (missing.isNotEmpty()) {
                        Text("Missing: ${missing.joinToString()}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error)
                        Button(onClick = { onAddMissing(missing) }) { Text("Add missing to list") }
                    } else if (ingredients.isNotEmpty()) {
                        Text("You can cook this tonight.", style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                    if (recipe.notes.isNotBlank()) Text(recipe.notes, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (showNew || editing != null) {
        val initial = editing ?: Recipe(title = "")
        var title by rememberSaveable(initial.id, showNew) { mutableStateOf(initial.title) }
        var ingredients by rememberSaveable(initial.id, showNew) { mutableStateOf(initial.ingredients) }
        var notes by rememberSaveable(initial.id, showNew) { mutableStateOf(initial.notes) }
        AlertDialog(onDismissRequest = { showNew = false; editing = null },
            title = { Text(if (initial.id == 0L) "Save recipe" else "Edit recipe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(ingredients, { ingredients = it },
                        label = { Text("Ingredients, one per line") }, minLines = 4)
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSave(initial.copy(title = title.ifBlank { "Untitled" }, ingredients = ingredients, notes = notes))
                    showNew = false; editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNew = false; editing = null }) { Text("Cancel") } })
    }
}

@Composable
fun WasteScreen(waste: List<WasteEntry>, isPro: Boolean, onUpgrade: () -> Unit) {
    val stats = wasteStats(waste.map { it.thrownAway to it.valueCents })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Waste log", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Used up vs thrown away. Simple counts from your own log — no scores, no judgement.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!isPro) {
            item {
                EmptyCard("Waste stats are a Pro feature.",
                    "Your log keeps recording either way. Pro shows the used-vs-thrown breakdown and what thrown food cost.",
                    onUpgrade, "See Pro")
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(Modifier.weight(1f), "${stats.usedCount}", "used up")
                    StatCard(Modifier.weight(1f), "${stats.thrownCount}", "thrown away")
                    StatCard(Modifier.weight(1f), formatMoney(stats.thrownValueCents), "thrown value")
                }
            }
            stats.usedPercent?.let { pct ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("$pct% of finished food was used, not thrown.",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        if (waste.isEmpty()) {
            item { EmptyCard("Nothing logged yet.", "When you finish a pantry item, mark it used up or thrown away and it lands here.") }
        }
        items(waste, key = { it.id }) { entry ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (entry.thrownAway) Icons.Filled.DeleteOutline else Icons.Filled.CheckCircle,
                        contentDescription = if (entry.thrownAway) "Thrown away" else "Used up",
                        tint = if (entry.thrownAway) ExpiredRed else MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(entry.itemName, style = MaterialTheme.typography.titleMedium)
                        Text(if (entry.thrownAway) "Thrown away" else "Used up",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    entry.valueCents?.let { Text(formatMoney(it), style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

@Composable
fun PriceCalcScreen() {
    var aPrice by rememberSaveable { mutableStateOf("4.99") }; var aQty by rememberSaveable { mutableStateOf("500") }
    var bPrice by rememberSaveable { mutableStateOf("7.49") }; var bQty by rememberSaveable { mutableStateOf("900") }
    var unit by rememberSaveable { mutableStateOf("g") }
    fun option(label: String, price: String, qty: String): PriceOption? {
        val cents = priceStringToCents(price) ?: return null
        val q = qty.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: return null
        return PriceOption(label, cents, q, unit)
    }
    val options = listOfNotNull(option("Option A", aPrice, aQty), option("Option B", bPrice, bQty))
    val best = cheapestOption(options)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Price-per-unit compare", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Which pack is actually cheaper? Enter both shelf prices and sizes.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRowChips(listOf("g", "kg", "oz", "lb", "ml", "L", "fl oz", "item"), unit) { unit = it }
        PriceOptionCard("Option A", aPrice, { aPrice = it }, aQty, { aQty = it }, unit, best == 0)
        PriceOptionCard("Option B", bPrice, { bPrice = it }, bQty, { bQty = it }, unit, best == 1)
        if (best >= 0 && options.size == 2) {
            val per100 = options.map { pricePer100(it.priceCents, it.qty, it.unit) }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${options[best].label} wins.", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    per100.forEachIndexed { i, v ->
                        if (v != null) Text(
                            "${options[i].label}: ${formatMoney(kotlin.math.round(v).toLong())} ${pricePerUnitLabel(unit)}",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceOptionCard(label: String, price: String, onPrice: (String) -> Unit,
                            qty: String, onQty: (String) -> Unit, unit: String, winner: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label + if (winner) " · cheaper per unit" else "",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = if (winner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(price, onPrice, Modifier.weight(1f), label = { Text("Price $") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(qty, onQty, Modifier.weight(1f), label = { Text("Size ($unit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
        }
    }
}

@Composable
fun PaywallScreen(offers: List<OfferInfo>, isPro: Boolean,
                  onBuy: (OfferInfo) -> Unit, onRestore: () -> Unit) {
    val fallback = listOf(
        OfferInfo("pantrypilot_pro_annual", "Pro Annual — 7-day free trial", "$19.99/year", null, true, hasFreeTrial = true),
        OfferInfo("pantrypilot_pro_monthly", "Pro Monthly", "$3.99/month", null, true),
        OfferInfo("pantrypilot_pro_lifetime", "Pro Lifetime", "$39.99 once", null, false)
    )
    val order = listOf("annual", "monthly", "lifetime")
    val shown = (if (offers.isEmpty()) fallback else offers)
        .sortedBy { offer -> order.indexOfFirst { offer.productId.contains(it) }.let { if (it < 0) 99 else it } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("PantryLedger Pro", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Free keeps 1 list, 50 pantry items, core expiry tracking and export — forever, and your data is never locked. Pro removes the ceilings:",
            style = MaterialTheme.typography.bodyLarge)
        listOf(
            "Unlimited pantry items and shopping lists",
            "Barcode scanning to add items fast",
            "Auto-list from low stock and expiring staples",
            "List templates, recipes-lite, waste stats",
            "Wear OS list check-off, use-first tile and complication"
        ).forEach { line ->
            Row { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp)); Text(line, style = MaterialTheme.typography.bodyLarge) }
        }
        if (isPro) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Text("Pro is active on this device. Thank you.",
                    Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
            }
        } else {
            shown.forEach { offer ->
                Card(Modifier.fillMaxWidth().clickable { onBuy(offer) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(offer.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (offer.hasFreeTrial)
                                Text("7-day free trial, then billed yearly. Cancel anytime in Google Play.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(offer.formattedPrice, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Text(
                if (offers.isEmpty())
                    "US prices shown; Google Play confirms your local price before you pay. Subscriptions renew automatically until cancelled in Google Play settings."
                else
                    "Prices shown are from Google Play for your region. Subscriptions renew automatically until cancelled in Google Play settings.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) { Text("Restore purchases") }
    }
}

@Composable
fun OnboardingScreen(onStarter: () -> Unit, onEmpty: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("PantryLedger", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        Text("Know what you have. Use it before it goes off. Buy only what you need.",
            style = MaterialTheme.typography.headlineSmall)
        listOf(
            "Expiry-first pantry" to "Fridge, freezer and pantry sorted by what to use first, with reminders before dates pass.",
            "A list that builds itself" to "Low stock and expiring staples turn into your shopping list. Check it off on your watch.",
            "Private by design" to "No account, no server, no ads. The app has no internet permission — your kitchen stays on your phone."
        ).forEach { (title, body) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(body, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Button(onClick = onStarter, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text("Start with a starter pantry")
        }
        OutlinedButton(onClick = onEmpty, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text("Start empty")
        }
        Text("Shelf-life dates we suggest are estimates — the date printed on the package always wins.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MoreScreen(settings: AppSettings, isPro: Boolean,
               onDarkMode: (String) -> Unit, onReminders: (Boolean) -> Unit,
               onReminderDays: (Int) -> Unit, onExportJson: () -> Unit, onExportCsv: () -> Unit,
               onImport: () -> Unit, onWaste: () -> Unit, onPriceCalc: () -> Unit,
               onPaywall: () -> Unit, onRequestNotifications: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("More", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            Card(Modifier.fillMaxWidth().clickable(onClick = onPaywall)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (isPro) "Pro active" else "PantryLedger Pro",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(if (isPro) "Unlimited items, barcode, auto-list, watch."
                             else "$3.99/mo · $19.99/yr with 7-day trial · $39.99 lifetime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (v, label) ->
                            FilterChip(selected = settings.darkMode == v, onClick = { onDarkMode(v) },
                                label = { Text(label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Expiry reminders", style = MaterialTheme.typography.titleMedium)
                            Text("A daily nudge for food to use first and low stock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.remindersEnabled, onCheckedChange = {
                            onReminders(it); if (it) onRequestNotifications()
                        })
                    }
                    Text("Remind me before expiry", style = MaterialTheme.typography.bodyMedium)
                    FlowRowChips(listOf("1 day", "2 days", "3 days", "5 days"),
                        "${settings.reminderDaysBefore} day" + if (settings.reminderDaysBefore == 1) "" else "s") { label ->
                        onReminderDays(label.substringBefore(" ").toInt())
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Your data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Export is always free. Files go wherever you choose — that is the backup story, since there is no server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onExportJson, modifier = Modifier.fillMaxWidth()) { Text("Export everything (JSON)") }
                    OutlinedButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) { Text("Export pantry (CSV)") }
                    OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Import JSON or CSV") }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onWaste, modifier = Modifier.weight(1f)) { Text("Waste log") }
                OutlinedButton(onClick = onPriceCalc, modifier = Modifier.weight(1f)) { Text("Price compare") }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("PantryLedger tracks inventory and dates only. Suggested shelf-life dates are estimates; always follow the date printed on the package and your own judgement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { uriHandler.openUri("https://pantrypilot.singhsec.com/pantrypilot-privacy") }) {
                        Text("Privacy policy")
                    }
                    TextButton(onClick = { uriHandler.openUri("https://pantrypilot.singhsec.com/pantrypilot-support") }) {
                        Text("Support — support@singhsec.com")
                    }
                }
            }
        }
    }
}
