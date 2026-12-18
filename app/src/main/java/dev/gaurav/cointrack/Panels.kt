package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.*

@Composable fun Panels(m: JournalModel) {
    val d = m.draft
    val source = if (m.panel == Panel.Delete) m.entries.find { it.id == m.selected } else null
    when (m.panel) {
        Panel.Calculator -> if (d!=null) CalculatorSheet(m,d)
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
        Panel.Details -> if(d!=null) MerchantPicker(m,d)
        Panel.Extras -> if(d!=null) Sheet(m,"Details") {
            var note by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.note) }
            var pin by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(d.row.pinned) }
            Input("Note",note,300) { note=it }
            if(d.row.kind==Kind.Expense) Option(R.drawable.ic_pin,"Pin this purchase","Repeat it from Today",pin) { pin=!pin }
            Action("Done") { m.draft=d.copy(row=d.row.copy(note=note,pinned=pin)); m.back() }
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
