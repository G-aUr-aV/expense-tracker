package dev.gaurav.cointrack

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun ReportTabs(m: JournalModel, reset: () -> Unit) {
    val state = m.report
    val group = state.group
    var more by remember { mutableStateOf(false) }
    val third = when (group) {
        ReportGroup.Merchants, ReportGroup.Methods -> group
        else -> ReportGroup.Categories
    }
    fun select(value: ReportGroup) {
        more = false
        state.group = value
        reset()
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(19.dp)) {
            listOf(ReportGroup.Entries, ReportGroup.Accounts, third).forEach { option ->
                val active = group == option
                Box(Modifier.heightIn(min = 48.dp).selectable(active, role = Role.Tab) { select(option) },
                    contentAlignment = Alignment.Center) {
                    Label(option.name, 15, if (active) colors.accent else colors.faint, if (active) 700 else 500)
                    if (active) Box(Modifier.align(Alignment.BottomCenter).size(32.dp, 3.dp).background(colors.accent, CircleShape))
                }
            }
        }
        Box {
            Row(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { more = true }.padding(start = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Label("More", 14, colors.faint, 600)
                Glyph(R.drawable.ic_chevron_down, 16, colors.faint)
            }
            DropdownMenu(expanded = more, onDismissRequest = { more = false }, containerColor = colors.surface) {
                listOf(ReportGroup.Categories, ReportGroup.Merchants, ReportGroup.Methods).forEach { item ->
                    DropdownMenuItem(text = { Label(item.name) }, onClick = { select(item) })
                }
            }
        }
    }
    HorizontalDivider(color = colors.rule)
    val saved = m.prefs.savedReport
    val pinned = ReportGroup.pinned(m.prefs.savedGroup)
    if (saved != null && pinned != null && !state.searching) {
        Option(R.drawable.ic_pin, "Pinned · $saved") { state.group = pinned; state.label = saved }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
internal fun GroupRow(m: JournalModel, group: Breakdown, index: Int, total: Long, largest: Long) {
    val section = m.report.group
    val n = group.records.size
    val share = if (total > 0 && group.spent in 0..total && !m.hidden)
        " · " + (group.spent * 100.0 / total).roundToInt() + "%" else ""
    val first = group.records.first()
    val source = m.book!!.source(first.sourceId)
    val account = section == ReportGroup.Accounts && source != null
    val tint = when {
        group.spent < 0 -> colors.alert
        section == ReportGroup.Categories -> colors.categoryArt(group.label).second
        else -> colors.chart[index % colors.chart.size]
    }
    val amount = m.label(group.spent)
    val stack = LocalDensity.current.fontScale > 1.35f || amount.length > 11
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { m.report.label = group.label }.padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                section == ReportGroup.Categories -> Badge(group.label)
                section == ReportGroup.Merchants -> MerchantIcon(group.label, first.category)
                account -> SourceIcon(source.productDetails(), source.type != SourceType.Bank, 52)
                else -> Symbol(first.choice().icon(), tint)
            }
            Column(Modifier.weight(1f)) {
                Label(if (account) source.displayName() else group.label, 16, weight = 700, lines = 2)
                Label((if (n == 1) "1 entry" else "$n entries") + share, 13, colors.faint)
                if (stack) Label(amount, 16, weight = 600)
            }
            if (!stack) Label(amount, 16, weight = 600)
            Glyph(R.drawable.ic_chevron_right, 16, colors.faint)
        }
        if (!m.hidden) {
            val ratio by animateFloatAsState(abs(group.spent) / largest.toFloat(), tween(colors.duration(240)), label = "Share")
            Box(Modifier.fillMaxWidth().height(5.dp).background(colors.rule, CircleShape)) {
                Box(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(tint, CircleShape))
            }
        }
    }
}
