package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun Review(m: JournalModel, scroll: LazyListState, inner: LazyListState, dayScroll: LazyListState) {
    val scope = rememberCoroutineScope()
    val state = m.report
    val book = m.book!!
    val month = state.month
    val group = state.group
    val criteria = state.filters
    val drill = state.label.isNotEmpty()
    val query = state.search
    val trend = !state.searching || state.showChart && !criteria.allMonths
    val rows = remember(book, month, query, criteria) { book.period(month, query, criteria) }
    val groups = remember(rows, group, book.sources) {
        if (group == ReportGroup.Entries) emptyList() else rows.breakdown(group, book)
    }
    val result = if (drill) groups.firstOrNull { it.label == state.label }?.records.orEmpty() else rows
    val earlier = remember(book, month, query, group, state.label, criteria, trend) {
        if (!trend) emptyList() else {
            val prior = book.period(month.minusMonths(1), query, criteria)
            if (drill) prior.filter { it.isSpending() && it.groupLabel(group, book) == state.label } else prior
        }
    }
    val spending = remember(result) { result.sumOf(Entry::spent) }
    val largest = remember(groups) { groups.maxOfOrNull { abs(it.spent) }?.coerceAtLeast(1) ?: 1L }
    val list = if (drill) inner else scroll
    fun reset() { scope.launch { list.scrollToItem(0) } }
    val datePattern = if (criteria.allMonths) "d MMM yyyy" else "d MMM"
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp)) {
        if (drill) GroupHeading(m) else ReviewHeading(m, rows.isNotEmpty(), ::reset)
        if (state.searching && !drill) SearchFields(m, ::reset)
        if (!criteria.allMonths) MonthPicker(m, ::reset)
        LazyColumn(Modifier.fillMaxWidth(), state = list, contentPadding = PaddingValues(bottom = 14.dp)) {
            item {
                Spacer(Modifier.height(6.dp))
                if (!trend) {
                    MatchSummary(m, result, drill) { state.showChart = true }
                } else {
                    SpendingChart(m, result, earlier, spending)
                    if (state.searching) Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { state.showChart = false },
                        contentAlignment = Alignment.Center) { Label("Hide chart", 14, colors.accent, 600) }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (!drill && criteria.kind != Kind.Transfer && criteria.kind != Kind.Income) item {
                ReportTabs(m) { reset() }
            }
            if (result.isEmpty() || (group != ReportGroup.Entries && groups.isEmpty())) {
                item {
                    EmptyState(R.drawable.ic_receipt_text, if (!state.searching) "No spending yet" else "No matches",
                        if (!state.searching) "Expenses for " + month.title() + " will appear here." else "Try a different word or month.")
                }
            } else if (group == ReportGroup.Entries || drill) {
                items(result, key = { it.id }) { row ->
                    val detail = LocalDate.parse(row.day).print(datePattern) + " · " + book.receiptLabel(row) +
                        if (row.merchant.isBlank()) "" else " · " + row.category
                    Purchase(m, row, detail)
                    HorizontalDivider(color = colors.rule)
                }
            } else {
                itemsIndexed(groups, key = { _, item -> item.label }) { index, item ->
                    GroupRow(m, item, index, spending, largest)
                }
            }
        }
    }
    if (m.panel == Panel.Day) ReportDay(m, result, dayScroll)
}

@Composable
private fun ReviewHeading(m: JournalModel, hasRows: Boolean, reset: () -> Unit) {
    val state = m.report
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Heading("Review", 30, Modifier.weight(1f))
        if (!state.searching && hasRows && !m.hidden) {
            val large = LocalDensity.current.fontScale > 1.3f
            Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(MaterialTheme.shapes.large)
                .clickable(role = Role.Button) {
                    state.recapPage = 0
                    m.go(Screen.Recap)
                }, contentAlignment = Alignment.Center) {
                Row(Modifier.background(colors.tint(colors.secondary), MaterialTheme.shapes.large)
                    .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Glyph(R.drawable.ic_constellation, 18, colors.secondary, if (large) "Recap" else null)
                    if (!large) Label("Recap", 14, colors.secondary, 700)
                }
            }
        }
        RoundIcon(if (state.searching) R.drawable.ic_x else R.drawable.ic_search,
            if (state.searching) "Close search" else "Search") {
            state.toggleSearch()
            reset()
        }
    }
}

@Composable
private fun GroupHeading(m: JournalModel) {
    val state = m.report
    val pinned = m.prefs.savedReport == state.label && m.prefs.savedGroup == state.group.id
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundIcon(R.drawable.ic_chevron_left, "Back to report") { m.back() }
        Heading(state.label, 27, Modifier.weight(1f))
        if (!state.searching) RoundIcon(if (pinned) R.drawable.ic_circle_check else R.drawable.ic_pin,
            if (pinned) "Unpin report" else "Pin report") {
            val next = m.prefs.copy(
                savedReport = if (pinned) null else state.label,
                savedGroup = if (pinned) null else state.group.id
            )
            m.settings(next) { m.tell(if (pinned) "Report unpinned" else "Pinned in Review") }
        }
    }
}
