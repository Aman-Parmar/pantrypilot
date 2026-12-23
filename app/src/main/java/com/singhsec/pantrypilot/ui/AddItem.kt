@file:OptIn(androidx.camera.core.ExperimentalGetImage::class)

package com.singhsec.pantrypilot.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.singhsec.pantrypilot.data.PantryItem
import com.singhsec.pantrypilot.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditorScreen(initial: PantryItem?, scannedBarcode: String?,
                     onSave: (PantryItem) -> Unit, onDelete: (PantryItem) -> Unit,
                     onFinish: (PantryItem, Boolean) -> Unit, onBack: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var qty by remember { mutableStateOf(formatQty(initial?.quantity ?: 1.0)) }
    var unit by remember { mutableStateOf(initial?.unit ?: "item") }
    var location by remember { mutableStateOf(initial?.location ?: "Fridge") }
    var customLocation by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(initial?.category ?: "Produce") }
    var lowThreshold by remember { mutableStateOf(formatQty(initial?.lowThreshold ?: 0.0)) }
    var price by remember { mutableStateOf(initial?.lastPriceCents?.let { "%.2f".format(it / 100.0) } ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var expiryDay by remember {
        mutableStateOf<Long?>(initial?.expiryEpochDay
            ?: LocalDate.now().plusDays(suggestedShelfLifeDays(category, location).toLong()).toEpochDay())
    }
    var photoUri by remember { mutableStateOf(initial?.photoUri) }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()) { uri -> if (uri != null) photoUri = uri.toString() }
    var showDatePicker by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (initial == null) "Add pantry item" else "Edit item",
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (scannedBarcode != null) {
            Text("Barcode $scannedBarcode scanned on-device. Name it once and duplicates merge automatically.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
            label = { Text("Name") }, placeholder = { Text("Greek yogurt") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(qty, { qty = it }, Modifier.weight(1f), label = { Text("Quantity") }, singleLine = true)
            OutlinedTextField(price, { price = it }, Modifier.weight(1f),
                label = { Text("Last price $ (optional)") }, singleLine = true)
        }
        Text("Unit", style = MaterialTheme.typography.titleSmall)
        FlowRowChips(UNITS, unit) { unit = it }
        Text("Location", style = MaterialTheme.typography.titleSmall)
        FlowRowChips(LOCATIONS + "Custom…", location) { location = it }
        if (location == "Custom…") {
            OutlinedTextField(customLocation, { customLocation = it }, Modifier.fillMaxWidth(),
                label = { Text("Custom location") }, singleLine = true)
        }
        Text("Category", style = MaterialTheme.typography.titleSmall)
        FlowRowChips(CATEGORIES, category) {
            category = it
            if (initial == null) expiryDay = LocalDate.now()
                .plusDays(suggestedShelfLifeDays(it, location).toLong()).toEpochDay()
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Expiry date", style = MaterialTheme.typography.titleMedium)
                        Text(if (expiryDay == null) "No expiry date"
                             else "${LocalDate.ofEpochDay(expiryDay!!)} · ${expiryLabel(expiryDay)}",
                            style = MaterialTheme.typography.bodyMedium)
                        Text("Pre-filled from a typical shelf-life estimate for $category in the ${location.lowercase()}. " +
                            "Estimates only — the printed package date wins.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column {
                        OutlinedButton(onClick = { showDatePicker = true }) { Text("Change") }
                        TextButton(onClick = { expiryDay = null }) { Text("No date") }
                    }
                }
            }
        }
        OutlinedTextField(lowThreshold, { lowThreshold = it }, Modifier.fillMaxWidth(),
            label = { Text("Low-stock threshold (0 = off)") },
            supportingText = { Text("Auto-list suggests rebuying at or below this quantity.") },
            singleLine = true)
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notes") })
        OutlinedButton(onClick = { photoPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (photoUri == null) "Add a photo (optional, stays on phone)" else "Photo attached — tap to change")
        }
        Button(onClick = {
            if (name.isBlank()) return@Button
            onSave(PantryItem(
                id = initial?.id ?: 0, name = name.trim(),
                quantity = qty.toDoubleOrNull() ?: 1.0, unit = unit,
                location = if (location == "Custom…") customLocation.ifBlank { "Pantry" } else location,
                category = category, expiryEpochDay = expiryDay,
                lowThreshold = lowThreshold.toDoubleOrNull() ?: 0.0,
                barcode = scannedBarcode ?: initial?.barcode,
                photoUri = photoUri,
                lastPriceCents = price.toDoubleOrNull()?.let { (it * 100).toLong() },
                notes = notes,
                createdAt = initial?.createdAt ?: System.currentTimeMillis()
            ))
            onBack()
        }, modifier = Modifier.fillMaxWidth().height(54.dp), enabled = name.isNotBlank()) {
            Text("Save item")
        }
        if (initial != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { onFinish(initial, false); onBack() }, modifier = Modifier.weight(1f)) {
                    Text("Used up")
                }
                OutlinedButton(onClick = { onFinish(initial, true); onBack() }, modifier = Modifier.weight(1f)) {
                    Text("Thrown away")
                }
                OutlinedButton(onClick = { onDelete(initial); onBack() }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete item")
                }
            }
        }
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(expiryDay ?: LocalDate.now().toEpochDay())
                .atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        expiryDay = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                    }
                    showDatePicker = false
                }) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowChips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(option) })
        }
    }
}

/** CameraX + ML Kit bundled barcode model. Frames never leave the device. */
@android.annotation.SuppressLint("UnsafeOptInUsageError")
@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScanScreen(onScanned: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    LaunchedEffect(Unit) { if (!hasPermission) launcher.launch(Manifest.permission.CAMERA) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Scan barcode", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Point the camera at a product barcode. Scanning runs on this phone — no image is uploaded, and the app has no internet permission.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!hasPermission) {
            EmptyCard("Camera permission needed for scanning.",
                "Manual entry works without it. Grant camera access only if you want barcode add.",
                { launcher.launch(Manifest.permission.CAMERA) }, "Allow camera")
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Add manually instead") }
        } else {
            val lifecycleOwner = LocalLifecycleOwner.current
            var scanned by remember { mutableStateOf(false) }
            AndroidView(factory = { ctx ->
                val previewView = PreviewView(ctx)
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val scanner = BarcodeScanning.getClient()
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    analysis.setAnalyzer(Executors.newSingleThreadExecutor()) { imageProxy ->
                        val media = imageProxy.image
                        if (media != null && !scanned) {
                            val image = InputImage.fromMediaImage(media, imageProxy.imageInfo.rotationDegrees)
                            scanner.process(image)
                                .addOnSuccessListener { barcodes: List<Barcode> ->
                                    val value = barcodes.firstOrNull()?.rawValue
                                    if (!value.isNullOrBlank() && !scanned) {
                                        scanned = true
                                        onScanned(value)
                                    }
                                }
                                .addOnCompleteListener { imageProxy.close() }
                        } else {
                            imageProxy.close()
                        }
                    }
                    try {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    } catch (_: Exception) { }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }, modifier = Modifier.fillMaxWidth().weight(1f))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }
    }
}
