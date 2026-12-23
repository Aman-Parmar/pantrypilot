package com.singhsec.pantrypilot.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.pantrypilot.data.PantryItem
import com.singhsec.pantrypilot.domain.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature components for the "fresh market shelf" design language.
 * Custom Canvas drawing throughout — no stock card stacks.
 */

// ---------------------------------------------------------------- color language

fun expiryColor(status: ExpiryStatus, p: MarketPalette): Color = when (status) {
    ExpiryStatus.EXPIRED -> p.clay
    ExpiryStatus.TODAY -> p.ripe
    ExpiryStatus.SOON -> p.amber
    ExpiryStatus.OK -> p.sprout
    ExpiryStatus.NONE -> p.inkSoft
}

fun locationColor(location: String, p: MarketPalette): Color = when (location) {
    "Fridge" -> if (p.dark) Color(0xFF6FC7B8) else Color(0xFF1F7A6D)
    "Freezer" -> if (p.dark) Color(0xFF8FC3E8) else Color(0xFF3E7CB1)
    "Pantry" -> if (p.dark) Color(0xFFE8B86B) else Color(0xFFA8741A)
    "Counter" -> if (p.dark) Color(0xFFFFAB91) else Color(0xFFC25E3A)
    "Cellar" -> if (p.dark) Color(0xFFC3A6D9) else Color(0xFF7A5C9E)
    else -> p.sprout
}

fun categoryColor(category: String, p: MarketPalette): Color = when (category) {
    "Produce" -> if (p.dark) Color(0xFF9CCC65) else Color(0xFF558B2F)
    "Dairy & eggs" -> if (p.dark) Color(0xFFFFD54F) else Color(0xFFB8860B)
    "Meat & seafood" -> if (p.dark) Color(0xFFFF8A80) else Color(0xFFB84A39)
    "Bakery" -> if (p.dark) Color(0xFFFFCC80) else Color(0xFFA86A1C)
    "Frozen" -> if (p.dark) Color(0xFF81D4FA) else Color(0xFF3E7CB1)
    "Pantry staples" -> if (p.dark) Color(0xFFD7B98A) else Color(0xFF8D6E3F)
    "Drinks" -> if (p.dark) Color(0xFF4FC3C7) else Color(0xFF1F7A80)
    "Snacks" -> if (p.dark) Color(0xFFFFAB91) else Color(0xFFC25E3A)
    "Household" -> if (p.dark) Color(0xFFB0BEC5) else Color(0xFF607D8B)
    else -> p.inkSoft
}

// ---------------------------------------------------------------- typography helpers

@Composable
fun Eyebrow(text: String, color: Color = market().ripe) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall,
        color = color, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
}

/** Screen masthead: eyebrow + serif headline + optional standfirst. */
@Composable
fun Masthead(eyebrow: String, title: String, standfirst: String? = null,
             titleColor: Color = market().ink) {
    val p = market()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Eyebrow(eyebrow)
        Text(title, style = MaterialTheme.typography.displaySmall, color = titleColor)
        if (standfirst != null) {
            Text(standfirst, style = MaterialTheme.typography.bodyMedium, color = p.inkSoft)
        }
    }
}

@Composable
fun MonoText(text: String, size: Int = 14, color: Color = market().ink,
             weight: FontWeight = FontWeight.SemiBold, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, fontFamily = FontFamily.Monospace,
        fontSize = size.sp, fontWeight = weight, color = color, maxLines = 1)
}

/** Hairline rule with a leaf-dot, like a ruled ledger page. */
@Composable
fun LedgerRule(modifier: Modifier = Modifier, color: Color = market().line) {
    val p = market()
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val y = size.height / 2
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
        drawCircle(p.ripe, radius = 3.5f, center = Offset(size.width / 2, y))
    }
}

@Composable
fun DashedDivider(modifier: Modifier = Modifier, color: Color = market().line) {
    Canvas(modifier.fillMaxWidth().height(2.dp)) {
        val dash = 10f; val gap = 8f
        var x = 0f
        while (x < size.width) {
            drawLine(color, Offset(x, size.height / 2),
                Offset(minOf(x + dash, size.width), size.height / 2), strokeWidth = 2f,
                cap = StrokeCap.Round)
            x += dash + gap
        }
    }
}

/** Rotated rubber-stamp label, e.g. BEST VALUE / COOK TONIGHT. */
@Composable
fun Stamp(text: String, color: Color, modifier: Modifier = Modifier, angle: Float = -6f) {
    Box(modifier.rotate(angle)
        .border(1.5.dp, color, RoundedCornerShape(4.dp))
        .padding(horizontal = 7.dp, vertical = 2.dp)) {
        Text(text.uppercase(), color = color, fontSize = 10.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, maxLines = 1)
    }
}

// ---------------------------------------------------------------- category glyphs

/**
 * Hand-drawn (Canvas) line glyph per food category in a tinted squircle.
 * This is the app's iconography — no generic Material food icons.
 */
@Composable
fun CategoryGlyph(category: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val p = market()
    val tint = categoryColor(category, p)
    Box(modifier.size(size)
        .clip(RoundedCornerShape(size * 0.32f))
        .background(tint.copy(alpha = if (p.dark) 0.22f else 0.14f))
        .semantics { contentDescription = category },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * 0.62f)) {
            val w = this.size.width; val h = this.size.height
            val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(tint, Offset(w * x1, h * y1), Offset(w * x2, h * y2),
                    strokeWidth = w * 0.085f, cap = StrokeCap.Round)
            when (category) {
                "Produce" -> { // leaf
                    val leaf = Path().apply {
                        moveTo(w * 0.22f, h * 0.82f)
                        cubicTo(w * 0.20f, h * 0.40f, w * 0.50f, h * 0.16f, w * 0.86f, h * 0.14f)
                        cubicTo(w * 0.84f, h * 0.55f, w * 0.58f, h * 0.84f, w * 0.22f, h * 0.82f)
                        close()
                    }
                    drawPath(leaf, tint.copy(alpha = 0.25f))
                    drawPath(leaf, tint, style = stroke)
                    line(0.26f, 0.78f, 0.78f, 0.24f)
                }
                "Dairy & eggs" -> { // milk bottle
                    drawRoundRect(tint.copy(alpha = 0.25f), Offset(w * 0.30f, h * 0.34f),
                        Size(w * 0.40f, h * 0.56f), CornerRadius(w * 0.10f))
                    drawRoundRect(tint, Offset(w * 0.30f, h * 0.34f),
                        Size(w * 0.40f, h * 0.56f), CornerRadius(w * 0.10f), style = stroke)
                    line(0.40f, 0.34f, 0.42f, 0.18f); line(0.60f, 0.34f, 0.58f, 0.18f)
                    line(0.38f, 0.16f, 0.62f, 0.16f)
                    line(0.30f, 0.58f, 0.70f, 0.58f)
                }
                "Meat & seafood" -> { // drumstick
                    drawCircle(tint.copy(alpha = 0.25f), w * 0.27f, Offset(w * 0.38f, h * 0.36f))
                    drawCircle(tint, w * 0.27f, Offset(w * 0.38f, h * 0.36f), style = stroke)
                    line(0.56f, 0.54f, 0.78f, 0.76f)
                    drawCircle(tint, w * 0.09f, Offset(w * 0.74f, h * 0.82f), style = stroke)
                    drawCircle(tint, w * 0.09f, Offset(w * 0.86f, h * 0.70f), style = stroke)
                }
                "Bakery" -> { // loaf
                    val loaf = Path().apply {
                        moveTo(w * 0.14f, h * 0.86f)
                        lineTo(w * 0.14f, h * 0.52f)
                        cubicTo(w * 0.14f, h * 0.26f, w * 0.34f, h * 0.16f, w * 0.50f, h * 0.16f)
                        cubicTo(w * 0.66f, h * 0.16f, w * 0.86f, h * 0.26f, w * 0.86f, h * 0.52f)
                        lineTo(w * 0.86f, h * 0.86f); close()
                    }
                    drawPath(loaf, tint.copy(alpha = 0.25f))
                    drawPath(loaf, tint, style = stroke)
                    line(0.34f, 0.38f, 0.42f, 0.48f); line(0.52f, 0.34f, 0.60f, 0.44f)
                }
                "Frozen" -> { // snowflake
                    val cx = 0.5f; val cy = 0.5f
                    for (i in 0 until 6) {
                        val a = i * PI / 3
                        val ex = cx + 0.36f * cos(a).toFloat()
                        val ey = cy + 0.36f * sin(a).toFloat()
                        line(cx, cy, ex, ey)
                        val bx = cx + 0.22f * cos(a).toFloat()
                        val by = cy + 0.22f * sin(a).toFloat()
                        for (s in listOf(-0.7, 0.7)) {
                            line(bx, by, bx + 0.13f * cos(a + s).toFloat(),
                                by + 0.13f * sin(a + s).toFloat())
                        }
                    }
                }
                "Drinks" -> { // cup + straw
                    val cup = Path().apply {
                        moveTo(w * 0.26f, h * 0.30f); lineTo(w * 0.74f, h * 0.30f)
                        lineTo(w * 0.66f, h * 0.88f); lineTo(w * 0.34f, h * 0.88f); close()
                    }
                    drawPath(cup, tint.copy(alpha = 0.25f))
                    drawPath(cup, tint, style = stroke)
                    line(0.56f, 0.30f, 0.70f, 0.10f)
                    line(0.29f, 0.52f, 0.71f, 0.52f)
                }
                "Snacks" -> { // cookie
                    drawCircle(tint.copy(alpha = 0.25f), w * 0.36f, Offset(w * 0.5f, h * 0.5f))
                    drawCircle(tint, w * 0.36f, Offset(w * 0.5f, h * 0.5f), style = stroke)
                    listOf(0.38f to 0.40f, 0.60f to 0.34f, 0.52f to 0.58f, 0.36f to 0.64f, 0.66f to 0.62f)
                        .forEach { (x, y) -> drawCircle(tint, w * 0.045f, Offset(w * x, h * y)) }
                }
                "Household" -> { // spray bottle
                    drawRoundRect(tint.copy(alpha = 0.25f), Offset(w * 0.32f, h * 0.42f),
                        Size(w * 0.36f, h * 0.48f), CornerRadius(w * 0.08f))
                    drawRoundRect(tint, Offset(w * 0.32f, h * 0.42f),
                        Size(w * 0.36f, h * 0.48f), CornerRadius(w * 0.08f), style = stroke)
                    line(0.44f, 0.42f, 0.44f, 0.26f); line(0.44f, 0.26f, 0.72f, 0.20f)
                    line(0.44f, 0.34f, 0.62f, 0.42f)
                }
                "Pantry staples" -> { // jar
                    drawRoundRect(tint.copy(alpha = 0.25f), Offset(w * 0.26f, h * 0.30f),
                        Size(w * 0.48f, h * 0.60f), CornerRadius(w * 0.10f))
                    drawRoundRect(tint, Offset(w * 0.26f, h * 0.30f),
                        Size(w * 0.48f, h * 0.60f), CornerRadius(w * 0.10f), style = stroke)
                    line(0.26f, 0.20f, 0.74f, 0.20f)
                    line(0.26f, 0.52f, 0.74f, 0.52f)
                    drawCircle(tint, w * 0.05f, Offset(w * 0.42f, h * 0.72f))
                    drawCircle(tint, w * 0.05f, Offset(w * 0.60f, h * 0.78f))
                }
                else -> { // market basket
                    val basket = Path().apply {
                        moveTo(w * 0.16f, h * 0.46f); lineTo(w * 0.84f, h * 0.46f)
                        lineTo(w * 0.74f, h * 0.88f); lineTo(w * 0.26f, h * 0.88f); close()
                    }
                    drawPath(basket, tint.copy(alpha = 0.25f))
                    drawPath(basket, tint, style = stroke)
                    val handle = Path().apply {
                        moveTo(w * 0.30f, h * 0.46f)
                        cubicTo(w * 0.34f, h * 0.16f, w * 0.66f, h * 0.16f, w * 0.70f, h * 0.46f)
                    }
                    drawPath(handle, tint, style = stroke)
                    line(0.40f, 0.56f, 0.44f, 0.80f); line(0.60f, 0.56f, 0.56f, 0.80f)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- expiry dial

/**
 * Big countdown numeral inside a freshness arc. The arc drains as the date
 * approaches; color carries the urgency language everywhere it appears.
 */
@Composable
fun ExpiryDial(item: PantryItem, modifier: Modifier = Modifier, size: Dp = 58.dp) {
    val p = market()
    val days = daysUntil(item.expiryEpochDay)
    val status = expiryStatus(item.expiryEpochDay)
    val color = expiryColor(status, p)
    val targetFraction = when {
        days == null -> 0f
        days < 0 -> 1f
        days == 0L -> 1f
        else -> (1f - (days.toFloat() / 30f)).coerceIn(0.10f, 0.96f)
    }
    val fraction by animateFloatAsState(targetFraction, tween(700), label = "dial")
    val numeral = when {
        days == null -> "—"
        days < 0 -> "${-days}"
        else -> "$days"
    }
    val unit = when {
        days == null -> "no date"
        days < -1 -> "days ago"
        days == -1L -> "yesterday"
        days == 0L -> "today"
        days == 1L -> "tomorrow"
        else -> "days left"
    }
    Box(modifier.size(size).semantics {
        contentDescription = expiryLabel(item.expiryEpochDay)
    }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeW = size.toPx() * 0.085f
            val inset = strokeW / 2 + 1f
            drawArc(color.copy(alpha = 0.18f), -90f, 360f, false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                style = Stroke(strokeW, cap = StrokeCap.Round))
            if (fraction > 0f) {
                drawArc(color, -90f, 360f * fraction, false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                    style = Stroke(strokeW, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(numeral, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.34f).sp, color = color, maxLines = 1,
                lineHeight = (size.value * 0.36f).sp)
            Text(unit, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp, color = p.inkSoft, maxLines = 1)
        }
    }
}

/** Small expiry pill for dense contexts; same color language as the dial. */
@Composable
fun ExpiryChip(item: PantryItem) {
    val p = market()
    val color = expiryColor(expiryStatus(item.expiryEpochDay), p)
    Box(Modifier.clip(RoundedCornerShape(50))
        .background(color.copy(alpha = if (p.dark) 0.24f else 0.15f))
        .padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(expiryLabel(item.expiryEpochDay), color = color,
            style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

// ---------------------------------------------------------------- shelf rows

/** Quantity as tactile pips for countable units (up to 8), else nothing. */
@Composable
fun QuantityPips(item: PantryItem) {
    val p = market()
    val countUnits = setOf("item", "pack", "can", "jar", "bottle", "box", "bag", "dozen")
    if (item.unit !in countUnits) return
    val n = item.quantity.toInt()
    if (n <= 0 || n > 8 || item.quantity != n.toDouble()) return
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.semantics { contentDescription = "$n ${item.unit}" }) {
        repeat(n) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(p.sprout))
        }
    }
}

/**
 * A shelf row: location-colored spine, category glyph, name + quantity,
 * expiry dial, and a round "use some" button. Rows sit on paper, not in
 * identical Material cards.
 */
@Composable
fun ShelfRow(item: PantryItem, onClick: () -> Unit, onUseOne: () -> Unit,
             modifier: Modifier = Modifier) {
    val p = market()
    val locColor = locationColor(item.location, p)
    val low = item.lowThreshold > 0 && item.quantity <= item.lowThreshold
    Row(modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(p.paper)
        .border(1.dp, p.line, RoundedCornerShape(20.dp))
        .clickable(onClick = onClick)
        .semantics {
            contentDescription = "${item.name}, ${formatQty(item.quantity)} ${item.unit}, " +
                "${item.location}, ${expiryLabel(item.expiryEpochDay)}" +
                if (low) ", low stock" else ""
        }
        .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(6.dp).height(76.dp)
            .clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
            .background(locColor))
        Spacer(Modifier.width(12.dp))
        CategoryGlyph(item.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium,
                color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoText("${formatQty(item.quantity)} ${item.unit}", 13, p.inkSoft)
                Text("· ${item.category}", style = MaterialTheme.typography.bodySmall,
                    color = p.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuantityPips(item)
                if (low) {
                    Text("LOW STOCK", fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp, color = p.ripe)
                }
            }
        }
        ExpiryDial(item)
        IconButton(onClick = onUseOne, modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(36.dp).clip(CircleShape)
                .border(1.5.dp, p.leaf.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Remove, tint = p.leaf,
                    contentDescription = "Use ${formatQty(useStep(item.unit))} ${item.unit} of ${item.name}",
                    modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Location section header with a shelf plank under it. */
@Composable
fun ShelfSectionHeader(location: String, count: Int) {
    val p = market()
    val color = locationColor(location, p)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Text(location, style = MaterialTheme.typography.headlineSmall, color = p.ink)
            MonoText("$count", 13, p.inkSoft)
            Spacer(Modifier.weight(1f))
            Text(when (location) {
                "Fridge" -> "cold & quick"
                "Freezer" -> "the deep freeze"
                "Pantry" -> "shelf-stable"
                "Counter" -> "out in the open"
                "Cellar" -> "cool & dark"
                else -> ""
            }, style = MaterialTheme.typography.bodySmall, color = p.inkSoft)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
            val y = 2f
            drawLine(color.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y),
                strokeWidth = 4f, cap = StrokeCap.Round)
            // shelf brackets
            listOf(0.06f, 0.94f).forEach { fx ->
                drawLine(color.copy(alpha = 0.55f), Offset(size.width * fx, y),
                    Offset(size.width * fx, size.height), strokeWidth = 3f, cap = StrokeCap.Round)
            }
        }
    }
}

// ---------------------------------------------------------------- actions & chips

@Composable
fun MarketChip(label: String, selected: Boolean, onClick: () -> Unit,
               modifier: Modifier = Modifier, dotColor: Color? = null) {
    val p = market()
    Row(modifier.heightIn(min = 40.dp)
        .clip(RoundedCornerShape(50))
        .background(if (selected) p.leafButton else p.paper)
        .border(1.dp, if (selected) p.leafButton else p.line, RoundedCornerShape(50))
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
        .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (dotColor != null) {
            Box(Modifier.size(8.dp).clip(CircleShape)
                .background(if (selected) p.onLeafButton else dotColor))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1,
            color = if (selected) p.onLeafButton else p.ink)
    }
}

@Composable
fun LeafButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
               icon: ImageVector? = null, enabled: Boolean = true) {
    val p = market()
    Button(onClick = onClick, modifier = modifier.heightIn(min = 54.dp), enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = p.leafButton, contentColor = p.onLeafButton)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun RipeButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
               icon: ImageVector? = null, enabled: Boolean = true) {
    val p = market()
    Button(onClick = onClick, modifier = modifier.heightIn(min = 54.dp), enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = p.ripe, contentColor = p.onRipe)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                icon: ImageVector? = null) {
    val p = market()
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 54.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, p.line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = p.ink)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Barcode hero action: deep-leaf panel with drawn barcode stripes. */
@Composable
fun ScanHero(onClick: () -> Unit, modifier: Modifier = Modifier, proLocked: Boolean = false) {
    val p = market()
    Box(modifier.fillMaxWidth().height(104.dp)
        .clip(RoundedCornerShape(24.dp))
        .background(Brush.horizontalGradient(listOf(p.leafDeep, p.leafButton)))
        .clickable(role = Role.Button, onClick = onClick)
        .semantics {
            contentDescription = if (proLocked) "Scan barcode, Pro feature"
                else "Scan barcode to add an item"
        }) {
        Canvas(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(150.dp)
            .padding(vertical = 18.dp, horizontal = 20.dp)) {
            // barcode stripes
            val widths = listOf(3f, 1.5f, 2.5f, 1.5f, 4f, 2f, 1.5f, 3f, 2f, 1.5f, 3.5f, 2f, 1.5f, 2.5f)
            var x = 0f
            widths.forEachIndexed { i, wdt ->
                if (i % 2 == 0) {
                    drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(x, 0f),
                        Size(wdt * 2.2f, size.height), CornerRadius(2f))
                }
                x += wdt * 2.2f + 4f
            }
            // scan line
            drawLine(p.ripe, Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                strokeWidth = 3f, cap = StrokeCap.Round)
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            .align(Alignment.CenterStart),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Eyebrow(if (proLocked) "Pro · fastest way in" else "Fastest way in", p.amber)
            Text("Scan to stock", style = MaterialTheme.typography.headlineMedium,
                color = Color(0xFFFFF6E8))
            Text("Point, beep, shelved.", style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD8E8D2))
        }
    }
}

/** Three ledger figures separated by rules — replaces stat cards. */
@Composable
fun LedgerStats(stats: List<Triple<String, String, Color>>) {
    val p = market()
    Column {
        LedgerRule()
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            stats.forEachIndexed { i, (value, label, color) ->
                if (i > 0) {
                    Box(Modifier.width(1.dp).height(52.dp).background(p.line))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                        fontSize = 30.sp, color = color, maxLines = 1)
                    Text(label.uppercase(), fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp, color = p.inkSoft, maxLines = 1)
                }
            }
        }
        LedgerRule()
    }
}

// ---------------------------------------------------------------- receipt pieces

/** Custom receipt checkbox with an animated check sweep. */
@Composable
fun ReceiptCheck(checked: Boolean, onToggle: () -> Unit, name: String) {
    val p = market()
    val progress by animateFloatAsState(if (checked) 1f else 0f, tween(280), label = "check")
    Box(Modifier.size(48.dp)
        .clickable(role = Role.Checkbox, onClick = onToggle)
        .semantics { contentDescription = "Check off $name" },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(26.dp)) {
            val r = CornerRadius(7f)
            if (progress > 0f) {
                drawRoundRect(p.leafButton.copy(alpha = progress), Offset.Zero, size, r)
            }
            drawRoundRect(if (checked) p.leafButton else p.inkSoft, Offset.Zero, size, r,
                style = Stroke(2.2f))
            if (progress > 0f) {
                val check = Path().apply {
                    moveTo(size.width * 0.24f, size.height * 0.54f)
                    lineTo(size.width * 0.44f, size.height * 0.74f)
                    lineTo(size.width * 0.78f, size.height * 0.30f)
                }
                // reveal the check left-to-right with a clip rect
                clipRect(right = size.width * progress) {
                    drawPath(check, p.onLeafButton,
                        style = Stroke(size.width * 0.11f, cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
fun DottedLeader(modifier: Modifier = Modifier) {
    val p = market()
    Canvas(modifier.height(12.dp)) {
        val y = size.height - 3f
        var x = 2f
        while (x < size.width) {
            drawCircle(p.inkSoft.copy(alpha = 0.55f), radius = 2.2f, center = Offset(x, y))
            x += 9f
        }
    }
}

/** Strikethrough that sweeps across when a receipt line is checked. */
@Composable
fun SweepText(text: String, checked: Boolean, color: Color) {
    val p = market()
    val progress by animateFloatAsState(if (checked) 1f else 0f, tween(320), label = "sweep")
    Box {
        Text(text, style = MaterialTheme.typography.titleMedium,
            color = if (checked) p.inkSoft else color, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        if (progress > 0f) {
            Canvas(Modifier.matchParentSize()) {
                drawLine(p.ripe, Offset(0f, size.height * 0.56f),
                    Offset(size.width * progress, size.height * 0.56f),
                    strokeWidth = 2.5f, cap = StrokeCap.Round)
            }
        }
    }
}

// ---------------------------------------------------------------- empty shelf art

/** Custom Canvas illustration: stocked shelves with jars and a plant. */
@Composable
fun ShelfIllustration(modifier: Modifier = Modifier, sparse: Boolean = false,
                      onDark: Boolean = false) {
    val p = market()
    Canvas(modifier.fillMaxWidth().height(170.dp)) {
        val w = size.width; val h = size.height
        fun jar(x: Float, shelfY: Float, jw: Float, jh: Float, color: Color) {
            drawRoundRect(color.copy(alpha = if (onDark) 0.55f else 0.42f),
                Offset(x, shelfY - jh), Size(jw, jh), CornerRadius(jw * 0.18f))
            drawRoundRect(color, Offset(x, shelfY - jh), Size(jw, jh),
                CornerRadius(jw * 0.18f), style = Stroke(3.5f))
            drawLine(color, Offset(x + jw * 0.12f, shelfY - jh - 7f),
                Offset(x + jw * 0.88f, shelfY - jh - 7f), strokeWidth = 6f, cap = StrokeCap.Round)
            drawCircle(color, 4f, Offset(x + jw * 0.5f, shelfY - jh * 0.42f))
        }
        fun plank(y: Float) {
            val plankColor = if (onDark) Color(0xFFFFF6E8) else p.leaf.copy(alpha = 0.45f)
            drawRoundRect(plankColor, Offset(w * 0.06f, y), Size(w * 0.88f, 9f),
                CornerRadius(4f))
            listOf(0.14f, 0.86f).forEach { fx ->
                drawLine(plankColor, Offset(w * fx, y + 9f), Offset(w * fx, y + 24f),
                    strokeWidth = 5f, cap = StrokeCap.Round)
            }
        }
        val shelf1 = h * 0.52f
        val shelf2 = h * 0.94f
        if (sparse) {
            jar(w * 0.18f, shelf1, w * 0.11f, h * 0.30f, p.sprout)
            // plant on top shelf
            val px = w * 0.72f
            drawPath(Path().apply {
                moveTo(px, shelf1); lineTo(px + w * 0.13f, shelf1)
                lineTo(px + w * 0.11f, shelf1 - h * 0.16f); lineTo(px + w * 0.02f, shelf1 - h * 0.16f)
                close()
            }, p.ripe.copy(alpha = 0.75f))
            for (i in -2..2) {
                val tipX = px + w * 0.065f + i * w * 0.045f
                drawLine(p.sprout, Offset(px + w * 0.065f, shelf1 - h * 0.16f),
                    Offset(tipX, shelf1 - h * 0.34f + kotlin.math.abs(i) * 8f),
                    strokeWidth = 5f, cap = StrokeCap.Round)
                drawCircle(p.sprout, 7f,
                    Offset(tipX, shelf1 - h * 0.34f + kotlin.math.abs(i) * 8f))
            }
            jar(w * 0.42f, shelf2, w * 0.13f, h * 0.26f, p.amber)
        } else {
            jar(w * 0.12f, shelf1, w * 0.11f, h * 0.34f, if (onDark) Color(0xFF8FD694) else p.sprout)
            jar(w * 0.27f, shelf1, w * 0.09f, h * 0.26f, if (onDark) Color(0xFFFF9E4F) else p.ripe)
            jar(w * 0.40f, shelf1, w * 0.12f, h * 0.38f, if (onDark) Color(0xFFFFC46B) else p.amber)
            jar(w * 0.68f, shelf1, w * 0.10f, h * 0.30f, categoryColor("Drinks", p))
            jar(w * 0.82f, shelf1, w * 0.08f, h * 0.22f, categoryColor("Bakery", p))
            jar(w * 0.16f, shelf2, w * 0.13f, h * 0.28f, categoryColor("Pantry staples", p))
            jar(w * 0.36f, shelf2, w * 0.09f, h * 0.24f, if (onDark) Color(0xFFFF9270) else p.clay)
            jar(w * 0.58f, shelf2, w * 0.12f, h * 0.32f, if (onDark) Color(0xFF8FD694) else p.sprout)
            jar(w * 0.76f, shelf2, w * 0.10f, h * 0.26f, if (onDark) Color(0xFFFF9E4F) else p.ripe)
        }
        plank(shelf1)
        plank(shelf2)
    }
}

@Composable
fun EmptyShelf(title: String, body: String, onAction: (() -> Unit)? = null,
               actionLabel: String = "") {
    val p = market()
    Column(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(p.paper)
        .border(1.dp, p.line, RoundedCornerShape(24.dp))
        .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ShelfIllustration(sparse = true)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = p.ink)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = p.inkSoft)
        if (onAction != null) {
            Spacer(Modifier.height(4.dp))
            LeafButton(actionLabel, onAction)
        }
    }
}

/** Back-compat name used by the barcode screen. */
@Composable
fun EmptyCard(title: String, body: String, onAction: (() -> Unit)? = null,
              actionLabel: String = "") = EmptyShelf(title, body, onAction, actionLabel)

// ---------------------------------------------------------------- rings & charts

@Composable
fun ReadinessRing(fraction: Float, centerText: String, modifier: Modifier = Modifier,
                  size: Dp = 64.dp, color: Color = market().sprout) {
    val p = market()
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700), label = "ring")
    Box(modifier.size(size).semantics { contentDescription = centerText },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeW = size.toPx() * 0.10f
            val inset = strokeW / 2 + 1f
            drawArc(p.line.copy(alpha = 0.7f), -90f, 360f, false,
                Offset(inset, inset), Size(this.size.width - inset * 2, this.size.height - inset * 2),
                style = Stroke(strokeW, cap = StrokeCap.Round))
            if (animated > 0f) {
                drawArc(color, -90f, 360f * animated, false,
                    Offset(inset, inset),
                    Size(this.size.width - inset * 2, this.size.height - inset * 2),
                    style = Stroke(strokeW, cap = StrokeCap.Round))
            }
        }
        Text(centerText, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.30f).sp, color = p.ink, maxLines = 1)
    }
}

/** Used-vs-thrown donut for the waste scoreboard. */
@Composable
fun WasteDonut(used: Int, thrown: Int, modifier: Modifier = Modifier, size: Dp = 168.dp) {
    val p = market()
    val total = (used + thrown).coerceAtLeast(1)
    val usedFraction = used.toFloat() / total
    val animated by animateFloatAsState(usedFraction, tween(800), label = "donut")
    val pct = if (used + thrown == 0) 0 else (usedFraction * 100).toInt()
    Box(modifier.size(size).semantics {
        contentDescription = "$pct percent of finished food was used, not thrown"
    }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeW = size.toPx() * 0.13f
            val inset = strokeW / 2 + 2f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            drawArc(p.clay.copy(alpha = 0.85f), -90f, 360f, false,
                Offset(inset, inset), arcSize, style = Stroke(strokeW))
            if (animated > 0f) {
                drawArc(p.sprout, -90f, 360f * animated, false,
                    Offset(inset, inset), arcSize,
                    style = Stroke(strokeW, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$pct%", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                fontSize = 40.sp, color = p.ink, maxLines = 1)
            Text("USED, NOT THROWN", fontSize = 9.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp, color = p.inkSoft, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- bottom nav

/** Market-stall bottom bar: paper, hairline top, leaf pill behind the active tab. */
@Composable
fun MarketNavBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val p = market()
    Column(Modifier.fillMaxWidth().background(p.paper)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        Row(Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly) {
            Tab.entries.forEach { t ->
                val active = t == selected
                Column(Modifier.weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Tab, onClick = { onSelect(t) })
                    .semantics { contentDescription = t.label }
                    .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.width(52.dp).height(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (active) p.leafButton else Color.Transparent),
                        contentAlignment = Alignment.Center) {
                        Icon(t.icon, contentDescription = null,
                            tint = if (active) p.onLeafButton else p.inkSoft,
                            modifier = Modifier.size(22.dp))
                    }
                    Text(t.label, fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) p.leaf else p.inkSoft, maxLines = 1)
                }
            }
        }
    }
}
