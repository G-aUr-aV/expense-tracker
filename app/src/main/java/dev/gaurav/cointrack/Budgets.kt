package dev.gaurav.cointrack

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun Budgets(m: JournalModel, scroll: LazyListState) {
    val limits = remember(m.book, m.report.month) { m.book!!.allocations(m.report.month) }
    fun edit(name: String = "") {
        m.budgetCategory = name
        m.panel = Panel.Limit
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), state = scroll, contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("Budgets", 30, Modifier.weight(1f))
                RoundIcon(R.drawable.ic_circle_plus, "New limit") { edit() }
            }
            MonthPicker(m)
            Spacer(Modifier.height(6.dp))
            if (limits.isEmpty()) {
                EmptyState(R.drawable.ic_piggy_bank, "Set your first limit",
                    "Pick a category to track. You’ll see what’s left before saving each expense.")
            } else {
                BudgetSummary(m, limits)
                Spacer(Modifier.height(10.dp))
            }
        }
        items(limits, key = { it.name }) { limit ->
            LimitRow(m, limit) { edit(limit.name) }
            HorizontalDivider(color = colors.rule)
        }
        item {
            Spacer(Modifier.height(14.dp))
            Action("Add a budget", R.drawable.ic_plus, primary = limits.isEmpty()) { edit() }
        }
    }
    if (m.panel == Panel.Limit) LimitEditor(m)
}

@Composable
private fun BudgetSummary(m: JournalModel, limits: List<Allocation>) {
    val total = limits.sumOf(Allocation::limit)
    val spent = limits.sumOf(Allocation::spent)
    val over = limits.count { it.remainder < 0 }
    val summary = Allocation("", spent, total)
    val pct = (100.0 * spent / total).roundToLong().coerceAtLeast(0)
    val large = LocalDensity.current.fontScale > 1.35f
    Row(Modifier.fillMaxWidth().background(colors.surface, MaterialTheme.shapes.large).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label(if (spent > total && !m.hidden) "Over budget" else "Left in your budgets", 15, colors.faint, 600)
            AmountTitle(m.label(abs(total - spent)), 38)
            if (!m.hidden) {
                Label(m.label(spent) + " of " + m.label(total), 14, colors.faint)
                if (large || pct > 999) Label("$pct% used", 14, colors.accent, 600)
                if (over > 0) Label(if (over == 1) "1 category over limit" else "$over categories over limit",
                    14, colors.alert, 600)
            }
        }
        if (!m.hidden && !large && pct <= 999) BudgetDial(summary, pct)
    }
}

@Composable
private fun BudgetDial(summary: Allocation, percent: Long) {
    val p = colors
    val color = if (summary.remainder < 0) p.alert else p.accent
    val level = remember { Animatable(if (p.reduced) summary.fraction else 0f) }
    LaunchedEffect(summary.fraction) { level.animateTo(summary.fraction, tween(p.duration(440))) }
    Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
            val stroke = Stroke(9.dp.toPx(), cap = StrokeCap.Round)
            drawArc(p.rule, -90f, 360f, false, style = stroke)
            if (level.value > 0) drawArc(color, -90f, 360 * level.value, false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FittedLabel("$percent%", 20, color, 700, 3.4f)
            Label("used", 12, colors.faint, 600)
        }
    }
}

@Composable
private fun LimitRow(m: JournalModel, limit: Allocation, edit: () -> Unit) {
    val over = limit.remainder < 0
    val color = if (over) colors.alert else colors.categoryArt(limit.name).second
    val large = LocalDensity.current.fontScale > 1.35f || m.label(limit.spent).length > 11
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Review limit", onClick = edit)
        .padding(vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Badge(limit.name)
            Column(Modifier.weight(1f)) {
                Label(limit.name, 17, weight = 700)
                if (large && !m.hidden) Label(m.label(limit.spent), 16, weight = 600)
            }
            if (!large && !m.hidden) Label(m.label(limit.spent), 17, weight = 600)
            Glyph(R.drawable.ic_chevron_right, 18, colors.faint)
        }
        if (!m.hidden) {
            val level by animateFloatAsState(limit.fraction, tween(colors.duration(240)), label = "Limit")
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(8.dp).clip(CircleShape).background(colors.rule)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(level).background(color, CircleShape))
            }
            val left = m.label(abs(limit.remainder)) + if (over) " over" else " left"
            val ceiling = "Limit " + m.label(limit.limit)
            if (large || left.length + ceiling.length > 34) {
                Label(ceiling, 14, colors.faint)
                Label(left, 15, color, 600)
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label(ceiling, 14, colors.faint)
                Label(left, 15, color, 600)
            }
        }
    }
}
