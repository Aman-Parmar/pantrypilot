package com.singhsec.pantrypilot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.pantrypilot.billing.OfferInfo
import com.singhsec.pantrypilot.data.*
import com.singhsec.pantrypilot.domain.*

// ------------------------------------------------------------------ Recipes

private val RecipeBands = listOf(
    Color(0xFF2E7D4F), Color(0xFFA64B2A), Color(0xFF7A5510),
    Color(0xFF175E63), Color(0xFF644A82), Color(0xFFA63A22),
)

@Composable
fun RecipesScreen(recipes: List<Recipe>, pantry: List<PantryItem>, isPro: Boolean,
                  onSave: (Recipe) -> Unit, onDelete: (Recipe) -> Unit,
                  onAddMissing: (List<String>) -> Unit, onUpgrade: () -> Unit) {
    val p = market()
    var editing by remember { mutableStateOf<Recipe?>(null) }
    var showNew by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Masthead(
                eyebrow = "From your own shelves",
                title = "Cook from\nthe pantry")
            Spacer(Modifier.height(14.dp))
            LeafButton(if (isPro) "Save a recipe" else "Save a recipe (Pro)",
                { if (isPro) showNew = true else onUpgrade() },
                Modifier.fillMaxWidth(), Icons.Filled.Add)
        }
        if (recipes.isEmpty()) {
            item {
                EmptyShelf("No recipes saved yet.",
                    "Save the meals you actually cook. PantryLedger shows what is in stock and adds the rest to your shopping list in one tap.")
            }
        }
        itemsIndexed(recipes, key = { _, it -> it.id }) { index, recipe ->
            val ingredients = recipe.ingredients.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val (have, missing) = recipeMatch(ingredients, pantry.map { it.name })
            val band = RecipeBands[index % RecipeBands.size]
            val ready = ingredients.isNotEmpty() && missing.isEmpty()
            Column(Modifier.fillMaxWidth().animateItem()
                .clip(RoundedCornerShape(20.dp))
                .background(p.paper)
                .border(1.dp, p.line, RoundedCornerShape(20.dp))) {
                // Appetizing header band in a per-recipe market color.
                Box(Modifier.fillMaxWidth().background(band)
                    .padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(recipe.title, style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFFFFF8EE))
                            Text("${have.size} of ${counted(ingredients.size, "ingredient")} in stock",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFF8EE).copy(alpha = 0.85f))
                        }
                        if (ready) Stamp("Cook tonight", Color(0xFFFFF8EE))
                        IconButton(onClick = { editing = recipe }) {
                            Icon(Icons.Filled.Edit, tint = Color(0xFFFFF8EE),
                                contentDescription = "Edit ${recipe.title}")
                        }
                        IconButton(onClick = { onDelete(recipe) }) {
                            Icon(Icons.Filled.DeleteOutline, tint = Color(0xFFFFF8EE),
                                contentDescription = "Delete ${recipe.title}")
                        }
                    }
                }
                Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ReadinessRing(
                        fraction = if (ingredients.isEmpty()) 0f
                            else have.size.toFloat() / ingredients.size,
                        centerText = "${have.size}/${ingredients.size}",
                        color = if (ready) p.sprout else p.amber)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (have.isNotEmpty()) {
                            FlowChips(have.map { it to true })
                        }
                        if (missing.isNotEmpty()) {
                            FlowChips(missing.map { it to false })
                        }
                        if (recipe.notes.isNotBlank()) {
                            Text(recipe.notes, style = MaterialTheme.typography.bodySmall,
                                color = p.inkSoft)
                        }
                    }
                }
                if (missing.isNotEmpty()) {
                    RipeButton("Add ${missing.size} missing to list",
                        { onAddMissing(missing) },
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                            .padding(bottom = 20.dp),
                        Icons.Filled.ShoppingBasket)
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
                    OutlinedTextField(title, { title = it }, label = { Text("Title") },
                        singleLine = true)
                    OutlinedTextField(ingredients, { ingredients = it },
                        label = { Text("Ingredients, one per line") }, minLines = 4)
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSave(recipeFromInput(initial, title, ingredients, notes))
                    showNew = false; editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNew = false; editing = null }) { Text("Cancel") }
            })
    }
}

/** Recipe editor save mapping: blank title becomes "Untitled". */
internal fun recipeFromInput(initial: Recipe, title: String,
                             ingredients: String, notes: String): Recipe =
    initial.copy(title = title.trim().ifBlank { "Untitled" },
        ingredients = ingredients, notes = notes)

/** Ingredient chips: green check = in stock, orange outline = missing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowChips(items: List<Pair<String, Boolean>>) {
    val p = market()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (name, inStock) ->
            Row(Modifier.clip(RoundedCornerShape(50))
                .background(if (inStock) p.sprout.copy(alpha = if (p.dark) 0.22f else 0.16f)
                    else Color.Transparent)
                .border(1.dp, if (inStock) Color.Transparent else p.ripe,
                    RoundedCornerShape(50))
                .padding(horizontal = 9.dp, vertical = 4.dp)
                .semantics {
                    contentDescription = if (inStock) "$name, in stock" else "$name, missing"
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(if (inStock) Icons.Filled.Check else Icons.Filled.Add,
                    contentDescription = null,
                    tint = if (inStock) p.sprout else p.ripe,
                    modifier = Modifier.size(13.dp))
                Text(name, style = MaterialTheme.typography.labelMedium,
                    color = if (inStock) p.ink else p.ripe)
            }
        }
    }
}

// ------------------------------------------------------------------ Waste

@Composable
fun WasteScreen(waste: List<WasteEntry>, isPro: Boolean, onUpgrade: () -> Unit) {
    val p = market()
    val stats = wasteStats(waste.map { it.thrownAway to it.valueCents })
    LazyColumn(Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Masthead(
                eyebrow = "The honest scoreboard",
                title = "Waste log")
        }
        if (!isPro) {
            item {
                EmptyShelf("Waste stats are a Pro feature.",
                    "Your log keeps recording either way. Pro shows the used-vs-thrown breakdown and what thrown food cost.",
                    onUpgrade, "See Pro")
            }
        } else if (waste.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.paper)
                    .border(1.dp, p.line, RoundedCornerShape(20.dp))
                    .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    WasteDonut(stats.usedCount, stats.thrownCount)
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        LegendDot(p.sprout, "${stats.usedCount} used up")
                        LegendDot(p.clay, "${stats.thrownCount} thrown")
                    }
                    DashedDivider()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Thrown value, all time",
                            style = MaterialTheme.typography.bodyMedium, color = p.inkSoft,
                            modifier = Modifier.weight(1f))
                        MonoText(formatMoney(stats.thrownValueCents), 20, p.clay,
                            FontWeight.Bold)
                    }
                }
            }
        }
        if (waste.isEmpty()) {
            item {
                EmptyShelf("Nothing logged yet.",
                    "When you finish a pantry item, mark it used up or thrown away and it lands here.")
            }
        } else {
            item { SectionLabel("Ledger") }
            items(waste, key = { it.id }) { entry ->
                Row(Modifier.fillMaxWidth().animateItem()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.paper)
                    .border(1.dp, p.line, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).clip(CircleShape)
                        .background((if (entry.thrownAway) p.clay else p.sprout)
                            .copy(alpha = if (p.dark) 0.24f else 0.16f)),
                        contentAlignment = Alignment.Center) {
                        Icon(if (entry.thrownAway) Icons.Filled.DeleteOutline
                                else Icons.Filled.Check,
                            contentDescription = if (entry.thrownAway) "Thrown away" else "Used up",
                            tint = if (entry.thrownAway) p.clay else p.sprout,
                            modifier = Modifier.size(19.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(entry.itemName, style = MaterialTheme.typography.titleMedium,
                            color = p.ink)
                        Text(if (entry.thrownAway) "Thrown away" else "Used up",
                            style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                    }
                    entry.valueCents?.let {
                        MonoText((if (entry.thrownAway) "−" else "+") + formatMoney(it),
                            15, if (entry.thrownAway) p.clay else p.sprout)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val p = market()
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(11.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelLarge, color = p.ink)
    }
}

// ------------------------------------------------------------------ Price compare

@Composable
fun PriceCalcScreen() {
    val p = market()
    var aPrice by rememberSaveable { mutableStateOf("4.99") }
    var aQty by rememberSaveable { mutableStateOf("500") }
    var bPrice by rememberSaveable { mutableStateOf("7.49") }
    var bQty by rememberSaveable { mutableStateOf("900") }
    var unit by rememberSaveable { mutableStateOf("g") }
    val options = listOfNotNull(
        priceOptionInput("Option A", aPrice, aQty, unit),
        priceOptionInput("Option B", bPrice, bQty, unit))
    val best = cheapestOption(options)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Masthead(
            eyebrow = "Shelf-edge maths",
            title = "Which pack\nis cheaper?")
        FlowRowChips(listOf("g", "kg", "oz", "lb", "ml", "L", "fl oz", "item"), unit) { unit = it }
        PriceTicket("A", aPrice, { aPrice = it }, aQty, { aQty = it }, unit, best == 0,
            options.getOrNull(0))
        PriceTicket("B", bPrice, { bPrice = it }, bQty, { bQty = it }, unit, best == 1,
            options.getOrNull(1))
        if (best >= 0 && options.size == 2) {
            val per100 = options.map { pricePer100(it.priceCents, it.qty, it.unit) }
            val winner = options[best]
            val loser = options[1 - best]
            val wPer = per100[best]; val lPer = per100[1 - best]
            Column(Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(p.leafDeep)
                .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${winner.label} wins.", style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFFFF8EE), modifier = Modifier.weight(1f))
                    Stamp("Better value", Color(0xFFFFC46B))
                }
                if (wPer != null && lPer != null && lPer > 0) {
                    val saving = ((lPer - wPer) / lPer * 100).toInt()
                    Text("About $saving% cheaper ${pricePerUnitLabel(unit)} than ${loser.label}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD8E8D2))
                }
                DashedDivider(color = Color(0xFF3E6B4C))
                per100.forEachIndexed { i, v ->
                    if (v != null) Row(Modifier.fillMaxWidth()) {
                        Text(options[i].label, fontFamily = PlexMono,
                            fontSize = 13.sp, color = Color(0xFFD8E8D2),
                            modifier = Modifier.weight(1f))
                        MonoText("${formatMoney(kotlin.math.round(v).toLong())} " +
                            pricePerUnitLabel(unit), 14, Color(0xFFFFF8EE))
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceTicket(letter: String, price: String, onPrice: (String) -> Unit,
                        qty: String, onQty: (String) -> Unit, unit: String,
                        winner: Boolean, option: PriceOption?) {
    val p = market()
    Column(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(p.paper)
        .border(if (winner) 2.dp else 1.dp, if (winner) p.sprout else p.line,
            RoundedCornerShape(20.dp))
        .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape)
                .background(if (winner) p.sprout else p.paperAlt),
                contentAlignment = Alignment.Center) {
                Text(letter, fontFamily = NewsreaderDisplay, fontWeight = FontWeight.Bold,
                    fontSize = 20.sp, color = if (winner) Color.White else p.ink)
            }
            Column(Modifier.weight(1f)) {
                Text("Option $letter", style = MaterialTheme.typography.titleMedium, color = p.ink)
                val per = option?.let { pricePer100(it.priceCents, it.qty, it.unit) }
                Text(if (per != null)
                        "${formatMoney(kotlin.math.round(per).toLong())} ${pricePerUnitLabel(unit)}"
                    else "Enter a price and size",
                    fontFamily = PlexMono, fontSize = 13.sp, color = p.inkSoft)
            }
            if (winner) Stamp("Cheaper", p.sprout)
        }
        DashedDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(price, onPrice, Modifier.weight(1f),
                label = { Text("Price $") }, singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = p.cream, unfocusedContainerColor = p.cream,
                    focusedBorderColor = p.leaf, unfocusedBorderColor = p.line))
            OutlinedTextField(qty, onQty, Modifier.weight(1f),
                label = { Text("Size ($unit)") }, singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = p.cream, unfocusedContainerColor = p.cream,
                    focusedBorderColor = p.leaf, unfocusedBorderColor = p.line))
        }
    }
}

/** Parse one price-compare ticket; null when price/size are not usable. */
internal fun priceOptionInput(label: String, price: String, qty: String, unit: String): PriceOption? {
    val cents = priceStringToCents(price) ?: return null
    val q = qty.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: return null
    return PriceOption(label, cents, q, unit)
}

/** Paywall order: annual first, then monthly, then lifetime, unknown last. */
internal fun sortOffers(offers: List<OfferInfo>): List<OfferInfo> {
    val order = listOf("annual", "monthly", "lifetime")
    return offers.sortedBy { offer ->
        order.indexOfFirst { offer.productId.contains(it) }.let { if (it < 0) 99 else it }
    }
}

/** "$19.99/year" -> "≈ $1.67/month, billed yearly". Falls back plainly. */
internal fun perMonthLine(formattedPrice: String): String {
    val amount = Regex("[0-9]+(?:[.,][0-9]{1,2})?").find(formattedPrice)
        ?.value?.replace(',', '.')?.toDoubleOrNull()
    if (amount == null || amount <= 0) return "Billed yearly."
    val symbol = formattedPrice.takeWhile { !it.isDigit() }.trim()
        .ifBlank { "$" }
    return "≈ $symbol${"%.2f".format(java.util.Locale.US, amount / 12)}/month, billed yearly."
}

// ------------------------------------------------------------------ Paywall

@Composable
fun PaywallScreen(offers: List<OfferInfo>, isPro: Boolean,
                  onBuy: (OfferInfo) -> Unit, onRestore: () -> Unit,
                  onClose: () -> Unit = {}) {
    val p = market()
    val fallback = listOf(
        OfferInfo("pantrypilot_pro_annual", "Pro Annual — 7-day free trial", "$19.99/year", null, true, hasFreeTrial = true),
        OfferInfo("pantrypilot_pro_monthly", "Pro Monthly", "$3.99/month", null, true),
        OfferInfo("pantrypilot_pro_lifetime", "Pro Lifetime", "$39.99 once", null, false)
    )
    val shown = sortOffers(if (offers.isEmpty()) fallback else offers)
    // Annual preselected; tapping a plan selects it, CTA buys the selection.
    var selectedId by rememberSaveable {
        mutableStateOf(shown.firstOrNull { it.productId.contains("annual") }?.productId
            ?: shown.firstOrNull()?.productId ?: "")
    }
    val selected = shown.firstOrNull { it.productId == selectedId } ?: shown.firstOrNull()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        // Deep-leaf hero with the shelf illustration.
        Column(Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
            .background(p.leafDeep)
            .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Text("PantryLedger Pro", style = MaterialTheme.typography.titleMedium, color = Color(0xFFFFF8EE)) }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close",
                        tint = Color(0xFFFFF8EE))
                }
            }
            Text("The whole\nmarket shelf.", style = MaterialTheme.typography.displayMedium,
                color = Color(0xFFFFF8EE))
            Text("Free: barcode scanning, 1 list, 50 items, expiry, export. " +
                "Your data is never locked.",
                style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD8E8D2))
            ShelfIllustration(onDark = true)
        }
        Column(Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // Free vs Pro ledger table.
            Column(Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(p.paper)
                .border(1.dp, p.line, RoundedCornerShape(20.dp))
                .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row {
                    Text("", Modifier.weight(1.4f))
                    Text("FREE", fontFamily = PlexMono, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                        letterSpacing = 0.9.sp, color = p.inkSoft,
                        modifier = Modifier.weight(0.7f))
                    Text("PRO", fontFamily = PlexMono, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                        letterSpacing = 0.9.sp, color = p.ripe,
                        modifier = Modifier.weight(0.7f))
                }
                DashedDivider()
                listOf(
                    Triple("Pantry items", "50", "Unlimited"),
                    Triple("Shopping lists", "1", "Unlimited"),
                    Triple("Expiry tracking + reminders", "✓", "✓"),
                    Triple("Export / import", "✓", "✓"),
                    Triple("Barcode scanning", "✓", "✓"),
                    Triple("Auto-list from low + expiring", "—", "✓"),
                    Triple("Templates, recipes, waste stats", "—", "✓"),
                    Triple("Watch check-off, tile, complication", "—", "✓"),
                ).forEach { (feature, free, pro) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(feature, style = MaterialTheme.typography.bodyMedium,
                            color = p.ink, modifier = Modifier.weight(1.4f))
                        Text(free, fontFamily = PlexMono, fontSize = 13.sp,
                            color = p.inkSoft, modifier = Modifier.weight(0.7f))
                        Text(pro, fontFamily = PlexMono, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold, color = p.leaf,
                            modifier = Modifier.weight(0.7f))
                    }
                }
            }
            if (isPro) {
                Row(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.sprout.copy(alpha = if (p.dark) 0.22f else 0.16f))
                    .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = p.sprout)
                    Text("Pro is active on this device. Thank you.",
                        style = MaterialTheme.typography.titleMedium, color = p.ink)
                }
            } else {
                shown.forEach { offer ->
                    val annual = offer.productId.contains("annual")
                    val isSelected = offer.productId == selected?.productId
                    Row(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (annual) p.leafDeep else p.paper)
                        .border(if (isSelected) 2.5.dp else 1.dp,
                            if (isSelected) p.ripe else if (annual) p.leafDeep else p.line,
                            RoundedCornerShape(20.dp))
                        .clickable { selectedId = offer.productId }
                        .semantics {
                            contentDescription = "${offer.title}, ${offer.formattedPrice}"
                        }
                        .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(offer.title, style = MaterialTheme.typography.titleMedium,
                                    color = if (annual) Color(0xFFFFF8EE) else p.ink)
                                if (annual) Stamp("Best value", Color(0xFFFFC46B))
                            }
                            if (annual) {
                                Text(perMonthLine(offer.formattedPrice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD8E8D2))
                            }
                            if (offer.hasFreeTrial) {
                                Text("7-day free trial. Cancel anytime in Google Play.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (annual) Color(0xFFD8E8D2) else p.inkSoft)
                            }
                        }
                        // Perforated ticket stub.
                        Box(Modifier.width(1.dp).height(48.dp)
                            .background(if (annual) Color(0xFF3E6B4C) else p.line))
                        Text(offer.formattedPrice, fontFamily = PlexMono,
                            fontSize = 16.sp, fontWeight = FontWeight.Medium, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                            color = if (annual) Color(0xFFFFC46B) else p.leaf)
                    }
                }
                if (selected?.hasFreeTrial == true) {
                    Column(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(p.paper)
                        .border(1.dp, p.line, RoundedCornerShape(20.dp))
                        .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Today" to "Trial starts. Nothing charged.",
                            "Anytime" to "Cancel in Google Play. No charge.",
                            "Day 7" to "Billed ${selected.formattedPrice} unless cancelled.",
                        ).forEach { (whenLabel, what) ->
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(whenLabel, fontFamily = PlexMono,
                                    fontWeight = FontWeight.Medium, fontSize = 13.sp,
                                    color = p.ripe, modifier = Modifier.width(52.dp))
                                Text(what, style = MaterialTheme.typography.bodyMedium,
                                    color = p.ink)
                            }
                        }
                    }
                }
                selected?.let { offer ->
                    LeafButton(
                        if (offer.hasFreeTrial) "Start 7-day free trial"
                        else "Get Pro · ${offer.formattedPrice}",
                        { onBuy(offer) }, Modifier.fillMaxWidth(),
                        Icons.Filled.WorkspacePremium)
                }
                Text(
                    if (offers.isEmpty())
                        "US prices shown; Google Play confirms your local price before you pay. " +
                            "Subscriptions renew automatically until cancelled in Google Play settings."
                    else
                        "Prices shown are from Google Play for your region. " +
                            "Subscriptions renew automatically until cancelled in Google Play settings.",
                    style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
            }
            QuietButton("Restore purchases", onRestore, Modifier.fillMaxWidth(),
                Icons.Filled.Restore)
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ------------------------------------------------------------------ Onboarding

@Composable
fun OnboardingScreen(onStarter: () -> Unit, onEmpty: () -> Unit) {
    val p = market()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Know what\nyou have.", style = MaterialTheme.typography.displayLarge, color = p.ink)
        Text("Use it before it goes off. Buy only what you need.",
            style = MaterialTheme.typography.headlineSmall, color = p.leaf)
        ShelfIllustration(heightDp = 112)
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            listOf(
                "01" to ("Expiry-first shelf" to
                    "Sorted by what to use first."),
                "02" to ("A list that builds itself" to
                    "Low stock builds your list. Check off on your watch."),
                "03" to ("Private by design" to
                    "No account, no server, no internet permission."),
            ).forEach { (number, pair) ->
                val (title, body) = pair
                LedgerRule()
                Row(Modifier.padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(number, fontFamily = PlexMono, fontWeight = FontWeight.Medium,
                        fontSize = 22.sp, color = p.ripe)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = p.inkSoft)
                    }
                }
            }
            LedgerRule()
        }
        LeafButton("Stock my first shelf", onStarter, Modifier.fillMaxWidth(),
            Icons.Filled.ShoppingBasket)
        QuietButton("Skip — start empty", onEmpty, Modifier.fillMaxWidth())
        Text("Shelf-life dates we suggest are estimates — the date printed on the package always wins.",
            style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
    }
}

// ------------------------------------------------------------------ More / settings

@Composable
fun MoreScreen(settings: AppSettings, isPro: Boolean,
               onDarkMode: (String) -> Unit, onReminders: (Boolean) -> Unit,
               onReminderDays: (Int) -> Unit, onExportJson: () -> Unit, onExportCsv: () -> Unit,
               onImport: () -> Unit, onWaste: () -> Unit, onPriceCalc: () -> Unit,
               onPaywall: () -> Unit, onRequestNotifications: () -> Unit) {
    val p = market()
    val uriHandler = LocalUriHandler.current
    LazyColumn(Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Masthead(eyebrow = "Settings & your data", title = "More")
        }
        item {
            Row(Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(p.leafDeep)
                .clickable(onClick = onPaywall)
                .semantics { contentDescription = "PantryLedger Pro" }
                .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null,
                    tint = Color(0xFFFFC46B), modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (isPro) "Pro active" else "PantryLedger Pro",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFFFFF8EE))
                    Text(if (isPro) "Unlimited items, auto-list, recipes, watch."
                         else "$3.99/mo · $19.99/yr with 7-day trial · $39.99 lifetime",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD8E8D2))
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null,
                    tint = Color(0xFFFFF8EE))
            }
        }
        item {
            SettingsSection("Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark")
                        .forEach { (v, label) ->
                            MarketChip(label, selected = settings.darkMode == v,
                                onClick = { onDarkMode(v) })
                        }
                }
            }
        }
        item {
            SettingsSection("Expiry reminders") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Daily nudge", style = MaterialTheme.typography.titleMedium,
                            color = p.ink)
                    }
                    Switch(checked = settings.remindersEnabled, onCheckedChange = {
                        onReminders(it); if (it) onRequestNotifications()
                    })
                }
                Text("Remind me before expiry",
                    style = MaterialTheme.typography.bodyMedium, color = p.ink)
                FlowRowChips(listOf("1 day", "2 days", "3 days", "5 days"),
                    "${settings.reminderDaysBefore} day" +
                        if (settings.reminderDaysBefore == 1) "" else "s") { label ->
                    onReminderDays(label.substringBefore(" ").toInt())
                }
            }
        }
        item {
            SettingsSection("Your data") {
                Text("Export is always free.",
                    style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                LeafButton("Export everything (JSON)", onExportJson,
                    Modifier.fillMaxWidth(), Icons.Filled.FileDownload)
                QuietButton("Export pantry (CSV)", onExportCsv, Modifier.fillMaxWidth())
                QuietButton("Import JSON or CSV", onImport, Modifier.fillMaxWidth(),
                    Icons.Filled.FileUpload)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuietButton("Waste log", onWaste, Modifier.weight(1f), Icons.Filled.DeleteOutline)
                QuietButton("Price compare", onPriceCalc, Modifier.weight(1f),
                    Icons.Filled.Calculate)
            }
        }
        item {
            SettingsSection("About") {
                Text("PantryLedger tracks inventory and dates only. Suggested shelf-life " +
                    "dates are estimates; always follow the date printed on the package " +
                    "and your own judgement.",
                    style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                Text("Fonts: Newsreader, IBM Plex Sans and IBM Plex Mono, " +
                    "SIL Open Font License 1.1.",
                    style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                TextButton(onClick = {
                    uriHandler.openUri("https://pantrypilot.singhsec.com/pantrypilot-privacy")
                }) { Text("Privacy policy", color = p.leaf) }
                TextButton(onClick = {
                    uriHandler.openUri("https://pantrypilot.singhsec.com/pantrypilot-support")
                }) { Text("Support — support@singhsec.com", color = p.leaf) }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val p = market()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(title)
        Column(Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(p.paper)
            .border(1.dp, p.line, RoundedCornerShape(20.dp))
            .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content)
    }
}
