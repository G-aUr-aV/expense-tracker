package dev.gaurav.cointrack

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private data class DayPage(
    val rows: List<Entry>,
    val spent: Long,
    val month: Long,
    val marked: Set<String>,
    val repeats: List<Entry>
)

private fun List<Entry>.page(date: LocalDate): DayPage {
    val key = date.toString()
    val month = YearMonth.from(date).toString()
    val rows = filter { it.day == key }
    val repeats = filter { it.kind == Kind.Expense && it.pinned }
        .ifEmpty { listOfNotNull(firstOrNull { it.kind == Kind.Expense }) }
    return DayPage(rows, rows.sumOf(Entry::spent), filter { it.day.startsWith(month) }.sumOf(Entry::spent),
        mapTo(mutableSetOf(), Entry::day), repeats)
}

@Composable
fun Today(m: JournalModel, scroll: LazyListState) {
    val page = remember(m.entries, m.homeDate) { m.entries.page(m.homeDate) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = maxWidth >= 800.dp || (maxWidth >= 640.dp && maxWidth > maxHeight)
        val short = maxHeight < 545.dp
        val enlarged = LocalDensity.current.fontScale > 1.3f
        Row(Modifier.fillMaxSize()) {
            if (split) {
                LazyColumn(Modifier.weight(.96f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 20.dp)) {
                    item { DayHeader(m, page, short || enlarged) }
                    item { Week(m, page) }
                    items(page.repeats, key = { it.id }) { Repeat(m, it) }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = scroll, contentPadding = PaddingValues(bottom = 20.dp)) {
                if (!split) {
                    item(key = "overview") { DayHeader(m, page, short || enlarged) }
                    item(key = "week") { Week(m, page) }
                }
                item(key = "date") { DayControls(m) }
                if (page.rows.isEmpty()) item(key = "empty") { EmptyDay(m) }
                itemsIndexed(page.rows, key = { _, entry -> "row:" + entry.id }) { i, e ->
                    DayRow(m, e, divider = i > 0)
                }
                if (!split) items(page.repeats, key = { "repeat:" + it.id }) { Repeat(m, it) }
                if (m.entries.isNotEmpty() && m.book!!.sources.none { !it.archived }) item(key = "wallet") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { m.editAccount() }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Glyph(R.drawable.ic_plus, 18, colors.accent)
                            Spacer(Modifier.width(5.dp))
                            Label("Add account", 15, colors.accent, 600)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(30.dp).background(colors.accent, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_cointrack, 25, colors.on)
        }
        Heading("Cointrack", 21)
    }
}

@Composable
private fun DayHeader(m: JournalModel, page: DayPage, compact: Boolean) {
    val date = m.homeDate
    val current = date == m.today
    val recent = m.savedId?.takeIf { id -> page.rows.any { it.id == id } }
    val height = if (compact) 174.dp else 225.dp
    Box(Modifier.fillMaxWidth().heightIn(min = height)) {
        val formatted = m.label(page.spent)
        Scene(Modifier.matchParentSize(), pulse = recent, wideText = formatted.length > 7 || compact)
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 4.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 58.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Wordmark() }
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { m.go(Screen.Settings) },
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(38.dp).background(colors.surface, CircleShape), contentAlignment = Alignment.Center) {
                        Glyph(R.drawable.ic_sliders_horizontal, 21, description = "Settings")
                    }
                }
            }
            Column(Modifier.clip(MaterialTheme.shapes.small).clickable(
                role = Role.Button, onClickLabel = if (m.hidden) "Show amounts" else "Hide amounts"
            ) { m.hidden = !m.hidden }) {
                Row(Modifier.heightIn(min = if (compact) 24.dp else 36.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(if (current) "Spent today" else "Spent on " + date.print("d MMM"), 15, weight = 600)
                    Glyph(if (m.hidden) R.drawable.ic_eye else R.drawable.ic_eye_off, 16)
                }
                var total by remember(date, recent) { mutableLongStateOf(if (recent == null) page.spent else m.priorTotal ?: page.spent) }
                LaunchedEffect(date, recent, page.spent) { total = page.spent }
                val ms = colors.duration(240)
                // Privacy changes bypass transitions so the old number cannot linger on screen.
                key(m.hidden) {
                    AnimatedContent(m.label(total), transitionSpec = {
                        (slideInVertically(tween(ms)) { it / 3 } + fadeIn(tween(ms))) togetherWith fadeOut(tween(ms / 2))
                    }, label = "Day total") { value ->
                        AmountTitle(value, if (compact) 40 else 54)
                    }
                }
            }
            Row(
                Modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.large)
                    .clickable(role = Role.Button, onClickLabel = "Review monthly spending", onClick = m::reviewMonth),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(Modifier.background(colors.surface, CircleShape).padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Label(date.print(if (date.year == m.today.year) "MMM" else "MMM yyyy") + " · " + m.label(page.month),
                        14, colors.accent, 700, Modifier.weight(1f, false))
                    Glyph(R.drawable.ic_chevron_right, 16, colors.accent)
                }
            }
        }
    }
}

@Composable
private fun Week(m: JournalModel, page: DayPage) {
    val selected = m.homeDate
    val monday = selected.with(DayOfWeek.MONDAY)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 9.dp)) {
        val large = LocalDensity.current.fontScale > 1.35f
        val wide = maxWidth >= 368.dp && !large
        val padding = if (wide) 16.dp else 6.dp
        val slot = ((maxWidth - padding * 2) / 7).coerceAtLeast(if (large) 62.dp else 48.dp)
        val scroll = rememberScrollState()
        val offset = with(LocalDensity.current) { (slot * (selected.dayOfWeek.value - 1)).roundToPx() }
        LaunchedEffect(selected, slot) { scroll.scrollTo(offset) }
        Row(Modifier.padding(horizontal = padding).horizontalScroll(scroll).selectableGroup()) {
            repeat(7) { i ->
                val date = monday.plusDays(i.toLong())
                val active = date == selected
                val enabled = date <= m.today && date.year >= 1900
                val marked = date.toString() in page.marked
                val description = date.print("EEEE, d MMMM yyyy") + if (marked) ", has entries" else ", no entries"
                val ink = when {
                    active -> colors.on
                    !enabled -> colors.faint.copy(alpha = .54f)
                    else -> colors.text
                }
                Box(
                    Modifier.width(slot).clip(MaterialTheme.shapes.medium)
                        .selectable(active, enabled, Role.Tab) { m.browse(date) }.semantics { contentDescription = description },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        Modifier.padding(horizontal = 3.dp).fillMaxWidth().heightIn(min = 70.dp)
                            .background(if (active) colors.accent else Color.Transparent, RoundedCornerShape(18.dp))
                            .clearAndSetSemantics { }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                    ) {
                        Label(date.print("EEEEE"), 13, if (active || !enabled) ink else colors.faint, 600)
                        Label(date.dayOfMonth.toString(), 18, ink, 700)
                        Box(Modifier.size(5.dp).background(when {
                            !marked -> Color.Transparent
                            active -> colors.on
                            else -> colors.positive
                        }, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayControls(m: JournalModel) {
    var calendar by rememberSaveable { mutableStateOf(false) }
    if (calendar) ChooseDate(m.homeDate, last = m.today, dismiss = { calendar = false }, select = m::browse)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Choose day") {
            calendar = true
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val large = LocalDensity.current.fontScale > 1.4f
            val pattern = when {
                m.today.year != m.homeDate.year -> if (large) "d/M/yy" else "d MMM yyyy"
                large -> "d MMM"
                else -> "EEE, d MMM"
            }
            Heading(m.homeDate.print(pattern), if (large) 17 else 21, Modifier.weight(1f, false))
            Glyph(R.drawable.ic_chevron_down, 17)
        }
        if (m.homeDate == m.today) TodayTools(m)
        else Row(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { m.browse(m.today) },
            verticalAlignment = Alignment.CenterVertically) { Label("Back to today", 14, colors.accent, 700) }
    }
}

@Composable
private fun EmptyDay(m: JournalModel) {
    val first = m.entries.isEmpty()
    Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(if (first) R.drawable.ic_sprout else R.drawable.ic_receipt_text, if (first) "A fresh start" else "No entries",
            if (first) "Log a purchase to see it here." else "Nothing recorded for " + m.homeDate.print("d MMMM") + ".")
        if (first) {
            Action("Add first expense", R.drawable.ic_plus) { m.start(date = m.homeDate) }
            AddSourceButton("Add account") { m.editAccount() }
        }
    }
}

@Composable
private fun DayRow(m: JournalModel, e: Entry, divider: Boolean) {
    val recent = m.savedId == e.id && !colors.reduced
    val arrival = remember(e.id) { Animatable(if (recent) 0f else 1f) }
    LaunchedEffect(recent) {
        if (recent) arrival.animateTo(1f, tween(260)) else arrival.snapTo(1f)
    }
    Column(Modifier.padding(horizontal = 20.dp).graphicsLayer {
        translationY = (arrival.value - 1f) * 14.dp.toPx()
        alpha = .5f + .5f * arrival.value
    }) {
        if (divider) HorizontalDivider(color = colors.rule)
        Purchase(m, e)
    }
}

@Composable
private fun Repeat(m: JournalModel, e: Entry) {
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().heightIn(min = 50.dp)
            .clip(MaterialTheme.shapes.medium).background(colors.surface)
            .clickable(role = Role.Button) { m.start(e, date = m.homeDate) }.padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Glyph(R.drawable.ic_repeat2, 18, colors.secondary)
        Label("Repeat " + e.label(), 16, colors.secondary, 600, Modifier.weight(1f), 2)
        Label(m.label(e.amount), 16, colors.text, 700, Modifier.widthIn(max = 132.dp))
        Glyph(R.drawable.ic_chevron_right, 16, colors.secondary)
    }
}
