package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun Details(m: JournalModel) {
    val row = remember(m.entries, m.selected) { m.entries.find { it.id == m.selected } } ?: return
    val expense = row.kind == Kind.Expense
    val book = m.book!!
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Top(row.kind.name, R.drawable.ic_x, "Close", m::back)
        Ticket(m, row)
        CardGroup {
            Option(R.drawable.ic_pencil, "Edit entry") { m.start(row, edit = true) }
            if (expense) {
                HorizontalDivider(color = colors.rule)
                Option(R.drawable.ic_repeat2, "Repeat expense", tint = colors.secondary) { m.start(row) }
                Option(R.drawable.ic_pin, "Pin for next time", checked = row.pinned, tint = colors.warm) {
                    m.update(row.copy(pinned = !row.pinned))
                }
            }
        }
        if (expense) {
            val refunds = remember(m.entries, row.id) { m.entries.filter { it.parent == row.id } }
            RefundOptions(m, row, refunds)
            CardGroup {
                Reflection(m, row)
                Option(R.drawable.ic_zap, "Make a routine", "Add a shortcut, rule or subscription", tint = colors.secondary) {
                    m.routineSeed = Routine(merchant = row.merchant, category = row.category, sourceId = row.sourceId,
                        method = row.payment, amount = row.amount)
                    m.panel = Panel.Routine
                }
            }
        }
        if (row.parent != null) {
            book.entries.find { it.id == row.parent }?.let { parent ->
                CardGroup {
                    Option(R.drawable.ic_receipt_text, "Original expense", parent.label() + " · " + m.label(parent.amount),
                        tint = colors.positive) { m.follow(parent) }
                }
            }
        }
        Option(R.drawable.ic_trash2, "Delete entry") { m.panel = Panel.Delete }
    }
}

@Composable
private fun Ticket(m: JournalModel, row: Entry) {
    val (prefix, tint) = when (row.kind) {
        Kind.Transfer -> "↔ " to colors.secondary
        Kind.Expense -> "−" to colors.text
        else -> "+" to colors.positive
    }
    val payment = m.book!!.paidWith(row)
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surface)) {
        Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            if (row.kind == Kind.Transfer) Symbol(R.drawable.ic_arrow_right, tint, 50)
            else MerchantIcon(row.merchant, row.category, 50)
            Column(Modifier.weight(1f)) {
                Label(row.merchant.ifBlank { row.label() }, 21, weight = 700)
                if (row.merchant.isNotBlank()) Label(row.category, 15, colors.faint)
            }
            if (row.pinned) Glyph(R.drawable.ic_pin, 18, colors.warm, "Pinned")
        }
        AmountTitle(prefix + m.label(row.amount), 40, Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp), tint)
        val p = colors
        Canvas(Modifier.fillMaxWidth().height(36.dp)) {
            val edge = 18.dp.toPx()
            val notch = 9.dp.toPx()
            drawCircle(p.paper, notch, Offset(0f, center.y))
            drawCircle(p.paper, notch, Offset(size.width, center.y))
            drawLine(p.outline, Offset(edge, center.y), Offset(size.width - edge, center.y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
        }
        Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)) {
            TicketLine(R.drawable.ic_calendar_days, LocalDate.parse(row.day).print("EEEE, d MMMM yyyy"))
            TicketLine(row.choice().icon(), payment)
            if (row.note.isNotBlank()) TicketLine(R.drawable.ic_pencil, row.note)
        }
    }
}

@Composable
private fun TicketLine(icon: Int, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(icon, 19, colors.faint)
        Label(value, 15, colors.text)
    }
}

@Composable
private fun RefundOptions(m: JournalModel, row: Entry, refunds: List<Entry>) {
    val remaining = row.amount - refunds.sumOf(Entry::amount)
    CardGroup {
        if (remaining > 0) {
            Option(R.drawable.ic_undo2, "Record a refund", "Up to " + m.label(remaining), tint = colors.positive) {
                m.start(row, refund = true)
            }
            Option(R.drawable.ic_calendar_days, "Waiting for a refund", "Track in Routines", row.waiting, colors.secondary) {
                m.update(row.copy(waiting = !row.waiting))
            }
        } else Label("Fully refunded", 16, colors.positive, 700, Modifier.padding(vertical = 12.dp))
        refunds.forEach { refund ->
            HorizontalDivider(color = colors.rule)
            Option(R.drawable.ic_receipt_text, "Refund · " + m.label(refund.amount),
                LocalDate.parse(refund.day).print("d MMMM yyyy"), tint = colors.positive) { m.follow(refund) }
        }
    }
}

@Composable
private fun Reflection(m: JournalModel, row: Entry) {
    var expanded by rememberSaveable(row.id) { mutableStateOf(false) }
    Option(R.drawable.ic_feather, "Was it worth it?", row.reflection, tint = colors.rose) { expanded = !expanded }
    if (!expanded) return
    val answers = listOf("Worth it", "Unsure", "Skip next time")
    Segments(answers, answers.indexOf(row.reflection)) {
        m.update(row.copy(reflection = if (answers[it] == row.reflection) "" else answers[it]))
        expanded = false
    }
}
