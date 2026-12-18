package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.sqrt

@Composable
internal fun CalendarGrid(m: JournalModel, calendar: SpendingCalendar, today: LocalDate) {
    BoxWithConstraints(Modifier.padding(top = 10.dp).fillMaxWidth()) {
        val wide = maxWidth >= 336.dp && LocalDensity.current.fontScale < 1.6f
        if (wide) {
            Column(Modifier.padding(horizontal = minOf(8.dp, (maxWidth - 336.dp) / 2))) {
                Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
                    "MTWTFSS".forEach { day ->
                        Label(day.toString(), 13, colors.faint, 700, Modifier.weight(1f), center = true)
                    }
                }
                calendar.weeks().forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { date ->
                            Box(Modifier.weight(1f)) {
                                if (date != null) DayCell(m, date, calendar.peak, today)
                            }
                        }
                    }
                }
                if (!m.hidden) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                    .horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(9.dp).background(colors.positive, CircleShape))
                    Label("Net refund", 13, colors.faint)
                    Spacer(Modifier.width(9.dp))
                    Label("Less", 13, colors.faint)
                    listOf(.12f, .3f, .7f, 1f).forEach {
                        Box(Modifier.size(11.dp).background(lerp(colors.surface, colors.accent, it), CircleShape))
                    }
                    Label("More", 13, colors.faint)
                }
            }
        } else {
            // Each entry remains a real 48 dp button when seven columns cannot fit.
            Column(Modifier.padding(horizontal = 16.dp)) {
                Label("Days with entries", 15, colors.faint, 600)
                val active = calendar.days.filter { it.entries.isNotEmpty() }
                if (active.isEmpty()) Label("No entries this month.", 15, colors.faint)
                active.forEach { day ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .clickable(role = Role.Button) { m.openDay(day.date.dayOfMonth) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label(day.date.print("EEE, d MMM"), 16, weight = 700)
                            Label(m.label(day.spending), 15, colors.accent, 600)
                        }
                        Glyph(R.drawable.ic_chevron_right, 19, colors.faint)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(m: JournalModel, day: CalendarDay, peak: Long, today: LocalDate) {
    val hasRows = day.entries.isNotEmpty()
    val enabled = day.date <= today || hasRows
    val portion = if (m.hidden) 0f else sqrt(abs(day.spending).toFloat() / peak)
    val tint = if (day.spending < 0 && !m.hidden) colors.positive else colors.accent
    val strong = portion >= .62f
    val fill = when {
        !hasRows -> Color.Transparent
        strong -> lerp(colors.surface, tint, .82f + .18f * portion)
        else -> lerp(colors.surface, tint, .12f + .32f * portion)
    }
    val ink = when {
        strong -> colors.on
        !enabled -> colors.faint.copy(.45f)
        else -> colors.text
    }
    val count = day.entries.size
    val detail = if (!hasRows) "no entries" else (if (count == 1) "1 entry" else "$count entries") +
        if (m.hidden) "" else ", " + m.label(day.spending) + " net spent"
    val description = day.date.print("d MMMM yyyy") + ", " + detail
    val shape = MaterialTheme.shapes.small
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
        .clickable(enabled = enabled, role = Role.Button) { m.openDay(day.date.dayOfMonth) }
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(3.dp).fillMaxWidth().heightIn(min = 42.dp).background(fill, shape)
            .then(if (day.date == today) Modifier.border(2.dp, colors.text, shape) else Modifier)
            .clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Label(day.date.dayOfMonth.toString(), 15, ink, if (hasRows) 700 else 500)
            if (hasRows) Box(Modifier.size(4.dp).background(if (strong) ink else tint, CircleShape))
        }
    }
}

@Composable
internal fun ReportDay(m: JournalModel, rows: List<Entry>, scroll: LazyListState) {
    val month = m.report.month
    val day = month.atDay(m.report.day.coerceIn(1, month.lengthOfMonth()))
    val entries = remember(rows, day) {
        val key = day.toString()
        rows.filter { it.day == key }
    }
    val net = remember(entries) { entries.sumOf(Entry::spent) }
    SheetFrame(m) {
        LazyColumn(Modifier.fillMaxWidth(), state = scroll, contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { SheetHeading(day.print("d MMMM"), m::back) }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (day.dayOfMonth > 1) RoundIcon(R.drawable.ic_chevron_left, "Previous day") { m.report.day-- }
                    else Spacer(Modifier.size(48.dp))
                    Label(m.label(net) + " net spent", 18, weight = 600, modifier = Modifier.weight(1f), center = true)
                    if (day.dayOfMonth < month.lengthOfMonth() && day < m.today)
                        RoundIcon(R.drawable.ic_chevron_right, "Next day") { m.report.day++ }
                    else Spacer(Modifier.size(48.dp))
                }
            }
            if (entries.isEmpty()) item { Label("No matching entries on this day.", 15, colors.faint) }
            items(entries, key = { it.id }) { Purchase(m, it) }
            if (day <= m.today) item {
                Action("Add for " + day.print("d MMM"), R.drawable.ic_plus, false) {
                    m.back()
                    m.start(date = day)
                }
            }
        }
    }
}
