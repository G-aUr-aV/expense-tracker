package dev.gaurav.cointrack

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun SpendingChart(m: JournalModel, rows: List<Entry>, earlier: List<Entry>, spending: Long) {
    val income = remember(rows) { rows.sumOf { if (it.kind == Kind.Income) it.amount else 0L } }
    val series = remember(rows, earlier, m.report.month, m.today) { spendingSeries(m.report.month, m.today, rows, earlier) }
    val today = m.today
    val month = m.report.month
    val previous = month.minusMonths(1).atDay(1).print("MMM")
    val hasData = rows.isNotEmpty() || earlier.isNotEmpty()
    val calendar = m.report.calendar
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surface).padding(vertical = 12.dp)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label(if (m.report.searching) "Matching spend" else "Net spending", 15, colors.faint, 600, Modifier.weight(1f))
                ViewToggle(calendar) { m.report.calendar = it }
            }
            AmountTitle(m.label(spending), 40)
            if (income > 0) Label("Income  +" + m.label(income), 14, colors.positive, 600)
            if (!m.hidden && hasData && !calendar) {
                val old = series.before.last()
                val delta = series.change
                val percent = if (old > 0) " (" + String.format(Locale.ENGLISH, "%.1f", abs(delta) * 100.0 / old) + "%)" else ""
                val difference = when {
                    delta == 0L -> "Unchanged"
                    else -> m.label(abs(delta)) + (if (delta > 0) " more" else " less") + percent
                }
                Label(difference + " vs 1–${series.before.lastIndex} $previous", 14, colors.faint, 600)
                Trend(m, series)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val current = month.atDay(1).print("MMM")
                    Label("━  $current", 13, colors.accent, 700)
                    Label("┄  $previous", 13, colors.secondary, 700)
                    Label("Tap a day", 13, colors.faint)
                }
            }
        }
        if (calendar) {
            val days = remember(rows, month) { rows.spendingCalendar(month) }
            CalendarGrid(m, days, today)
        }
    }
}

@Composable
private fun ViewToggle(calendar: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.selectableGroup().background(colors.raised, MaterialTheme.shapes.medium)) {
        listOf(false, true).forEach { grid ->
            val active = grid == calendar
            Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.medium)
                .background(if (active) colors.accent else Color.Transparent)
                .selectable(active, role = Role.Tab) { change(grid) }, contentAlignment = Alignment.Center) {
                Glyph(if (grid) R.drawable.ic_calendar_days else R.drawable.ic_trend, 21,
                    if (active) colors.on else colors.faint, if (grid) "Spending calendar" else "Spending trend")
            }
        }
    }
}

@Composable
private fun Trend(m: JournalModel, series: SpendingSeries) {
    val p = colors
    val days = series.now.lastIndex
    val reveal = remember(series) { Animatable(if (p.reduced) 1f else 0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f, tween(p.duration(380))) }
    val summary = remember(series, m.code) {
        val daily = series.now.zipWithNext { a, b -> b - a }
        "Cumulative spending. Previous period " + m.label(series.before.last()) + ". Daily changes. " +
            daily.mapIndexed { i, d -> "Day ${i + 1} " + m.label(d) }.joinToString(", ")
    }
    Canvas(Modifier.fillMaxWidth().height(115.dp).padding(top = 16.dp, bottom = 10.dp)
        .semantics {
            contentDescription = summary
            onClick("View last day") { m.openDay(days); true }
        }.pointerInput(days) {
            detectTapGestures { at ->
                val margin = 6.dp.toPx()
                val index = ((at.x - margin) * days / (size.width - margin * 2)).roundToInt()
                m.openDay(index.coerceIn(1, days))
            }
        }) {
        val range = (series.ceiling - series.floor).coerceAtLeast(1)
        fun y(value: Long) = size.height * (series.ceiling - value) / range.toFloat()
        val margin = 6.dp.toPx()
        fun x(i: Int) = margin + i * (size.width - margin * 2) / days
        listOf(0f, .5f, 1f).forEach { f ->
            drawLine(p.rule, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1.dp.toPx())
        }
        if (series.floor < 0) drawLine(p.faint, Offset(0f, y(0)), Offset(size.width, y(0)))
        fun plot(values: List<Long>, current: Boolean) {
            val path = Path().apply {
                moveTo(x(0), y(0))
                for (i in 1..values.lastIndex) lineTo(x(i), y(values[i]))
            }
            val color = if (current) p.accent else p.secondary
            val dash = if (current) null else PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
            drawPath(path, color, style = Stroke((if (current) 3.dp else 2.dp).toPx(),
                cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
            if (current) {
                path.lineTo(x(values.lastIndex), y(0))
                path.lineTo(x(0), y(0))
                path.close()
                drawPath(path, Brush.verticalGradient(listOf(color.copy(.24f), color.copy(0f))))
                val end = Offset(x(values.lastIndex), y(values.last()))
                drawCircle(p.surface, 6.dp.toPx(), end)
                drawCircle(color, 4.dp.toPx(), end)
            }
        }
        clipRect(top = -10.dp.toPx(), right = size.width * reveal.value, bottom = size.height + 10.dp.toPx()) {
            plot(series.before, false)
            plot(series.now, true)
        }
    }
    val step = if (LocalDensity.current.fontScale > 1.4f) 2 else 4
    val ticks = (0..minOf(days - 1, step)).map { i -> 1 + ((days - 1) * i / minOf(days - 1, step).coerceAtLeast(1).toFloat()).roundToInt() }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
        ticks.forEach { day -> Label(day.toString(), 12, colors.faint) }
    }
}
