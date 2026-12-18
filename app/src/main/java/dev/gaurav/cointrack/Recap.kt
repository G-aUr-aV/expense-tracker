package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun Recap(m: JournalModel, dayScroll: LazyListState) {
    val state = m.report
    val recap = remember(m.book, state.month) { MonthlyRecap(m.book!!.period(state.month)) }
    val count = if (recap.purchaseCount == 0) 1 else 3
    val pager = rememberPagerState(initialPage = state.recapPage.coerceAtMost(count - 1)) { count }
    val scope = rememberCoroutineScope()
    val reduced = colors.reduced
    fun show(page: Int) {
        scope.launch {
            if (reduced) pager.scrollToPage(page) else pager.animateScrollToPage(page)
        }
    }
    val page = pager.currentPage.coerceAtMost(count - 1)
    LaunchedEffect(page) { state.recapPage = page }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(R.drawable.ic_constellation, 23, colors.secondary)
            Label(state.month.title(), 20, weight = 700, modifier = Modifier.weight(1f))
            RoundIcon(R.drawable.ic_x, "Close recap", action = m::back)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)
            .semantics { contentDescription = "Page ${page + 1} of $count" }, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            repeat(count) { i ->
                Box(Modifier.height(4.dp).weight(1f).background(if (i <= page) colors.accent else colors.outline, CircleShape))
            }
        }
        HorizontalPager(pager, modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.Top) { index ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
                when (index) {
                    0 -> Snapshot(m, recap)
                    1 -> CategoryRecap(m, recap)
                    else -> RoutineRecap(m, recap)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) RoundIcon(R.drawable.ic_chevron_left, "Previous page",
                Modifier.background(colors.surface, CircleShape)) { show(page - 1) }
            val last = page == count - 1
            Action(if (last) "Back to Review" else if (page == 0) "See categories" else "See patterns",
                if (last) R.drawable.ic_check else R.drawable.ic_arrow_right) {
                if (last) m.back() else show(page + 1)
            }
        }
    }
    if (m.panel == Panel.Day) ReportDay(m, recap.rows, dayScroll)
}

@Composable
private fun Snapshot(m: JournalModel, recap: MonthlyRecap) {
    val amount = m.label(recap.net)
    Box(Modifier.fillMaxWidth().heightIn(min = 250.dp)) {
        Scene(Modifier.matchParentSize(), pulse = m.report.month, wideText = amount.length > 7)
        Column(Modifier.padding(start = 20.dp, end = 14.dp, top = 56.dp, bottom = 42.dp)) {
            Label("Net spending", 18, weight = 600)
            AmountTitle(amount, 50)
            Spacer(Modifier.height(12.dp))
            val count = recap.dayCount
            Label(if (count == 1) "1 day with purchases" else "$count days with purchases",
                14, colors.text, 700, Modifier.background(colors.surface, CircleShape).padding(horizontal = 14.dp, vertical = 9.dp))
        }
    }
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Heading(if (m.report.month == java.time.YearMonth.from(m.today)) "The month so far" else "Month totals", 23)
        CardGroup {
            val count = recap.purchaseCount
            StatRow(R.drawable.ic_shopping_bag, if (count == 1) "1 purchase" else "$count purchases",
                m.label(recap.gross), colors.warm)
            HorizontalDivider(color = colors.rule)
            StatRow(R.drawable.ic_undo2, "Refunds", m.label(recap.refunds), colors.positive)
            if (recap.income > 0L) {
                HorizontalDivider(color = colors.rule)
                StatRow(R.drawable.ic_briefcase_business, "Income", m.label(recap.income), colors.secondary)
            }
        }
        recap.peak?.let { peak ->
            Heading("Biggest purchase day", 22, Modifier.padding(top = 6.dp))
            CardGroup {
                Option(R.drawable.ic_calendar_days, peak.date.print("EEEE, d MMM"),
                    m.label(peak.amount) + " before refunds", tint = colors.accent) {
                    m.openDay(peak.date.dayOfMonth)
                }
            }
        }
    }
}

@Composable
private fun StatRow(icon: Int, label: String, value: String, tint: Color) {
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Symbol(icon, tint, 38)
        if (LocalDensity.current.fontScale > 1.3f || value.length > 11) {
            Column {
                Label(label, 15, colors.faint)
                Label(value, 17, weight = 700)
            }
        } else {
            Label(label, 16, weight = 600, modifier = Modifier.weight(1f))
            Label(value, 17, weight = 700)
        }
    }
}

@Composable
internal fun RecapLink(m: JournalModel, group: ReportGroup, item: RecapItem, subtitle: String, tint: Color) {
    val amount = m.label(item.total)
    val large = LocalDensity.current.fontScale > 1.35f || amount.length > 11
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(MaterialTheme.shapes.small)
        .clickable(role = Role.Button, onClickLabel = "View entries") { m.reviewPurchases(group, item.name) }
        .padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (group == ReportGroup.Categories) Symbol(colors.categoryArt(item.name).first, tint)
        else MerchantIcon(item.name, item.category)
        Column(Modifier.weight(1f)) {
            Label(item.name, 17, weight = 700, lines = 2)
            Label(subtitle, 14, colors.faint)
            if (large) Label(amount, 16, weight = 700)
        }
        if (!large) Label(amount, 16, weight = 700)
        Glyph(R.drawable.ic_chevron_right, 17, colors.faint)
    }
}
