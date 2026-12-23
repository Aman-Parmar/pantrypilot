@file:OptIn(androidx.camera.core.ExperimentalGetImage::class)

package com.singhsec.pantrypilot.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.singhsec.pantrypilot.data.PantryItem
import com.singhsec.pantrypilot.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditorScreen(initial: PantryItem?, scannedBarcode: String?,
                     onSave: (PantryItem) -> Boolean, onDelete: (PantryItem) -> Unit,
                     onFinish: (PantryItem, Boolean) -> Unit, onBack: () -> Unit) {
    val p = market()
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

    @Composable fun fieldColors() = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = p.paper, unfocusedContainerColor = p.paper,
        focusedBorderColor = p.leaf, unfocusedBorderColor = p.line)

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CategoryGlyph(category, size = 56.dp)
                Column(Modifier.weight(1f)) {
                    Eyebrow(if (initial == null) "Stock the shelf" else "On the shelf")
                    Text(if (initial == null) "Add an item" else "Edit item",
                        style = MaterialTheme.typography.displaySmall, color = p.ink)
                }
            }
            if (scannedBarcode != null) {
                Row(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(p.sprout.copy(alpha = if (p.dark) 0.20f else 0.15f))
                    .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = p.leaf)
                    Column {
                        MonoText(scannedBarcode, 14, p.ink)
                        Text("Scanned on-device. Name it once and duplicates merge automatically.",
                            style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("What is it?", p.amber)
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("Greek yogurt") }, singleLine = true,
                    shape = RoundedCornerShape(18.dp), colors = fieldColors(),
                    textStyle = MaterialTheme.typography.titleLarge)
            }

            // Big forgiving quantity stepper.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("How much?", p.amber)
                Row(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.paper)
                    .border(1.dp, p.line, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    StepperButton(Icons.Filled.Remove, "Less") {
                        val next = ((qtyValue ?: 0.0) - useStep(unit)).coerceAtLeast(0.0)
                        qty = formatQty(next)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        OutlinedTextField(qty, { qty = it }, Modifier.width(130.dp),
                            singleLine = true, isError = qtyValue == null,
                            shape = RoundedCornerShape(14.dp), colors = fieldColors(),
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        Text(unit, style = MaterialTheme.typography.labelMedium, color = p.inkSoft)
                    }
                    StepperButton(Icons.Filled.Add, "More") {
                        qty = formatQty((qtyValue ?: 0.0) + useStep(unit))
                    }
                }
                FlowRowChips(UNITS, unit) { unit = it }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("Where does it live?", p.amber)
                FlowRowChips(LOCATIONS + "Custom…", location,
                    dotColors = (LOCATIONS + "Custom…").associateWith {
                        if (it == "Custom…") null else locationColor(it, p)
                    }) { location = it; refreshExpirySuggestion() }
                if (location == "Custom…") {
                    OutlinedTextField(customLocation, { customLocation = it },
                        Modifier.fillMaxWidth(), label = { Text("Custom location") },
                        singleLine = true, shape = RoundedCornerShape(16.dp),
                        colors = fieldColors())
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("Category", p.amber)
                FlowRowChips(CATEGORIES, category,
                    dotColors = CATEGORIES.associateWith { categoryColor(it, p) }) {
                    category = it; refreshExpirySuggestion()
                }
            }

            // Expiry ticket with a live dial preview of the chosen date.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow("Use-by date", p.amber)
                Row(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.paper)
                    .border(1.dp, p.line, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ExpiryDial(PantryItem(name = name, expiryEpochDay = expiryDay), size = 64.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (expiryDay == null) "No expiry date"
                             else "${LocalDate.ofEpochDay(expiryDay!!)} · ${expiryLabel(expiryDay)}",
                            style = MaterialTheme.typography.titleMedium, color = p.ink)
                        Text(if (expiryTouched)
                                "The printed package date wins over any estimate."
                             else
                                "Smart default: typical shelf life for $category in the " +
                                    "${location.lowercase()}. Estimates only — the printed " +
                                    "package date wins.",
                            style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { showDatePicker = true }) {
                                Text("Change date", color = p.leaf)
                            }
                            TextButton(onClick = { expiryDay = null; expiryTouched = true }) {
                                Text("No date", color = p.inkSoft)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(price, { price = it }, Modifier.weight(1f),
                    label = { Text("Last price $ (optional)") }, singleLine = true,
                    isError = price.isNotBlank() && priceValue == null,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(lowThreshold, { lowThreshold = it }, Modifier.weight(1f),
                    label = { Text("Low-stock at (0 = off)") }, singleLine = true,
                    isError = lowValue == null,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
            Text("At or below the low-stock amount, auto-list suggests rebuying.",
                style = MaterialTheme.typography.bodySmall, color = p.inkSoft)

            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(),
                label = { Text("Notes") }, shape = RoundedCornerShape(16.dp),
                colors = fieldColors())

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
                                while (bounds.outWidth / sample > 1024 ||
                                    bounds.outHeight / sample > 1024) sample *= 2
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                                    BitmapFactory.Options().apply { inSampleSize = sample })
                                    ?.asImageBitmap()
                            }
                        } catch (_: Exception) { null }
                    }
                }
                bitmap?.let { bmp ->
                    Image(bmp, contentDescription = "Photo of ${name.ifBlank { "item" }}",
                        modifier = Modifier.fillMaxWidth().height(180.dp)
                            .clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Crop)
                }
            }
            QuietButton(
                if (photoUri == null) "Add a photo (optional, stays on phone)"
                else "Photo attached — tap to change",
                { photoPicker.launch(arrayOf("image/*")) },
                Modifier.fillMaxWidth(), Icons.Filled.PhotoCamera)

            if (initial != null) {
                LedgerRule()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuietButton("Used up", { onFinish(initial, false); onBack() },
                        Modifier.weight(1f), Icons.Filled.Check)
                    QuietButton("Thrown away", { onFinish(initial, true); onBack() },
                        Modifier.weight(1f), Icons.Filled.DeleteOutline)
                    IconButton(onClick = { confirmDelete = true },
                        modifier = Modifier.size(54.dp)) {
                        Icon(Icons.Filled.DeleteForever, tint = p.clay,
                            contentDescription = "Delete item")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // Sticky save bar.
        Column(Modifier.fillMaxWidth().background(p.paper)
            .padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (!inputsValid) {
                Text("Quantity, threshold and price must be numbers (0 or more).",
                    style = MaterialTheme.typography.bodySmall, color = p.clay,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            LeafButton(
                if (name.isBlank()) "Name it to shelve it" else "Shelve ${name.trim()}",
                onClick = {
                    if (name.isBlank() || !inputsValid) return@LeafButton
                    val saved = onSave(PantryItem(
                        id = initial?.id ?: 0, name = name.trim(),
                        quantity = qtyValue ?: 1.0, unit = unit,
                        location = if (location == "Custom…")
                            customLocation.trim().ifBlank { "Pantry" } else location,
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
                },
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Kitchen,
                enabled = name.isNotBlank() && inputsValid)
        }
    }

    if (confirmDelete && initial != null) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${initial.name}?") },
            text = { Text("This removes the item without logging it as used or thrown. This cannot be undone.") },
            confirmButton = {
                Button(onClick = { confirmDelete = false; onDelete(initial); onBack() }) {
                    Text("Delete")
                }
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
                        expiryDay = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC"))
                            .toLocalDate().toEpochDay()
                        expiryTouched = true
                    }
                    showDatePicker = false
                }) { Text("Set date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun StepperButton(icon: androidx.compose.ui.graphics.vector.ImageVector,
                          label: String, onClick: () -> Unit) {
    val p = market()
    Box(Modifier.size(56.dp)
        .clip(CircleShape)
        .background(p.leafButton)
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = p.onLeafButton,
            modifier = Modifier.size(26.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowChips(options: List<String>, selected: String,
                 dotColors: Map<String, Color?> = emptyMap(),
                 onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            MarketChip(option, selected = selected == option,
                onClick = { onSelect(option) }, dotColor = dotColors[option])
        }
    }
}

/** CameraX + ML Kit bundled barcode model. Frames never leave the device. */
@android.annotation.SuppressLint("UnsafeOptInUsageError")
@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScanScreen(onScanned: (String) -> Unit, onBack: () -> Unit) {
    val p = market()
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    LaunchedEffect(Unit) { if (!hasPermission) launcher.launch(Manifest.permission.CAMERA) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Masthead(
            eyebrow = "Barcode · on-device",
            title = "Scan to stock",
            standfirst = "Point the camera at a product barcode. Scanning runs on this " +
                "phone — no image is uploaded, and the app has no internet permission.")
        if (!hasPermission) {
            EmptyShelf("Camera permission needed for scanning.",
                "Manual entry works without it. Grant camera access only if you want barcode add.",
                { launcher.launch(Manifest.permission.CAMERA) }, "Allow camera")
            QuietButton("Add manually instead", onBack, Modifier.fillMaxWidth())
        } else {
            val lifecycleOwner = LocalLifecycleOwner.current
            var cameraError by remember { mutableStateOf<String?>(null) }
            if (cameraError != null) {
                EmptyShelf("Camera could not start.",
                    "$cameraError Manual entry works without the camera.",
                    onBack, "Add manually instead")
            } else {
                Box(Modifier.fillMaxWidth().weight(1f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(p.leafDeep)) {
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
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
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
                    }, modifier = Modifier.fillMaxSize(),
                        onRelease = { previewView ->
                            // Release camera, analyzer thread and ML Kit client.
                            val parts = previewView.tag as? Array<*>
                            (parts?.getOrNull(0) as? ProcessCameraProvider)?.unbindAll()
                            (parts?.getOrNull(1) as? java.util.concurrent.ExecutorService)?.shutdown()
                            (parts?.getOrNull(2) as? com.google.mlkit.vision.barcode.BarcodeScanner)?.close()
                        })
                    ScanFrameOverlay(Modifier.fillMaxSize())
                }
            }
            QuietButton("Cancel", onBack, Modifier.fillMaxWidth())
        }
    }
}

/** Viewfinder corner brackets + travelling ripe scan line. */
@Composable
private fun ScanFrameOverlay(modifier: Modifier = Modifier) {
    val p = market()
    val transition = rememberInfiniteTransition(label = "scanline")
    val travel by transition.animateFloat(
        initialValue = 0.12f, targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "travel")
    Canvas(modifier.padding(28.dp)) {
        val w = size.width; val h = size.height
        val len = 56f; val strokeW = 7f
        val corners = listOf(
            Triple(Offset(0f, len), Offset(0f, 0f), Offset(len, 0f)),
            Triple(Offset(w - len, 0f), Offset(w, 0f), Offset(w, len)),
            Triple(Offset(w, h - len), Offset(w, h), Offset(w - len, h)),
            Triple(Offset(len, h), Offset(0f, h), Offset(0f, h - len)),
        )
        corners.forEach { (a, b, c) ->
            drawLine(Color.White, a, b, strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(Color.White, b, c, strokeWidth = strokeW, cap = StrokeCap.Round)
        }
        val y = h * travel
        drawLine(p.ripe, Offset(w * 0.06f, y), Offset(w * 0.94f, y),
            strokeWidth = 4f, cap = StrokeCap.Round)
    }
}
