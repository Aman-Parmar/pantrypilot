package com.singhsec.pantrypilot.ui

import android.Manifest
import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import android.os.Build
import com.singhsec.pantrypilot.domain.useStep
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.singhsec.pantrypilot.data.PantryItem
import kotlinx.coroutines.launch

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Shelf", Icons.Filled.Kitchen),
    PANTRY("Pantry", Icons.Filled.Inventory2),
    LISTS("List", Icons.Filled.ShoppingBasket),
    RECIPES("Cook", Icons.Filled.RestaurantMenu),
    MORE("More", Icons.Filled.MoreHoriz)
}

sealed interface Route {
    data object Tabs : Route
    data class EditItem(val item: PantryItem?, val barcode: String? = null) : Route
    data object Scan : Route
    data object Paywall : Route
    data object Waste : Route
    data object PriceCalc : Route
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryLedgerApp(vm: PantryViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val pantry by vm.pantry.collectAsStateWithLifecycle()
    val lists by vm.lists.collectAsStateWithLifecycle()
    val listItems by vm.selectedListItems.collectAsStateWithLifecycle()
    val realListItems by vm.realListItems.collectAsStateWithLifecycle()
    val selectedListId by vm.selectedListId.collectAsStateWithLifecycle()
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val waste by vm.waste.collectAsStateWithLifecycle()
    val isPro by vm.isPro.collectAsStateWithLifecycle()
    val offers by vm.billing.offers.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val billingMessage by vm.billing.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var route by remember { mutableStateOf<Route>(Route.Tabs) }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }
    LaunchedEffect(billingMessage) {
        billingMessage?.let { snackbar.showSnackbar(it); vm.billing.clearMessage() }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) vm.showMessage(
            "Notifications are off, so expiry reminders cannot show. " +
            "You can allow them in Android Settings > Apps > PantryLedger.")
    }
    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Only the export kind is kept (saveable across process death while the
    // file picker is open); content is generated fresh at write time.
    var pendingExportJson by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        val isJson = pendingExportJson
        if (uri != null && isJson != null) {
            scope.launch {
                try {
                    val content = if (isJson) vm.exportJsonString() else vm.exportCsvString()
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(content.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("could not open that file")
                    vm.showMessage("Exported. Keep that file somewhere safe — it is your backup.")
                } catch (e: Exception) {
                    vm.showMessage("Export failed: ${e.message}")
                }
            }
        }
        pendingExportJson = null
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = context.contentResolver.openInputStream(uri)?.use { input ->
                        // Cap import size so a huge/hostile file cannot OOM the app.
                        val limit = 10_000_000
                        val buffer = ByteArray(64 * 1024)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > limit) throw IllegalArgumentException(
                                "that file is too large to import (over 10 MB)")
                            out.write(buffer, 0, read)
                        }
                        out.toString(Charsets.UTF_8.name())
                    } ?: ""
                    vm.importData(text, isJson = text.trimStart().startsWith("{"))
                } catch (e: Exception) {
                    vm.showMessage("Import failed: ${e.message}")
                }
            }
        }
    }

    PantryTheme(darkMode = settings.darkMode) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!settings.onboarded) {
                OnboardingScreen(
                    onStarter = { vm.seedStarterPantry() },
                    onEmpty = { vm.completeOnboarding() })
                return@Surface
            }
            BackHandler(enabled = route != Route.Tabs) { route = Route.Tabs }
            Scaffold(
                snackbarHost = { SnackbarHost(snackbar) },
                topBar = {
                    if (route != Route.Tabs) {
                        val p = market()
                        Row(Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconButton(onClick = { route = Route.Tabs },
                                modifier = Modifier.size(48.dp)) {
                                Box(Modifier.size(40.dp).clip(CircleShape)
                                    .background(p.paper)
                                    .border(1.dp, p.line, CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back",
                                        tint = p.ink)
                                }
                            }
                            Text(when (route) {
                                is Route.EditItem -> "Pantry item"
                                Route.Scan -> "Scan to stock"
                                Route.Paywall -> "PantryLedger Pro"
                                Route.Waste -> "Waste log"
                                Route.PriceCalc -> "Price compare"
                                Route.Tabs -> "PantryLedger"
                            }, style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold, color = p.ink)
                        }
                    }
                },
                bottomBar = {
                    if (route == Route.Tabs) {
                        MarketNavBar(selected = tab, onSelect = { tab = it })
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (val r = route) {
                        is Route.EditItem -> ItemEditorScreen(
                            initial = r.item, scannedBarcode = r.barcode,
                            onSave = { vm.savePantryItem(it) },
                            onDelete = { vm.deletePantryItem(it) },
                            onFinish = { item, thrown -> vm.finishItem(item, thrown) },
                            onBack = { route = Route.Tabs })
                        Route.Scan -> BarcodeScanScreen(
                            onScanned = { code ->
                                // Restock scan: known item opens with one more unit.
                                val known = pantry.firstOrNull { it.barcode == code }
                                    ?.let { it.copy(quantity = it.quantity + useStep(it.unit)) }
                                route = Route.EditItem(known, barcode = code)
                            },
                            onBack = { route = Route.Tabs })
                        Route.Paywall -> PaywallScreen(offers, isPro,
                            onBuy = { offer -> (context as? Activity)?.let { vm.billing.launchPurchase(it, offer) } },
                            onRestore = { vm.billing.refresh(); vm.showMessage("Checking Google Play for previous purchases…") },
                            onClose = { route = Route.Tabs })
                        Route.Waste -> WasteScreen(waste, isPro, onUpgrade = { route = Route.Paywall })
                        Route.PriceCalc -> PriceCalcScreen()
                        Route.Tabs -> when (tab) {
                            Tab.HOME -> HomeScreen(pantry, realListItems.count { !it.checked }, isPro,
                                onItem = { route = Route.EditItem(it) },
                                onUseOne = { vm.useOne(it) },
                                onAutoList = { if (isPro) { vm.autoAddToList(); tab = Tab.LISTS } else route = Route.Paywall },
                                onGoLists = { tab = Tab.LISTS },
                                onGoPantry = { tab = Tab.PANTRY },
                                onScan = { route = Route.Scan })
                            Tab.PANTRY -> PantryScreen(pantry, isPro,
                                onItem = { route = Route.EditItem(it) },
                                onUseOne = { vm.useOne(it) },
                                onAdd = { route = Route.EditItem(null) },
                                onScan = { route = Route.Scan })
                            Tab.LISTS -> ListsScreen(lists, selectedListId, listItems, isPro,
                                onSelect = { vm.selectList(it) },
                                onCreateList = { name, template -> vm.createList(name, template) },
                                onDeleteList = { vm.deleteList(it) },
                                onAddItem = { vm.addListItem(it) },
                                onToggle = { vm.toggleListItem(it) },
                                onDeleteItem = { vm.deleteListItem(it) },
                                onClearChecked = { vm.clearChecked() },
                                onAutoList = { if (isPro) vm.autoAddToList() else route = Route.Paywall },
                                onApplyTemplate = { vm.applyTemplate(it) },
                                onPriceCalc = { route = Route.PriceCalc })
                            Tab.RECIPES -> RecipesScreen(recipes, pantry, isPro,
                                onSave = { vm.saveRecipe(it) },
                                onDelete = { vm.deleteRecipe(it) },
                                onAddMissing = { vm.addMissingToList(it); tab = Tab.LISTS },
                                onUpgrade = { route = Route.Paywall })
                            Tab.MORE -> MoreScreen(settings, isPro,
                                onDarkMode = { vm.setDarkMode(it) },
                                onReminders = { vm.setReminders(it) },
                                onReminderDays = { vm.setReminderDays(it) },
                                onExportJson = {
                                    pendingExportJson = true
                                    exportLauncher.launch("pantryledger-backup.json")
                                },
                                onExportCsv = {
                                    pendingExportJson = false
                                    exportLauncher.launch("pantryledger-pantry.csv")
                                },
                                onImport = { importLauncher.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*")) },
                                onWaste = { route = Route.Waste },
                                onPriceCalc = { route = Route.PriceCalc },
                                onPaywall = { route = Route.Paywall },
                                onRequestNotifications = { requestNotifications() })
                        }
                    }
                }
            }
        }
    }
}
