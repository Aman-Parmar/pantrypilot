package com.singhsec.pantrypilot.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.singhsec.pantrypilot.billing.BillingManager
import com.singhsec.pantrypilot.data.*
import com.singhsec.pantrypilot.domain.*
import com.singhsec.pantrypilot.reminders.Reminders
import com.singhsec.pantrypilot.wear.WearSync
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import java.time.LocalDate

const val FREE_PANTRY_LIMIT = 50
const val FREE_LIST_LIMIT = 1

class PantryViewModel(app: Application) : AndroidViewModel(app) {
    private val db = PantryDatabase.get(app)
    private val settingsStore = SettingsStore(app)
    val billing = BillingManager(app)

    val pantry: StateFlow<List<PantryItem>> = db.pantry().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val lists: StateFlow<List<ShoppingList>> = db.lists().observeLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recipes: StateFlow<List<Recipe>> = db.recipes().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val waste: StateFlow<List<WasteEntry>> = db.waste().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val isPro: StateFlow<Boolean> = combine(billing.isPro, settings) { b, s -> b || s.proCached }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _selectedListId = MutableStateFlow<Long?>(null)
    val selectedListId: StateFlow<Long?> = _selectedListId

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedListItems: StateFlow<List<ListItem>> = combine(lists, _selectedListId) { ls, sel ->
        resolveListId(ls.map { it.id to it.isTemplate }, sel)
    }.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else db.lists().observeItems(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Items of the real shopping list (never a template being edited):
     * what the watch and the home count must show. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val realListItems: StateFlow<List<ListItem>> = combine(lists, _selectedListId) { ls, sel ->
        realListId(ls.map { it.id to it.isTemplate }, sel)
    }.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else db.lists().observeItems(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun showMessage(m: String) { _message.value = m }
    fun clearMessage() { _message.value = null }

    // Watch sync is a Pro feature. Gate on the last known entitlement; until
    // settings/billing have answered once, push nothing (never clear the watch
    // on a cold-start race).
    @Volatile private var proGate: Boolean? = null
    @Volatile private var watchPushed = false

    init {
        billing.start()
        viewModelScope.launch {
            // Refresh the offline Pro cache in both directions once Play answers:
            // a lapsed or refunded subscription must stop counting as Pro.
            billing.entitlementKnown.collect { known ->
                if (known != null) {
                    proGate = known
                    settingsStore.setProCached(known)
                }
            }
        }
        viewModelScope.launch {
            if (proGate == null) proGate = settingsStore.settings.first().proCached
            // Ensure a first list exists (once — deleting lists later is respected).
            if (db.lists().allListsOnce().none { !it.isTemplate }) {
                db.lists().insertList(ShoppingList(name = "Groceries"))
            }
        }
        viewModelScope.launch {
            combine(pantry, realListItems, isPro) { p, items, pro -> Triple(p, items, pro) }
                .collect { (p, items, pro) ->
                    val gate = proGate
                    if (gate != null) {
                        if (pro || gate) {
                            WearSync.push(getApplication(), p, items); watchPushed = true
                        } else if (watchPushed) {
                            // Pro ended: clear the watch copy; phone data is untouched.
                            WearSync.push(getApplication(), emptyList(), emptyList())
                            watchPushed = false
                        }
                    }
                    try {
                        com.singhsec.pantrypilot.widget.PantryWidget()
                            .updateAll(getApplication())
                    } catch (_: Exception) { }
                }
        }
    }

    fun selectList(id: Long) { _selectedListId.value = id }

    /**
     * False if the free limit blocks a brand-new item, so the editor stays open
     * with the user's input intact instead of discarding it. Existing data is
     * never touched by the limit.
     */
    fun savePantryItem(rawItem: PantryItem, mergeDuplicates: Boolean = true): Boolean {
        val item = rawItem.copy(unit = canonicalUnit(rawItem.unit),
            location = canonicalLocation(rawItem.location),
            category = canonicalCategory(rawItem.category))
        if (item.id == 0L) {
            val existing = if (mergeDuplicates) pantry.value.firstOrNull {
                mergeKey(it.name, it.unit, it.location) == mergeKey(item.name, item.unit, item.location)
            } else null
            if (pantryAddBlocked(isPro.value, pantry.value.size, FREE_PANTRY_LIMIT, existing != null)) {
                showMessage("Free plan holds $FREE_PANTRY_LIMIT pantry items. Pro removes the limit — your existing items stay yours either way.")
                return false
            }
            viewModelScope.launch {
                if (existing != null) {
                    val merged = mergeFields(existing.quantity, existing.expiryEpochDay,
                        existing.barcode, existing.lastPriceCents, item.quantity,
                        item.expiryEpochDay, item.barcode, item.lastPriceCents)
                    db.pantry().update(existing.copy(
                        quantity = merged.quantity,
                        expiryEpochDay = merged.expiryEpochDay,
                        barcode = merged.barcode,
                        lastPriceCents = merged.lastPriceCents,
                        updatedAt = System.currentTimeMillis()))
                    showMessage("Merged into existing ${existing.name}.")
                } else {
                    db.pantry().insert(item)
                }
                Reminders.schedule(getApplication())
            }
        } else {
            viewModelScope.launch {
                db.pantry().update(item.copy(updatedAt = System.currentTimeMillis()))
                Reminders.schedule(getApplication())
            }
        }
        return true
    }

    fun deletePantryItem(item: PantryItem) { viewModelScope.launch { db.pantry().delete(item) } }

    fun finishItem(item: PantryItem, thrownAway: Boolean) {
        viewModelScope.launch {
            db.waste().insert(WasteEntry(itemName = item.name, thrownAway = thrownAway,
                valueCents = item.lastPriceCents, atEpochDay = LocalDate.now().toEpochDay()))
            db.pantry().delete(item)
            showMessage(if (thrownAway) "Logged as thrown away." else "Logged as used up. Nice.")
        }
    }

    fun useOne(item: PantryItem) {
        viewModelScope.launch {
            val left = useOneRemaining(item.quantity, item.unit)
            if (left == null) finishItem(item, thrownAway = false)
            else db.pantry().update(item.copy(quantity = left, updatedAt = System.currentTimeMillis()))
        }
    }

    /** False if the free limit blocks creation, so the dialog can stay open. */
    fun createList(name: String, isTemplate: Boolean = false): Boolean {
        val realLists = lists.value.count { !it.isTemplate }
        if (listCreateBlocked(isPro.value, realLists, FREE_LIST_LIMIT, isTemplate)) {
            showMessage(if (isTemplate) "Templates are a Pro feature."
                else "Free plan includes 1 shopping list. Pro adds unlimited lists and templates.")
            return false
        }
        viewModelScope.launch {
            val id = db.lists().insertList(ShoppingList(name = name.trim().ifBlank { "List" }, isTemplate = isTemplate))
            if (!isTemplate) _selectedListId.value = id
        }
        return true
    }

    fun deleteList(list: ShoppingList) {
        viewModelScope.launch {
            db.lists().deleteList(list)
            if (_selectedListId.value == list.id) _selectedListId.value = null
        }
    }

    /** The list being viewed/edited (may be a template while editing it). */
    fun currentListId(): Long? =
        resolveListId(lists.value.map { it.id to it.isTemplate }, _selectedListId.value)

    /** The shopping list auto-add/template/missing-ingredients should target: never a template. */
    fun currentRealListId(): Long? =
        realListId(lists.value.map { it.id to it.isTemplate }, _selectedListId.value)

    fun addListItem(name: String, qty: Double = 1.0, unit: String = "item",
                    category: String = "Other", priceCents: Long? = null, listId: Long? = currentListId()) {
        val id = listId ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            db.lists().insertItem(ListItem(listId = id, name = name.trim(), quantity = qty,
                unit = unit, category = category, priceCents = priceCents,
                sortOrder = selectedListItems.value.size))
        }
    }

    fun toggleListItem(item: ListItem) {
        viewModelScope.launch { db.lists().updateItem(item.copy(checked = !item.checked)) }
    }
    fun updateListItem(item: ListItem) { viewModelScope.launch { db.lists().updateItem(item) } }
    fun deleteListItem(item: ListItem) { viewModelScope.launch { db.lists().deleteItem(item) } }
    fun clearChecked() {
        val id = currentListId() ?: return
        viewModelScope.launch { db.lists().clearChecked(id) }
    }

    /** Pro: auto-add low-stock + expiring staples to the current list. */
    fun autoAddToList() {
        if (!isPro.value) { showMessage("Auto-list is a Pro feature."); return }
        val id = currentRealListId() ?: return
        viewModelScope.launch {
            // Checked-off items do not block a fresh suggestion.
            val onList = db.lists().allItemsOnce()
                .filter { it.listId == id && !it.checked }
                .map { normalizeName(it.name) }.toSet()
            val suggestions = autoListSuggestions(
                pantry.value.map { PantrySnapshot(it.id, it.name, it.quantity, it.unit, it.category, it.expiryEpochDay, it.lowThreshold, it.lastPriceCents) },
                onList)
            if (suggestions.isEmpty()) { showMessage("Nothing low or expiring — your list is already covered."); return@launch }
            suggestions.forEach { s ->
                db.lists().insertItem(ListItem(listId = id, name = s.name, quantity = s.qty,
                    unit = s.unit, category = s.category, priceCents = s.estPriceCents))
            }
            showMessage("Added ${counted(suggestions.size, "item")}: ${suggestions.joinToString { it.name }}")
        }
    }

    fun applyTemplate(template: ShoppingList) {
        if (!isPro.value) { showMessage("Templates are a Pro feature."); return }
        val id = currentRealListId() ?: return
        viewModelScope.launch {
            val items = db.lists().allItemsOnce().filter { it.listId == template.id }
            val onList = db.lists().allItemsOnce()
                .filter { it.listId == id && !it.checked }
                .map { normalizeName(it.name) }.toSet()
            var added = 0
            items.filter { normalizeName(it.name) !in onList }.forEach {
                db.lists().insertItem(it.copy(id = 0, listId = id, checked = false)); added++
            }
            showMessage("Added ${counted(added, "item")} from ${template.name}.")
        }
    }

    fun saveRecipe(recipe: Recipe) {
        viewModelScope.launch {
            if (recipe.id == 0L) db.recipes().insert(recipe) else db.recipes().update(recipe)
        }
    }
    fun deleteRecipe(recipe: Recipe) { viewModelScope.launch { db.recipes().delete(recipe) } }

    fun addMissingToList(missing: List<String>) {
        val id = currentRealListId()
        if (id == null) { showMessage("Create a shopping list first."); return }
        viewModelScope.launch {
            val onList = db.lists().allItemsOnce()
                .filter { it.listId == id && !it.checked }
                .map { normalizeName(it.name) }.toSet()
            val toAdd = namesToAdd(missing, onList)
            toAdd.forEach { name ->
                db.lists().insertItem(ListItem(listId = id, name = name))
            }
            showMessage(
                if (toAdd.isEmpty()) "Those ingredients are already on your list."
                else "Added ${counted(toAdd.size, "missing ingredient")} to your list.")
        }
    }

    @Volatile private var seeding = false
    fun seedStarterPantry() {
        if (seeding) return
        seeding = true
        viewModelScope.launch {
            if (db.pantry().count() > 0) { settingsStore.setOnboarded(true); seeding = false; return@launch }
            val today = LocalDate.now()
            val starter = listOf(
                Triple("Milk", "Dairy & eggs", "Fridge"), Triple("Eggs", "Dairy & eggs", "Fridge"),
                Triple("Rice", "Pantry staples", "Pantry"), Triple("Pasta", "Pantry staples", "Pantry"),
                Triple("Olive oil", "Pantry staples", "Pantry"), Triple("Frozen peas", "Frozen", "Freezer"),
                Triple("Bread", "Bakery", "Counter"), Triple("Apples", "Produce", "Fridge"),
                Triple("Cheddar", "Dairy & eggs", "Fridge"), Triple("Canned tomatoes", "Pantry staples", "Pantry")
            )
            starter.forEach { (name, cat, loc) ->
                db.pantry().insert(PantryItem(name = name, category = cat, location = loc,
                    quantity = 1.0, lowThreshold = 0.0,
                    expiryEpochDay = today.plusDays(suggestedShelfLifeDays(cat, loc).toLong()).toEpochDay()))
            }
            settingsStore.setOnboarded(true)
            seeding = false
            Reminders.schedule(getApplication())
        }
    }

    fun completeOnboarding() { viewModelScope.launch { settingsStore.setOnboarded(true) } }
    fun setDarkMode(v: String) { viewModelScope.launch { settingsStore.setDarkMode(v) } }
    fun setReminders(v: Boolean) {
        viewModelScope.launch {
            settingsStore.setReminders(v)
            if (v) Reminders.schedule(getApplication(), replace = true)
            else Reminders.cancel(getApplication())
        }
    }
    fun setReminderDays(v: Int) {
        viewModelScope.launch {
            settingsStore.setReminderDays(v)
            Reminders.schedule(getApplication(), replace = true)
        }
    }

    suspend fun exportJsonString(): String = exportJson(
        db.pantry().allOnce(), db.lists().allListsOnce(), db.lists().allItemsOnce(),
        db.recipes().allOnce(), db.waste().allOnce())

    suspend fun exportCsvString(): String = pantryToCsv(db.pantry().allOnce())

    fun importData(text: String, isJson: Boolean) {
        viewModelScope.launch {
            try {
                if (isJson) {
                    val bundle = importJson(text)
                    db.withTransaction {
                        bundle.pantry.forEach { db.pantry().insert(it) }
                        bundle.lists.forEach { (list, items) ->
                            val newId = db.lists().insertList(list)
                            items.forEach { db.lists().insertItem(it.copy(listId = newId)) }
                        }
                        bundle.recipes.forEach { db.recipes().insert(it) }
                        bundle.waste.forEach { db.waste().insert(it) }
                    }
                    Reminders.schedule(getApplication())
                    showMessage("Imported ${counted(bundle.pantry.size, "pantry item")}, ${counted(bundle.lists.size, "list")}, ${counted(bundle.recipes.size, "recipe")}.")
                } else {
                    val items = pantryFromCsv(text)
                    db.withTransaction { items.forEach { db.pantry().insert(it) } }
                    Reminders.schedule(getApplication())
                    showMessage("Imported ${counted(items.size, "pantry item")} from CSV.")
                }
            } catch (e: Exception) {
                showMessage("Import failed: ${e.message ?: "unrecognized file"}")
            }
        }
    }
}
