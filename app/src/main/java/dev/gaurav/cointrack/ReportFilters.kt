package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp

@Composable internal fun SearchFields(m: JournalModel, reset: () -> Unit) {
    val f=m.report.filters
    val focus=LocalFocusManager.current
    fun edit() { focus.clearFocus(); m.panel=Panel.Filters }
    Row(verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Input("Merchant, account, note or amount",m.report.search) { m.report.search=it; reset() }
        }
        RoundIcon(R.drawable.ic_sliders_horizontal,"Filter transactions") { edit() }
    }
    if (f.count>0) {
        val criteria=listOfNotNull(
            if(f.allMonths) "All months" else null,
            f.kind?.name,
            m.book!!.source(f.accountId)?.displayName(),
            if(m.hidden && (f.minimum!=null || f.maximum!=null)) "Amount" else when {
                f.minimum!=null && f.maximum!=null -> m.label(f.minimum)+" – "+m.label(f.maximum)
                f.minimum!=null -> "From "+m.label(f.minimum)
                f.maximum!=null -> "Up to "+m.label(f.maximum)
                else -> null
            },
            f.order.takeIf { it!=ReportOrder.Latest }?.label
        )
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
            Label(criteria.joinToString(" · "),14,colors.accent,600,Modifier.weight(1f).clickable { edit() },lines=2)
            RoundIcon(R.drawable.ic_x,"Clear filters") { m.report.filters=ReportFilters();reset() }
        }
    }
    if(m.panel==Panel.Filters) FilterSheet(m,reset)
}

@Composable private fun FilterSheet(m: JournalModel, reset: () -> Unit) {
    val f=m.report.filters
    var all by rememberSaveable { mutableStateOf(f.allMonths) }
    var kind by rememberSaveable { mutableStateOf(f.kind) }
    var sourceId by rememberSaveable { mutableStateOf(f.accountId) }
    var low by rememberSaveable { mutableStateOf(f.minimum?.let { number(it,m.code) }.orEmpty()) }
    var high by rememberSaveable { mutableStateOf(f.maximum?.let { number(it,m.code) }.orEmpty()) }
    var order by rememberSaveable { mutableStateOf(f.order) }
    val min=parseAmount(low,m.code)
    val max=parseAmount(high,m.code)
    val error=when {
        (low.isNotEmpty() && min==null) || (high.isNotEmpty() && max==null) -> "Enter positive amounts or leave the fields empty."
        min!=null && max!=null && min>max -> "Minimum must be less than or equal to maximum."
        else -> null
    }
    fun apply(value: ReportFilters) { m.report.group = ReportGroup.Entries; m.report.filters=value; m.back(); reset() }
    Sheet(m,"Filters") {
        Segments(listOf(m.report.month.atDay(1).print("MMM yyyy"),"All months"),if(all) 1 else 0) { all=it==1 }
        CardGroup {
            FilterChoice(R.drawable.ic_receipt_text,"Entry type",kind?.name ?: "All types",
                listOf("All types")+Kind.entries.map { it.name }) { kind=Kind.entries.getOrNull(it-1) }
            val sources=m.book!!.sources
            if(sources.isNotEmpty()) {
                FilterChoice(R.drawable.ic_wallet_minimal,"Account",m.book!!.source(sourceId)?.displayName() ?: "All accounts",
                    listOf("All accounts")+sources.map { it.displayName() + if(it.archived) " · Archived" else "" }) {
                    sourceId=sources.getOrNull(it-1)?.id
                }
            }
        }
        Label("Amount in "+m.code,15,colors.faint,600)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { Input("Minimum",low,12,true) { low=it } }
            Box(Modifier.weight(1f)) { Input("Maximum",high,12,true) { high=it } }
        }
        if(error!=null) Label(error,14,colors.alert)
        Label("Sort entries",15,colors.faint,600)
        Segments(ReportOrder.entries.map { it.label },order.ordinal) { order=ReportOrder.entries[it] }
        Action("Apply filters",enabled=error==null) { apply(ReportFilters(all,kind,sourceId,min,max,order)) }
        if (f.count>0) Action("Clear filters",R.drawable.ic_x,false) { apply(ReportFilters()) }
    }
}

@Composable private fun FilterChoice(icon: Int, name: String, current: String, options: List<String>, choose: (Int)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Option(icon,name,current) { expanded=true }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false},containerColor=colors.surface) {
            options.forEachIndexed { i,value ->
                DropdownMenuItem(text={ Label(value,16,if(value==current) colors.accent else colors.text) },
                    onClick={ choose(i);expanded=false })
            }
        }
    }
}

@Composable internal fun MatchSummary(m: JournalModel, rows: List<Entry>, drill: Boolean, toggle: () -> Unit) {
    val kind=if(drill) null else m.report.filters.kind
    val label=when(kind) {
        Kind.Income -> "Income"
        Kind.Transfer -> "Transferred"
        Kind.Refund -> "Refunded"
        Kind.Expense -> "Purchases"
        null -> "Net spending"
    }
    val amount=remember(rows,kind) { rows.sumOf { if(kind==null) it.spent() else it.amount } }
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(label+" · "+rows.size+if(rows.size==1) " match" else " matches",14,colors.faint)
            Label(m.label(amount),24,weight=700)
        }
        if(!m.report.filters.allMonths && kind!=Kind.Income && kind!=Kind.Transfer)
            RoundIcon(R.drawable.ic_chart_no_axes_column,"Show chart") { toggle() }
    }
}
