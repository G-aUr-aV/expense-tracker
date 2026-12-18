package dev.gaurav.cointrack

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun CategoryRecap(m: JournalModel, recap: MonthlyRecap) {
    val visible = recap.categories.take(4)
    val rest = recap.gross - visible.sumOf(RecapItem::total)
    val amounts = visible.map(RecapItem::total) + if (rest > 0) listOf(rest) else emptyList()
    val available = colors.chart.toMutableList()
    val hues = visible.map { item ->
        val preferred = colors.categoryArt(item.name).second
        if (available.remove(preferred)) preferred else available.removeAt(0)
    } + available
    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Heading("Where it went", 32)
        Label("Purchases by category, before refunds", 15, colors.faint)
        Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
            CategoryRing(amounts, hues)
            Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AmountTitle(m.label(recap.gross), 30)
                Label("Purchases", 14, colors.faint, 600)
            }
        }
        visible.forEachIndexed { i, item ->
            val share = (100.0 * item.total / recap.gross).roundToInt()
            val count = if (item.count == 1) "1 purchase" else "${item.count} purchases"
            val part = if (share == 0) "<1%" else "$share%"
            RecapLink(m, ReportGroup.Categories, item, "$part · $count", hues[i])
            if (i < visible.lastIndex || rest > 0) HorizontalDivider(color = colors.rule)
        }
        if (rest > 0) Row(Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(12.dp).background(hues[4], CircleShape))
            Label("Remaining categories", 15, colors.faint, 600, Modifier.weight(1f), lines = 2)
            Label(m.label(rest), 16, weight = 700)
        }
    }
}

@Composable
private fun CategoryRing(amounts: List<Long>, hues: List<Color>) {
    val total = amounts.sum().toDouble()
    val ms = colors.duration(540)
    val reveal = remember { Animatable(if (ms == 0) 1f else 0f) }
    LaunchedEffect(amounts) { reveal.animateTo(1f, tween(ms)) }
    Canvas(Modifier.size(224.dp).padding(14.dp)) {
        val stroke = Stroke(25.dp.toPx())
        var position = -90f
        amounts.forEachIndexed { i, amount ->
            val sweep = (360.0 * amount / total).toFloat()
            val gap = if (amounts.size > 1) minOf(2.1f, sweep / 4) else 0f
            drawArc(hues[i], position + gap / 2, (sweep - gap) * reveal.value, false, style = stroke)
            position += sweep * reveal.value
        }
    }
}

@Composable
internal fun RoutineRecap(m: JournalModel, recap: MonthlyRecap) {
    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Heading("Your week", 32)
        Label("Number of purchases by weekday", 15, colors.faint)
        Spacer(Modifier.height(22.dp))
        WeekdayCounts(recap.weekdays)
        Spacer(Modifier.height(24.dp))
        Heading("Most visited", 23)
        Label("Purchases with a merchant, before refunds", 14, colors.faint)
        Spacer(Modifier.height(8.dp))
        if (recap.merchants.isEmpty()) {
            CardGroup {
                Label("Add a merchant to a purchase to see it here.", 16, colors.faint,
                    modifier = Modifier.padding(vertical = 14.dp))
            }
        }
        recap.merchants.take(4).forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(color = colors.rule)
            val label = if (item.count == 1) "1 purchase" else "${item.count} purchases"
            RecapLink(m, ReportGroup.Merchants, item, label, colors.secondary)
        }
    }
}

@Composable
private fun WeekdayCounts(counts: IntArray) {
    val high = counts.max().coerceAtLeast(1)
    val ms = colors.duration(400)
    val reveal = remember { Animatable(if (ms == 0) 1f else 0f) }
    LaunchedEffect(counts) { reveal.animateTo(1f, tween(ms)) }
    val large = LocalDensity.current.fontScale > 1.35f
    BoxWithConstraints(Modifier.fillMaxWidth().background(colors.surface, MaterialTheme.shapes.large).padding(12.dp)) {
        val width = (maxWidth / 7).coerceAtLeast(if (large) 65.dp else 40.dp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Bottom) {
            counts.forEachIndexed { i, count ->
                val label = DayOfWeek.of(i + 1)
                val name = label.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                val tint = if (count == high) colors.accent else colors.secondary
                Column(Modifier.width(width).clearAndSetSemantics {
                    contentDescription = if (count == 1) "$name, 1 purchase" else "$name, $count purchases"
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Label(count.toString(), 14, if (count == high) tint else colors.text, 700, lines = 1)
                    Box(Modifier.width(23.dp).height((104f * count / high * reveal.value).dp.coerceAtLeast(2.dp))
                        .background(if (count == 0) colors.outline else tint, CircleShape))
                    Label(label.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), 13, colors.faint, 600)
                }
            }
        }
    }
}
