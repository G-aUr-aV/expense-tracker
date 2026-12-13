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
                            .clickable { m.draft = d.copy(row = d.row.copy(category = value), manualCategory = true); m.back() }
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
        Panel.Payment, Panel.Destination -> if (d != null) PaymentSheet(m,d)
        Panel.Account -> AccountEditor(m)
        Panel.Routine -> RoutineEditor(m)
        Panel.Type -> if (d != null) Sheet(m,"Entry type") {
            listOf(Kind.Expense,Kind.Income,Kind.Transfer).forEach { kind ->
                val category = when (kind) {
                    Kind.Transfer -> "Transfer"
                    Kind.Income -> incomes.first()
                    else -> expenses.first()
                }
                Option(when(kind) {
                    Kind.Transfer -> R.drawable.ic_repeat2
                    Kind.Income -> R.drawable.ic_coins
                    else -> R.drawable.ic_receipt_text
                },kind.name,if (kind == Kind.Transfer) "Move money or pay a credit card bill" else "") {
                    if (d.row.kind != kind) m.draft = d.copy(row=d.row.copy(kind=kind,category=category,
                        destination=null,pinned=false,routineId=null),manualCategory=false,reason="")
                    if (kind == Kind.Transfer) m.panel = Panel.Destination else m.back()
                }
            }
        }
        Panel.Duplicate -> if (d != null) Sheet(m,"Already recorded?") {
            val candidate = d.row.copy(amount = parseAmount(d.raw,m.code) ?: 0)
            m.entries.firstOrNull { it.matchesReceipt(candidate) }?.let {
                Label("A similar purchase is already in your ledger.",15,colors.faint)
                CardGroup {
                    Label(it.label() + " · " + m.label(it.amount),18,weight=600)
                    Label(it.day + " · " + m.book!!.paidWith(it),14,colors.faint)
                }
            }
            Action("Keep existing purchase") { m.back(); m.draft = null }
            Action("Save another purchase",R.drawable.ic_plus,false,!m.busy) { m.commit(confirmed=true) }
        }
        Panel.Details -> if (d != null) Sheet(m, "Add details") {
            var merchant by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.merchant) }
            var note by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.note) }
            var pin by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.pinned) }
            fun use(name: String) {
                m.draft = d.copy(row = d.row.copy(note = note, pinned = pin))
                m.merchant(name)
                m.back()
            }
            if (d.row.kind == Kind.Expense && !d.editing && !d.shared && d.row.occurrence == null) {
                val routines = m.book!!.routines.filter { it.frequency == Frequency.Once }
                if (routines.isNotEmpty()) {
                    Label("Routines",14,colors.faint)
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        routines.forEach { r -> Pill(r.title(),false) {
                            m.draft = d.copy(row = d.row.copy(note=note,pinned=pin))
                            m.useRoutine(r)
                        } }
                    }
                }
            }
            Input("Merchant or source", merchant) { merchant = it }
            val names = remember(m.entries,merchant) {
                m.entries.asSequence().filter { it.kind == d.row.kind }.map { it.merchant }
                    .filter { it.isNotBlank() && (merchant == d.row.merchant || it.contains(merchant,true)) && it != merchant }.distinctBy { it.lowercase() }.take(8).toList()
            }
            if (names.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                names.forEach { name -> Pill(name,false) { use(name) } }
            }
            Input("Note", note, 300) { note = it }
            if (d.row.kind == Kind.Expense) Option(R.drawable.ic_pin,"Pin this purchase","Repeat it from Today", pin) { pin = !pin }
            Action("Use details") { use(merchant) }
        }
        Panel.NewCategory -> Sheet(m, "New category") {
            val name = m.newName.trim()
            Input("Name", m.newName, 24) { m.newName = it.replace("|","") }
            val duplicate = (m.prefs.categories() + incomes).any { it.equals(name,true) }
            if (duplicate) Label("This category already exists.", 14, colors.alert)
            Action("Create category",enabled = name.isNotEmpty() && !duplicate && m.prefs.custom.length < 4070 && !m.busy) {
                m.settings(m.prefs.copy(custom = listOf(m.prefs.custom,name).filter { it.isNotEmpty() }.joinToString("|"))) {
                    if (d != null) m.draft = d.copy(row = d.row.copy(category = name), manualCategory = true)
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
        Label((when (row.kind) { Kind.Expense -> "−"; Kind.Transfer -> "↔ "; else -> "+" }) + m.label(row.amount), 42, weight = 600)
        Label(java.time.LocalDate.parse(row.day).print("EEEE, d MMMM yyyy") + " · " + m.book!!.paidWith(row), 15,colors.faint)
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
                if (remaining > 0) Option(R.drawable.ic_calendar_days,"Waiting for a refund","Track in Routines",row.waiting) {
                    m.update(row.copy(waiting=!row.waiting))
                }
                Option(R.drawable.ic_zap,"Make a routine","Add a shortcut, rule or subscription") {
                    m.routineSeed = Routine(merchant=row.merchant,category=row.category,sourceId=row.sourceId,
                        method=row.payment,amount=row.amount)
                    m.panel=Panel.Routine
                }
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
