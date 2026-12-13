package dev.gaurav.cointrack

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

fun Payment.icon() = when (method) {
    "Card" -> R.drawable.ic_credit_card
    "UPI" -> R.drawable.ic_smartphone
    "Bank" -> R.drawable.ic_landmark
    else -> R.drawable.ic_banknote
}

@Composable fun QuickPick(m: JournalModel, d: Draft) {
    val book = m.book!!
    val selected = d.row.choice()
    val choices = remember(book) { book.quickChoices() }
    val others = choices.filter { it != selected && (it.sourceId == null || it.sourceId != d.row.destination) }
    val other = d.alternateMethod?.let { Payment(d.alternateId,it) }
        ?.takeIf { book.usable(it) && it != selected && (it.sourceId == null || it.sourceId != d.row.destination) }
        ?: others.firstOrNull { it.sourceId == null || it.sourceId != selected.sourceId }
        ?: others.firstOrNull()
    val why = d.reason.ifBlank {
        when {
            d.shared -> "Check receipt"
            d.row.kind == Kind.Transfer -> "Excluded from spend"
            book.source(selected.sourceId)?.pinned == true -> "Pinned"
            book.sources.isEmpty() -> "Add bank or card"
            else -> "All methods"
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) 32.dp else 48.dp)
        .clickable(onClickLabel = "Choose payment method") {
            if (book.sources.isEmpty()) { m.addingDestination = false; m.editAccount() }
            else m.panel = Panel.Payment
        }, verticalAlignment = Alignment.CenterVertically) {
        Label(if (d.row.kind == Kind.Income) "Received via" else "Paid with",14,colors.faint,600,Modifier.weight(1f))
        Label(why,13,colors.accent,600,lines=1)
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        listOfNotNull(selected,other).forEach { value ->
            val active = value == selected
            val source = book.source(value.sourceId)
            val shape = RoundedCornerShape(17.dp)
            val fill by animateColorAsState(if (active) colors.soft else colors.surface,
                tween(if (m.prefs.reduced) 0 else 175),label="Account")
            Row(Modifier.weight(1f).fillMaxHeight().heightIn(min=58.dp).clip(shape).background(fill)
                .border(if (active) 1.6.dp else 1.dp, if (active) colors.accent else colors.rule, shape)
                .semantics { this.selected = active }
                .clickable(role = Role.Button, onClickLabel = if (active) "All methods" else "Use this method") {
                    if (active) m.panel = Panel.Payment else m.choose(value)
                }.padding(horizontal = 10.dp,vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),verticalAlignment = Alignment.CenterVertically) {
                if (source == null) Glyph(value.icon(),19,if (active) colors.accent else colors.faint)
                Column(Modifier.weight(1f)) {
                    Label(book.account(value),15,if (active) colors.accent else colors.text,700,lines=2)
                    if (source != null) Label(value.method,12,colors.faint,600)
                }
                if (active) Glyph(R.drawable.ic_circle_check,16,colors.accent)
            }
        }
        RoundIcon(R.drawable.ic_circle_ellipsis,"All payment methods",Modifier.background(colors.surface,RoundedCornerShape(16.dp))) {
            m.panel = Panel.Payment
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable fun PaymentSheet(m: JournalModel, d: Draft) {
    val book = m.book!!
    val destination = m.panel == Panel.Destination
    val sources = book.sources.filterNot { it.archived || it.id == (if (destination) d.row.sourceId else d.row.destination) }
    Sheet(m,if (destination) "Transfer to" else "Paid with") {
        if (sources.isNotEmpty()) {
            CardGroup {
                sources.forEach { s ->
                    val methods = if (destination) listOf(s.preferred) else s.type.methods
                    methods.forEach { method ->
                        val value = s.choice(method)
                        val active = if (destination) d.row.destination == s.id else value == d.row.choice()
                        Option(if (active) R.drawable.ic_circle_check else value.icon(),s.name,
                            if (destination) s.type.title else method + if (s.pinned) " · Pinned" else "") {
                            if (destination) m.draft = d.copy(row = d.row.copy(destination=s.id, category=if(s.type == SourceType.Bank) "Transfer" else "Card payment"))
                            else m.choose(value)
                            m.back()
                        }
                    }
                }
            }
        }
        Action("Add bank or card",R.drawable.ic_plus,false) { m.addingDestination = destination; m.accountId = null; m.panel = Panel.Account }
        if (!destination) {
            Label("Without an account",14,colors.faint)
            CardGroup {
                payments.forEach { method ->
                    val value = Payment(null,method)
                    Option(value.icon(),method) { m.choose(value); m.back() }
                }
            }
        } else Option(R.drawable.ic_banknote,"Other destination") {
            m.draft = d.copy(row = d.row.copy(destination=null,category="Transfer")); m.back()
        }
    }
}

@Composable fun AccountEditor(m: JournalModel) {
    val book = m.book!!
    val old = book.source(m.accountId)
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(old?.type ?: SourceType.Bank) }
    var method by rememberSaveable { mutableStateOf(old?.preferred ?: type.methods.first()) }
    var pin by rememberSaveable { mutableStateOf(old?.pinned == true) }
    var close by rememberSaveable { mutableStateOf(old?.closing?.takeIf { it > 0 }?.toString().orEmpty()) }
    var due by rememberSaveable { mutableStateOf(old?.due?.takeIf { it > 0 }?.toString().orEmpty()) }
    val trimmed = name.trim()
    val card = type != SourceType.Bank
    val dateOk = !card || (close.isBlank() && due.isBlank()) ||
        (close.toIntOrNull() in 1..31 && due.toIntOrNull() in 1..31 && close.toIntOrNull() != due.toIntOrNull())
    val duplicate = book.sources.any { it.id != old?.id && it.name.equals(trimmed,true) } ||
        (payments + "No account").any { it.equals(trimmed,true) }
    val sensitive = trimmed.filter { it.isDigit() }.length > 6
    fun persist(value: Source) {
        m.change({
            if (m.draft != null) {
                if (m.draft!!.row.kind == Kind.Transfer && m.addingDestination) {
                    val d = m.draft!!
                    m.draft = d.copy(row=d.row.copy(destination=value.id,category=if (card) "Card payment" else "Transfer"))
                } else m.choose(value.choice())
            } else m.tell(if (value.archived) "Archived · History kept" else "Wallet updated")
            m.panel = null
        }) {
            save(value)
            if (old != null && old.name != value.name && book.prefs.savedGroup == 3 && book.prefs.savedReport == old.name) {
                save(book.prefs.copy(savedReport=value.name))
            }
        }
    }
    Sheet(m, if (old == null) "Add bank or card" else "Account details") {
        if (old == null) Segments(listOf("UPI bank","Credit card","RuPay"),type.ordinal) {
            type = SourceType.entries[it]; method = type.methods.first()
        } else Label(type.title,15,colors.faint)
        Input("Nickname",name,32) { name = it }
        Label(when {
            duplicate -> "Choose another name, including for archived accounts."
            sensitive -> "Use a nickname without the account or card number."
            type == SourceType.RuPay -> "Use the same card for UPI and card purchases. Choose its usual method below."
            else -> "A name like HDFC Salary is enough. Keep your account and card numbers private."
        },14,if (duplicate || sensitive) colors.alert else colors.faint)
        if (type.methods.size > 1) Segments(type.methods,type.methods.indexOf(method)) { method = type.methods[it] }
        Option(R.drawable.ic_pin,"Pin in Quick pick","Show this account first",pin) { pin = !pin }
        if (card) {
            HorizontalDivider(color=colors.rule)
            Label("Billing cycle · optional",16,weight=600)
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Input("Statement day",close,2,true) { close = it.filter(Char::isDigit) } }
                Box(Modifier.weight(1f)) { Input("Due day",due,2,true) { due = it.filter(Char::isDigit) } }
            }
            Label("Enter two different days from 1 to 31. Short months use their last day.",14,
                if (dateOk) colors.faint else colors.alert)
        }
        Action(if (old != null) "Save changes" else if (m.draft != null) "Add and use" else "Add to wallet",
            enabled = !m.busy && !sensitive && trimmed.isNotBlank() && !duplicate && dateOk) {
            persist((old ?: Source(name=trimmed,type=type)).copy(name=trimmed,preferred=method,pinned=pin,
                closing=if(card) close.toIntOrNull() ?: 0 else 0,due=if(card) due.toIntOrNull() ?: 0 else 0))
        }
        if (old != null) Action(if(old.archived) "Bring back to wallet" else "Archive account", R.drawable.ic_folder_open,false) {
            persist(old.copy(archived=!old.archived))
        }
    }
}
