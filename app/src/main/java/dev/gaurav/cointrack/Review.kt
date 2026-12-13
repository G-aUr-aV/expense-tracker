package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

private val views = listOf("Entries","Categories","Merchants","Accounts","Methods")

@Composable fun Review(m: JournalModel, scroll: LazyListState, inner: LazyListState) {
    val scope = rememberCoroutineScope()
    val month = m.month
    val book = m.book!!
    val section = m.section
    val criteria=m.filters
    var showChart by rememberSaveable(m.searching,criteria) { mutableStateOf(false) }
    val rows = remember(book,month,m.search,criteria) { book.period(month,m.search,criteria) }
    val groups = remember(rows,section,book.sources) { rows.breakdown(section,book) }
    val drill = m.filter.isNotEmpty()
    val result = if (drill) groups.firstOrNull { it.label == m.filter }?.records.orEmpty() else rows
    val earlier = remember(book,month,m.search,section,m.filter,criteria) {
        if(criteria.allMonths) emptyList() else book.period(month.minusMonths(1),m.search,criteria).filter {
            !drill || (it.isSpending() && it.groupLabel(section,book) == m.filter)
        }
    }
    fun reset() { scope.launch { scroll.scrollToItem(0) } }
    val spending = result.sumOf { it.spent() }
    val largest = groups.maxOfOrNull { abs(it.spent) }?.coerceAtLeast(1) ?: 1L
    val saved = m.prefs.savedReport
    val pinned = drill && saved == m.filter && m.prefs.savedGroup == section
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp).padding(top=12.dp)) {
        if (drill) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                RoundIcon(R.drawable.ic_chevron_left,"Back to report") { m.back() }
                Heading(m.filter,27,Modifier.weight(1f))
                if(!m.searching) RoundIcon(if (pinned) R.drawable.ic_circle_check else R.drawable.ic_pin,
                    if (pinned) "Unpin report" else "Pin report") {
                    m.settings(m.prefs.copy(savedReport=if (pinned) null else m.filter,savedGroup=if(pinned) null else section)) {
                        m.tell(if (pinned) "Report unpinned" else "Pinned in Review")
                    }
                }
            }
        } else Top("Review", if (m.searching) R.drawable.ic_x else R.drawable.ic_search,
            if (m.searching) "Close search" else "Search") {
            m.searching = !m.searching
            if(m.searching) m.section=0
            m.search = ""
            reset()
        }
        if (m.searching && !drill) SearchFields(m) { reset() }
        if(!criteria.allMonths) MonthPicker(m) { reset() }
        LazyColumn(Modifier.fillMaxWidth(), state = if (drill) inner else scroll, contentPadding = PaddingValues(bottom = 14.dp)) {
            item {
                Spacer(Modifier.height(6.dp))
                if (m.searching && (!showChart || criteria.allMonths)) {
                    MatchSummary(m,result,drill) { showChart=true }
                } else {
                    SpendingChart(m,result,earlier,spending)
                    if (m.searching) Box(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable { showChart=false },
                        contentAlignment=Alignment.Center) { Label("Hide chart",14,colors.accent,600) }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (!drill && criteria.kind !in setOf(Kind.Transfer,Kind.Income)) item {
                var more by remember { mutableStateOf(false) }
                val third=if(section in listOf(2,4)) section else 1
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
                        listOf(0,3,third).forEach { index ->
                            val on=section==index
                            Box(Modifier.heightIn(min=48.dp).semantics { selected=on }
                                .clickable { m.section=index;reset() },contentAlignment=Alignment.Center) {
                                Label(views[index],15,if(on) colors.accent else colors.faint,if(on) 700 else 500)
                                if(on) Box(Modifier.align(Alignment.BottomCenter).size(32.dp,3.dp)
                                    .background(colors.accent,RoundedCornerShape(2.dp)))
                            }
                        }
                    }
                    Box {
                        Row(Modifier.heightIn(min=48.dp).clickable { more=true }.padding(start=6.dp),verticalAlignment=Alignment.CenterVertically) {
                            Label("More",14,colors.faint,600)
                            Glyph(R.drawable.ic_chevron_down,16,colors.faint)
                        }
                        DropdownMenu(expanded=more,onDismissRequest={more=false},containerColor=colors.surface) {
                            listOf(1,2,4).forEach { index ->
                                DropdownMenuItem(text={ Label(views[index]) },onClick={ more=false;m.section=index;reset() })
                            }
                        }
                    }
                }
                HorizontalDivider(color=colors.rule)
                if (saved != null && m.prefs.savedGroup in 1..4 && !m.searching) {
                    Option(R.drawable.ic_pin,"Pinned · $saved") {
                        m.section = requireNotNull(m.prefs.savedGroup)
                        m.filter = saved
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (result.isEmpty() || (section != 0 && groups.isEmpty())) {
                item { EmptyState(R.drawable.ic_receipt_text, if (!m.searching) "No spending yet" else "No matches",
                    if (!m.searching) "Expenses for " + month.title() + " will appear here." else "Try a different word or month.") }
            } else if (section == 0 || drill) {
                items(result,key = { it.id }) { row ->
                    Purchase(m,row,LocalDate.parse(row.day).print(if(criteria.allMonths) "d MMM yyyy" else "d MMM") + " · " + book.receiptLabel(row) +
                        if (row.merchant.isBlank()) "" else " · " + row.category)
                    HorizontalDivider(color=colors.rule)
                }
            } else {
                itemsIndexed(groups,key={_,g -> g.label}) { index,group ->
                    val n = group.records.size
                    val share = if (spending > 0 && group.spent in 0..spending && !m.hidden)
                        " · " + Math.round(group.spent * 100.0 / spending) + "%" else ""
                    val ratio by animateFloatAsState(abs(group.spent) / largest.toFloat(),
                        tween(if(m.prefs.reduced) 0 else 240),label="Share")
                    Column(Modifier.fillMaxWidth().clickable { m.filter = group.label }.padding(vertical=12.dp),
                        verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                            val first=group.records.first()
                            val source=book.source(first.sourceId)
                            when {
                                section==1 -> Badge(group.label)
                                section==2 -> MerchantIcon(group.label,first.category)
                                section==3 && source!=null -> SourceIcon(source.productDetails(),source.type!=SourceType.Bank,52)
                                else -> Glyph(first.choice().icon(),21,colors.accent)
                            }
                            Column(Modifier.weight(1f)) {
                                Label(if(section==3 && source!=null) source.displayName() else group.label,16,weight=700,lines=2)
                                Label((if(n == 1) "1 entry" else "$n entries")+share,13,colors.faint)
                            }
                            Label(m.label(group.spent),16,weight=600,modifier=Modifier.widthIn(max=140.dp))
                            Glyph(R.drawable.ic_chevron_right,16,colors.faint)
                        }
                        if (!m.hidden) Box(Modifier.fillMaxWidth().height(5.dp).background(colors.rule,RoundedCornerShape(6.dp))) {
                            Box(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(
                                if(group.spent < 0) colors.alert else barColor(index), RoundedCornerShape(6.dp)))
                        }
                    }
                }
            }
        }
    }
    if (m.panel == Panel.Day) {
        val day = month.atDay(m.chartDay.coerceIn(1,month.lengthOfMonth()))
        val purchases = result.filter { it.day == day.toString() && it.isSpending() }
        Sheet(m,day.print("d MMMM")) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                if (day.dayOfMonth > 1) RoundIcon(R.drawable.ic_chevron_left,"Previous day") { m.chartDay-- }
                else Spacer(Modifier.size(48.dp))
                Label(m.label(purchases.sumOf { it.spent() })+" net spent",18,weight=600,modifier=Modifier.weight(1f),center=true)
                if (day.dayOfMonth < month.lengthOfMonth() && day < m.today)
                    RoundIcon(R.drawable.ic_chevron_right,"Next day") { m.chartDay++ }
                else Spacer(Modifier.size(48.dp))
            }
            if (purchases.isEmpty()) Label("No purchases on this day.",15,colors.faint)
            purchases.forEach { Purchase(m,it) }
        }
    }
}

@Composable private fun barColor(index: Int): Color {
    val dark = colors.night
    return when (index%4) {
        0 -> colors.accent
        1 -> Color(if (dark) 0xff8fcebc else 0xff438477)
        2 -> Color(if (dark) 0xffffc690 else 0xffbf7942)
        else -> Color(if (dark) 0xffbab5f8 else 0xff8173ae)
    }
}

@Composable private fun SpendingChart(m: JournalModel, rows: List<Entry>, earlier: List<Entry>, spending: Long) {
    val series = remember(rows,earlier,m.month,m.today) { spendingSeries(m.month,m.today,rows,earlier) }
    val days = series.now.lastIndex
    val previous = m.month.minusMonths(1).atDay(1).print("MMM")
    val income = rows.filter { it.kind == Kind.Income }.sumOf { it.amount }
    val main = colors.accent
    val other = if (colors.night) Color(0xffedbb93) else Color(0xffa05625)
    val rule = colors.rule
    val delta = series.change
    val reveal = remember(series) { Animatable(if (m.prefs.reduced) 1f else 0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f,tween(if (m.prefs.reduced) 0 else 380)) }
    fun openDay(day: Int) { m.chartDay=day.coerceIn(1,days); m.panel=Panel.Day }
    CardGroup {
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Label(if (!m.searching) "Net spending" else "Matching spend",15,weight=600)
            Label("1–$days " + m.month.atDay(1).print("MMM"),14,colors.faint)
        }
        Label(m.label(spending),if (m.label(spending).length < 10) 40 else 28,weight=600)
        if (income > 0) Label("Income  +" + m.label(income),14,colors.accent)
        if (!m.hidden && (rows.isNotEmpty() || earlier.isNotEmpty())) {
            val old = series.before.last()
            val percent = if (old > 0) " (" + String.format(Locale.ENGLISH,"%.1f",abs(delta)*100.0/old) + "%)" else ""
            Label(when {
                delta == 0L -> "Unchanged"
                else -> m.label(abs(delta)) + (if(delta > 0) " more" else " less") + percent
            } + " vs 1–${series.before.lastIndex} $previous",14,colors.faint,600)
            val daily = series.now.zipWithNext { a,b -> b-a }
            Canvas(Modifier.fillMaxWidth().height(103.dp).padding(vertical=10.dp)
                .semantics {
                    contentDescription = "Cumulative spending. Previous period " + m.label(old) + ". Daily changes. " +
                        daily.mapIndexed { i,d -> "Day ${i+1} " + m.label(d) }.joinToString(", ")
                    onClick("View last day") { openDay(days); true }
                }.pointerInput(days) { detectTapGestures { p -> openDay(Math.round(p.x / size.width * days)) } }) {
                val range = (series.ceiling - series.floor).coerceAtLeast(1)
                fun y(v: Long) = size.height * (series.ceiling - v) / range.toFloat()
                val step = (size.width-8.dp.toPx()) / days
                fun x(i: Int) = 4.dp.toPx()+i*step
                listOf(0f,.5f,1f).forEach { f ->
                    drawLine(rule,Offset(0f,size.height*f),Offset(size.width,size.height*f),1.dp.toPx())
                }
                if (series.floor < 0) drawLine(other.copy(alpha=.5f),Offset(0f,y(0)),Offset(size.width,y(0)))
                fun plot(values: List<Long>,current: Boolean) {
                    val path = Path().apply {
                        moveTo(x(0),y(0))
                        for (i in 1..values.lastIndex) lineTo(x(i),y(values[i]))
                    }
                    val color = if (current) main else other
                    val dash = if (current) null else PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),5.dp.toPx()))
                    drawPath(path,color,style=Stroke((if(current) 3.dp else 2.dp).toPx(),cap=StrokeCap.Round,pathEffect=dash))
                    if (current) {
                        path.lineTo(x(values.lastIndex),size.height)
                        path.lineTo(x(0),size.height)
                        path.close()
                        drawPath(path,Brush.verticalGradient(listOf(color.copy(alpha=.21f),Color.Transparent)))
                        drawCircle(color,4.dp.toPx(),Offset(x(values.lastIndex),y(values.last())))
                    }
                }
                clipRect(top=-10.dp.toPx(),right=size.width*reveal.value,bottom=size.height+10.dp.toPx()) {
                    plot(series.before,false)
                    plot(series.now,true)
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom=4.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                Label("━  " + m.month.atDay(1).print("MMM"),13,main,600)
                Label("┄  $previous",13,other,600)
                Label("Tap a day",13,colors.faint)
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
            Heading("Budgets",30,Modifier.padding(vertical=8.dp))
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
