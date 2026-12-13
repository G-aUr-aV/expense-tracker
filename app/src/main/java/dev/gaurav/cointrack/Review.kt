package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private fun YearMonth.title() = format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH))

@Composable private fun MonthPicker(m: JournalModel, reset: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundIcon(R.drawable.ic_chevron_left,"Previous month") {
            m.month = m.month.minusMonths(1); m.filter = ""; reset()
        }
        Box(Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClickLabel = "Current month") {
            m.month = YearMonth.from(m.today); m.filter = ""; reset()
        }, contentAlignment = Alignment.Center) { Label(m.month.title(),17, weight = 600) }
        RoundIcon(R.drawable.ic_chevron_right,"Next month") {
            m.month = m.month.plusMonths(1); m.filter = ""; reset()
        }
    }
}

@Composable fun Review(m: JournalModel, scroll: LazyListState, inner: LazyListState) {
    val scope = rememberCoroutineScope()
    val month = m.month
    val rows = remember(m.book,month,m.search) { m.book!!.period(month,m.search) }
    val groups = remember(rows, m.section) { rows.breakdown(m.section) }
    val drill = m.filter.isNotEmpty()
    val result = if (drill) groups.firstOrNull { it.label == m.filter }?.records.orEmpty() else rows
    fun reset() { scope.launch { scroll.scrollToItem(0) } }
    val spending = result.sumOf { it.spent() }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp).padding(top = 14.dp)) {
        if (drill) Top(m.filter) { m.back() }
        else Top("Review", if (m.searching) R.drawable.ic_x else R.drawable.ic_search,
            if (m.searching) "Close search" else "Search") {
            m.searching = !m.searching
            m.search = ""
            reset()
        }
        if (m.searching && !drill) Input("Merchant, category, note or amount",m.search) { m.search = it; reset() }
        MonthPicker(m) { reset() }
        LazyColumn(Modifier.fillMaxWidth(), state = if (drill) inner else scroll, contentPadding = PaddingValues(bottom = 14.dp)) {
            item {
                Spacer(Modifier.height(8.dp))
                SpendingChart(m,result,spending)
                Spacer(Modifier.height(12.dp))
            }
            if (!drill) item {
                Segments(listOf("Entries","Categories","Merchants"),m.section) { m.section = it; reset() }
                Spacer(Modifier.height(8.dp))
            }
            if (result.isEmpty() || (m.section != 0 && groups.isEmpty())) {
                item { EmptyState(R.drawable.ic_receipt_text, if (m.search.isEmpty()) "No spending yet" else "No matches",
                    if (m.search.isEmpty()) "Expenses for " + month.title() + " will appear here." else "Try a different word or month.") }
            } else if (m.section == 0 || drill) {
                items(result,key = { it.id }) { row ->
                    Purchase(m,row,LocalDate.parse(row.day).print("d MMM") + " · " + row.payment + if (row.merchant.isBlank()) "" else " · " + row.category)
                    HorizontalDivider(color = colors.rule)
                }
            } else items(groups,key = { it.label }) { group ->
                val n = group.records.size
                val share = if (spending > 0 && group.spent >= 0 && !m.hidden) " · " + Math.round(group.spent * 100.0 / spending) + "%" else ""
                RecordRow(group.records.first().category, group.label, (if (n == 1) "1 entry" else "$n entries") + share,
                    m.label(-group.spent),group.spent < 0) { m.filter = group.label }
                HorizontalDivider(color = colors.rule)
            }
        }
    }
}

@Composable private fun SpendingChart(m: JournalModel, rows: List<Entry>, spending: Long) {
    val daily = remember(rows,m.month,m.today) { rows.dailySpending(m.month,m.today) }
    val peak = daily.maxOf { abs(it) }.coerceAtLeast(1)
    val income = rows.filter { it.kind == Kind.Income }.sumOf { it.amount }
    CardGroup {
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(if (m.search.isBlank()) "Net spending" else "Matching spend", 16,weight = 600)
            Label("1–" + daily.size + " " + m.month.atDay(1).print("MMM"),14,colors.faint)
        }
        Label(m.label(spending),if (m.label(spending).length < 10) 44 else 30,weight = 600)
        if (income > 0) Label("Income  +" + m.label(income),14,colors.accent)
        if (!m.hidden && rows.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().height(70.dp).padding(top = 14.dp).semantics {
                contentDescription = "Daily net spending. Highest absolute change " + m.label(peak)
            }, horizontalArrangement = Arrangement.spacedBy(if (daily.size > 20) 3.dp else 6.dp), verticalAlignment = Alignment.Bottom) {
                daily.forEachIndexed { index, value ->
                    val height by animateFloatAsState((abs(value) / peak.toFloat()).coerceAtLeast(.05f),tween(if (m.prefs.reduced) 0 else 230), label = "Spending")
                    val color = when {
                        value == 0L -> colors.rule
                        value < 0 -> if (colors.night) Color(0xffffd2a3) else Color(0xff975127)
                        index == daily.lastIndex -> colors.accent
                        colors.night -> Color(0xff81ac93)
                        else -> Color(0xff618871)
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(height).background(color,RoundedCornerShape(8.dp)))
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),horizontalArrangement = Arrangement.SpaceBetween) {
                Label(m.month.atDay(1).print("d MMM"),13,colors.faint)
                Label(m.month.atDay(daily.size).print("d MMM"),13,colors.faint)
            }
        }
    }
}

@Composable fun Budgets(m: JournalModel) {
    val limits = remember(m.book,m.month) { m.book!!.allocations(m.month) }
    val total = limits.sumOf { it.limit }
    val spent = limits.sumOf { it.spent }
    fun edit(name: String = "") { m.budgetCategory = name; m.panel = Panel.Limit }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentPadding = PaddingValues(vertical = 14.dp)) {
        item {
            Top("Budgets",R.drawable.ic_circle_plus,"New limit") { edit() }
            MonthPicker(m)
            if (limits.isEmpty()) EmptyState(R.drawable.ic_piggy_bank,"Set your first limit","Choose one category and a monthly amount. Change it at any time.")
            else {
                Spacer(Modifier.height(10.dp))
                CardGroup {
                    Spacer(Modifier.height(5.dp))
                    Label(if (spent > total) "Over budget" else "Left in budgeted categories",15,colors.faint)
                    Label(m.label(abs(total - spent)),if (m.label(total).length < 10) 44 else 32,
                        if (spent > total) colors.alert else colors.text,600)
                    if (!m.hidden) {
                        Meter(m,Allocation("",spent,total))
                        Label(m.label(spent) + " of " + m.label(total) + " · " + Math.round(spent * 100.0 / total) + "% used",14,colors.faint)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        items(limits,key = { it.name }) { limit ->
            Column(Modifier.fillMaxWidth().clickable { edit(limit.name) }.padding(vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Badge(limit.name)
                    Label(limit.name,17,weight = 600, modifier = Modifier.weight(1f))
                    Label(m.label(limit.spent),17,weight = 600)
                }
                if (!m.hidden) {
                    Meter(m,limit)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                        Label("Limit " + m.label(limit.limit),14,colors.faint, modifier = Modifier.weight(1f))
                        Label(m.label(abs(limit.remainder)) + if (limit.remainder < 0) " over" else " left",
                            15, if (limit.remainder < 0) colors.alert else colors.accent)
                    }
                }
            }
            HorizontalDivider(color = colors.rule)
        }
        item {
            Spacer(Modifier.height(14.dp))
            Action("Add a budget",R.drawable.ic_plus,false) { edit() }
        }
    }
    if (m.panel == Panel.Limit) LimitEditor(m)
}

@Composable private fun Meter(m: JournalModel, allocation: Allocation) {
    val level by animateFloatAsState(allocation.fraction,tween(if (m.prefs.reduced) 0 else 220),label = "Limit")
    Box(Modifier.fillMaxWidth().padding(vertical = 11.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(colors.rule)) {
        Box(Modifier.fillMaxWidth(level).fillMaxHeight().background(if (allocation.remainder < 0) colors.alert else colors.accent, RoundedCornerShape(5.dp)))
    }
}

@Composable private fun LimitEditor(m: JournalModel) {
    val name = m.budgetCategory
    Sheet(m,name.ifBlank { "Choose category" }) {
        if (name.isBlank()) {
            val existing = m.book!!.limitsAt(m.month.toString())
            m.prefs.categories().forEach { category ->
                Option(R.drawable.ic_wallet_minimal,category,existing[category]?.let { "Edit · " + m.label(it) } ?: "") { m.budgetCategory = category }
            }
        } else {
            val first = maxOf(m.month, YearMonth.from(m.today))
            var offset by rememberSaveable { mutableIntStateOf(0) }
            val start = first.plusMonths(offset.toLong())
            val before = m.book!!.limitsAt(start.toString())[name]
            var raw by rememberSaveable(name) { mutableStateOf(before?.let { number(it,m.code) }.orEmpty()) }
            val value = parseAmount(raw,m.code)
            fun save(amount: Long) {
                val limit = Limit(name,start.toString(),amount)
                m.change({ m.back(); m.tell(if (amount == 0L) "Budget ended" else "Limit saved") }) { save(limit) }
            }
            Input("Monthly limit · " + m.code,raw,12,true) { raw = it }
            Segments(listOf(first.title(),first.plusMonths(1).title()),offset) { offset = it }
            Label("Applies from " + start.title() + " until the next change. Earlier months stay the same.",15,colors.faint)
            Action("Save limit",enabled = value != null && !m.busy) { value?.let { save(it) } }
            if (before != null) Action("End limit from " + start.title(), R.drawable.ic_x, false, !m.busy) { save(0L) }
            Action("View purchases",R.drawable.ic_receipt_text,false) {
                m.search = ""; m.searching = false; m.section = 1; m.filter = name; m.fromBudget = true; m.go(Screen.Review)
            }
        }
    }
}
