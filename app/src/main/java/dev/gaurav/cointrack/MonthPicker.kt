package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

internal fun YearMonth.title() = format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))

@Composable
internal fun MonthPicker(m: JournalModel, reset: () -> Unit = {}) {
    val selected = m.report.month
    fun choose(month: YearMonth) {
        if (month.year !in 1900..9999) return
        if (m.panel == Panel.Month) m.back()
        m.report.month = month
        reset()
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundIcon(R.drawable.ic_chevron_left, "Previous month") { choose(selected.minusMonths(1)) }
        Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Choose month") {
            m.panel = Panel.Month
        }, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Label(selected.title(), 17, weight = 600, modifier = Modifier.weight(1f, false), center = true)
            Glyph(R.drawable.ic_chevron_down, 16, colors.faint)
        }
        RoundIcon(R.drawable.ic_chevron_right, "Next month") { choose(selected.plusMonths(1)) }
    }
    if (m.panel == Panel.Month) YearPicker(m, selected, ::choose)
}

@Composable
private fun YearPicker(m: JournalModel, selected: YearMonth, choose: (YearMonth) -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(selected.year) }
    val spending = remember(m.entries, year) { YearSpending(m.entries, year) }
    val current = YearMonth.from(m.today)
    Sheet(m, "Year in view") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (year > 1900) RoundIcon(R.drawable.ic_chevron_left, "Previous year") { year-- }
            else Spacer(Modifier.size(48.dp))
            Label(year.toString(), 23, weight = 700, modifier = Modifier.weight(1f), center = true)
            if (year < 9999) RoundIcon(R.drawable.ic_chevron_right, "Next year") { year++ }
            else Spacer(Modifier.size(48.dp))
        }
        if (!m.hidden) {
            Column(Modifier.padding(bottom = 6.dp)) {
                Label("Net spending · All accounts", 15, colors.faint)
                AmountTitle(m.label(spending.net), 34)
            }
        }
        val captions = spending.months.associateWith { spending[it]?.let(m::label) ?: "—" }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val maxChars = captions.values.maxOf { it.length }
            val required = (22 + maxOf(5, maxChars) * 9 * LocalDensity.current.fontScale).dp
            val columns = when {
                maxWidth >= required * 3 + 16.dp -> 3
                maxWidth >= required * 2 + 8.dp -> 2
                else -> 1
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spending.months.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { month ->
                            val amount = spending[month]
                            val active = selected == month
                            val shape = MaterialTheme.shapes.medium
                            val ink = if (active) colors.accent else colors.text
                            Column(Modifier.weight(1f).fillMaxHeight().clip(shape)
                                .background(if (active) colors.soft else colors.surface)
                                .then(if (active) Modifier.border(2.dp, colors.accent, shape) else Modifier)
                                .selectable(active, role = Role.RadioButton) { choose(month) }
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Label(month.atDay(1).print("MMM"), 15, ink, 700)
                                Label(captions.getValue(month), 14, if (amount == null) colors.faint else colors.text, 600)
                                if (!m.hidden) {
                                    val tone = if (amount != null && amount < 0) colors.positive else colors.accent
                                    Box(Modifier.fillMaxWidth().height(4.dp).background(colors.rule, CircleShape)) {
                                        if (amount != null && amount != 0L) {
                                            Box(Modifier.fillMaxHeight().fillMaxWidth(abs(amount).toFloat() / spending.peak)
                                                .background(tone, CircleShape))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Action("This month", R.drawable.ic_calendar_days, primary = false) { choose(current) }
    }
}
