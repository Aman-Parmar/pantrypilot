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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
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
                     onSave: (PantryItem) -> Boolean, onDelete: (PantryItem) -> Unit,
                     onFinish: (PantryItem, Boolean) -> Unit, onBack: () -> Unit) {
    // Saveable so rotation/process death mid-edit loses nothing.
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var qty by rememberSaveable { mutableStateOf(formatQty(initial?.quantity ?: 1.0)) }
    var unit by rememberSaveable { mutableStateOf(initial?.unit ?: "item") }
    var location by rememberSaveable {
        mutableStateOf(
            if (initial != null && initial.location !in LOCATIONS) "Custom…"
            else initial?.location ?: "Fridge")
    }
    var customLocation by rememberSaveable {
        mutableStateOf(if (initial != null && initial.location !in LOCATIONS) initial.location else "")
    }
    var category by rememberSaveable { mutableStateOf(initial?.category ?: "Produce") }
    var lowThreshold by rememberSaveable { mutableStateOf(formatQty(initial?.lowThreshold ?: 0.0)) }
    var price by rememberSaveable {
        mutableStateOf(initial?.lastPriceCents?.let { "%.2f".format(it / 100.0) } ?: "")
    }
    var notes by rememberSaveable { mutableStateOf(initial?.notes ?: "") }
    var expiryTouched by rememberSaveable { mutableStateOf(initial != null) }
    var expiryDay by rememberSaveable {
        mutableStateOf<Long?>(initial?.expiryEpochDay
            ?: LocalDate.now().plusDays(suggestedShelfLifeDays(category, location).toLong()).toEpochDay())
    }
    var photoUri by rememberSaveable { mutableStateOf(initial?.photoUri) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Persist read access so the photo still loads after reboot.
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            photoUri = uri.toString()
        }
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    fun refreshExpirySuggestion() {
        if (initial == null && !expiryTouched) {
            val loc = if (location == "Custom…") "Pantry" else location
            expiryDay = LocalDate.now()
                .plusDays(suggestedShelfLifeDays(category, loc).toLong()).toEpochDay()
        }
    }
    val qtyValue = qty.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
    val lowValue = lowThreshold.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
    val priceValue = if (price.isBlank()) null else priceStringToCents(price)
    val inputsValid = qtyValue != null && lowValue != null && (price.isBlank() || priceValue != null)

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
            OutlinedTextField(qty, { qty = it }, Modifier.weight(1f), label = { Text("Quantity") },
                singleLine = true, isError = qtyValue == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(price, { price = it }, Modifier.weight(1f),
                label = { Text("Last price $ (optional)") }, singleLine = true,
                isError = price.isNotBlank() && priceValue == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        Text("Unit", style = MaterialTheme.typography.titleSmall)
        FlowRowChips(UNITS, unit) { unit = it }
        Text("Location", style = MaterialTheme.typography.titleSmall)
        FlowRowChips(LOCATIONS + "Custom…", location) { location = it; refreshExpirySuggestion() }
        if (location == "Custom…") {
            OutlinedTextField(customLocation, { customLocation = it }, Modifier.fillMaxWidth(),
                label = { Text("Custom location") }, singleLine = true)
        }
        Text("Category", style = MaterialTheme.typography.titleSmall)
        FlowRowChips(CATEGORIES, category) { category = it; refreshExpirySuggestion() }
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
                        TextButton(onClick = { expiryDay = null; expiryTouched = true }) { Text("No date") }
                    }
                }
            }
        }
        OutlinedTextField(lowThreshold, { lowThreshold = it }, Modifier.fillMaxWidth(),
            label = { Text("Low-stock threshold (0 = off)") },
            supportingText = { Text("Auto-list suggests rebuying at or below this quantity.") },
            singleLine = true, isError = lowValue == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notes") })
        photoUri?.let { uriString ->
            var bitmap by remember(uriString) { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(uriString) {
                bitmap = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                            val bytes = input.readBytes()
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                            var sample = 1
                            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                                BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
                        }
                    } catch (_: Exception) { null }
                }
            }
            bitmap?.let { bmp ->
                Image(bmp, contentDescription = "Photo of ${name.ifBlank { "item" }}",
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentScale = ContentScale.Crop)
            }
        }
        OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) },
            modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (photoUri == null) "Add a photo (optional, stays on phone)" else "Photo attached — tap to change")
        }
        if (!inputsValid) {
            Text("Quantity, threshold and price must be numbers (0 or more).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = {
            if (name.isBlank() || !inputsValid) return@Button
            val saved = onSave(PantryItem(
                id = initial?.id ?: 0, name = name.trim(),
                quantity = qtyValue ?: 1.0, unit = unit,
                location = if (location == "Custom…") customLocation.trim().ifBlank { "Pantry" } else location,
                category = category, expiryEpochDay = expiryDay,
                lowThreshold = lowValue ?: 0.0,
                barcode = scannedBarcode ?: initial?.barcode,
                photoUri = photoUri,
                lastPriceCents = priceValue,
                notes = notes,
                createdAt = initial?.createdAt ?: System.currentTimeMillis()
            ))
            // If the free limit blocked the save, stay here with input intact.
            if (saved) onBack()
        }, modifier = Modifier.fillMaxWidth().height(54.dp),
            enabled = name.isNotBlank() && inputsValid) {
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
                OutlinedButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete item")
                }
            }
        }
    }
    if (confirmDelete && initial != null) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${initial.name}?") },
            text = { Text("This removes the item without logging it as used or thrown. This cannot be undone.") },
            confirmButton = {
                Button(onClick = { confirmDelete = false; onDelete(initial); onBack() }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            })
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
                        expiryTouched = true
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
            var cameraError by remember { mutableStateOf<String?>(null) }
            if (cameraError != null) {
                EmptyCard("Camera could not start.",
                    "$cameraError Manual entry works without the camera.",
                    onBack, "Add manually instead")
            } else {
                AndroidView(factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    val executor = Executors.newSingleThreadExecutor()
                    val scanner = BarcodeScanning.getClient()
                    val scanned = AtomicBoolean(false)
                    previewView.tag = arrayOf<Any?>(null, executor, scanner)
                    providerFuture.addListener({
                        try {
                            val provider = providerFuture.get()
                            (previewView.tag as Array<Any?>)[0] = provider
                            val preview = Preview.Builder().build()
                                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                            analysis.setAnalyzer(executor) { imageProxy ->
                                val media = imageProxy.image
                                if (media != null && !scanned.get()) {
                                    val image = InputImage.fromMediaImage(
                                        media, imageProxy.imageInfo.rotationDegrees)
                                    scanner.process(image)
                                        .addOnSuccessListener { barcodes: List<Barcode> ->
                                            val value = barcodes.firstOrNull()?.rawValue
                                            if (!value.isNullOrBlank() &&
                                                scanned.compareAndSet(false, true)) {
                                                onScanned(value)
                                            }
                                        }
                                        .addOnCompleteListener { imageProxy.close() }
                                } else {
                                    imageProxy.close()
                                }
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(
                                lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA,
                                preview, analysis)
                        } catch (e: Exception) {
                            cameraError = e.message ?: "No usable back camera was found."
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }, modifier = Modifier.fillMaxWidth().weight(1f),
                    onRelease = { previewView ->
                        // Release camera, analyzer thread and ML Kit client.
                        val parts = previewView.tag as? Array<*>
                        (parts?.getOrNull(0) as? ProcessCameraProvider)?.unbindAll()
                        (parts?.getOrNull(1) as? java.util.concurrent.ExecutorService)?.shutdown()
                        (parts?.getOrNull(2) as? com.google.mlkit.vision.barcode.BarcodeScanner)?.close()
                    })
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }
    }
}
