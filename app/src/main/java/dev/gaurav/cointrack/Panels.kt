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

@Composable fun Panels(m: JournalModel) {
    val d = m.draft
    val source = m.entries.find { it.id == m.selected }
    when (m.panel) {
        Panel.Category -> if (d != null) Sheet(m, "Category") {
            val income = d.row.kind == Kind.Income
            val categories = if (income) incomes else m.prefs.categories()
            categories.chunked(3).forEach { chunk ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chunk.forEach { value ->
                        val selected = d.row.category == value
                        val shape = RoundedCornerShape(18.dp)
                        Column(Modifier.weight(1f).clip(shape).background(if (selected) colors.soft else colors.surface)
                            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.rule, shape)
                            .clickable { m.draft = d.copy(row = d.row.copy(category = value)); m.back() }
                            .padding(vertical = 13.dp, horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Badge(value)
                            Label(value, 14, weight = 600, center = true)
                        }
                    }
                    repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (!income) Action("New category", R.drawable.ic_plus, false) { m.panel = Panel.NewCategory }
        }
        Panel.Payment -> if (d != null) Sheet(m,"Payment method") {
            val icons = listOf(R.drawable.ic_smartphone,R.drawable.ic_credit_card,R.drawable.ic_banknote,R.drawable.ic_landmark)
            payments.forEachIndexed { i, value ->
                Option(icons[i], value, checked = value == d.row.payment) {
                    m.draft = d.copy(row = d.row.copy(payment = value)); m.back()
                }
            }
        }
        Panel.Details -> if (d != null) Sheet(m, "Add details") {
            var merchant by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.merchant) }
            var note by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.note) }
            var pin by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.pinned) }
            Input("Merchant or source", merchant) { merchant = it }
            Input("Note", note, 300) { note = it }
            if (d.row.kind == Kind.Expense) Option(R.drawable.ic_pin,"Pin this purchase","Repeat it from Today", pin) { pin = !pin }
            Action("Use details") { m.draft = d.copy(row = d.row.copy(merchant = merchant, note = note, pinned = pin)); m.back() }
        }
        Panel.NewCategory -> Sheet(m, "New category") {
            val name = m.newName.trim()
            Input("Name", m.newName, 24) { m.newName = it.replace("|","") }
            val duplicate = (m.prefs.categories() + incomes).any { it.equals(name,true) }
            if (duplicate) Label("This category already exists.", 14, colors.alert)
            Action("Create category",enabled = name.isNotEmpty() && !duplicate && m.prefs.custom.length < 4070 && !m.busy) {
                m.settings(m.prefs.copy(custom = listOf(m.prefs.custom,name).filter { it.isNotEmpty() }.joinToString("|"))) {
                    if (d != null) m.draft = d.copy(row = d.row.copy(category = name))
                    m.newName = ""; m.back()
                }
            }
        }
        Panel.Delete -> if (source != null) Sheet(m, "Delete this entry?") {
            Label(source.label() + " · " + m.label(source.amount) + " · " + source.day)
            Label("You can undo this right after deleting.", 15, colors.faint)
            Action("Delete entry", R.drawable.ic_trash2, enabled = !m.busy) { m.delete(source) }
            Action("Keep entry", R.drawable.ic_x, false) { m.back() }
        }
        else -> Unit
    }
}

@Composable fun Details(m: JournalModel) {
    val row = m.entries.firstOrNull { it.id == m.selected } ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Top(row.kind.name) { m.back() }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Badge(row.category)
            Label(row.category,20,weight = 600)
        }
        Label((if (row.kind == Kind.Expense) "−" else "+") + m.label(row.amount), 42, weight = 600)
        Label(java.time.LocalDate.parse(row.day).print("EEEE, d MMMM yyyy") + " · " + row.payment, 15,colors.faint)
        CardGroup {
            if (row.merchant.isNotBlank() || row.note.isNotBlank()) {
                Label(row.merchant.ifEmpty { "Note" }, weight = 600, modifier = Modifier.padding(top = 6.dp))
                if (row.note.isNotBlank()) Label(row.note, 15, colors.faint)
            }
            Option(R.drawable.ic_pencil, "Edit entry") { m.start(row, edit = true) }
            if (row.kind == Kind.Expense) Option(R.drawable.ic_pin,"Pin for next time", checked = row.pinned) { m.update(row.copy(pinned = !row.pinned)) }
        }
        if (row.kind == Kind.Expense) {
            val answers = listOf("Worth it","Unsure","Skip next time")
            Heading("Was it worth it?",27)
            Segments(answers, answers.indexOf(row.reflection)) {
                m.update(row.copy(reflection = if (answers[it] == row.reflection) "" else answers[it]))
            }
            Action("Repeat expense",R.drawable.ic_repeat2,false) { m.start(row) }
        }
        CardGroup {
            if (row.kind == Kind.Expense) {
                val remaining = m.book!!.available(row)
                if (remaining > 0) Option(R.drawable.ic_undo2,"Record a refund","Up to " + m.label(remaining)) { m.start(row, refund = true) }
                else Label("Fully refunded", 16, colors.accent)
                m.entries.filter { it.parent == row.id }.forEach { refund ->
                    Option(R.drawable.ic_receipt_text,"Refund · " + m.label(refund.amount), refund.day) { m.selected = refund.id }
                }
            }
            m.entries.find { it.id == row.parent }?.let { parent ->
                Option(R.drawable.ic_receipt_text,"Original expense",parent.label() + " · " + m.label(parent.amount)) { m.selected = parent.id }
            }
            Option(R.drawable.ic_trash2,"Delete entry") { m.panel = Panel.Delete }
        }
    }
}
