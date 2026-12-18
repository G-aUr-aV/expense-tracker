package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@Composable fun AccountEditor(m: JournalModel) {
    val book=m.book!!
    val old=book.source(m.accountId)
    var section by rememberSaveable { mutableIntStateOf(old?.type?.section ?: m.addingSection) }
    var picking by rememberSaveable { mutableStateOf(old==null) }
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var key by rememberSaveable { mutableStateOf(old?.productDetails()?.key) }
    var digits by rememberSaveable { mutableStateOf(old?.lastFour.orEmpty()) }
    var pin by rememberSaveable { mutableStateOf(old?.pinned==true) }
    var close by rememberSaveable { mutableStateOf(old?.closing?.takeIf { it>0 }?.toString().orEmpty()) }
    var due by rememberSaveable { mutableStateOf(old?.due?.takeIf { it>0 }?.toString().orEmpty()) }
    var billing by rememberSaveable { mutableStateOf(close.isNotBlank()) }
    var method by rememberSaveable { mutableStateOf(old?.preferred ?: "Card") }
    val options = if (section == 1) creditCards else banks
    val product = options.find { it.key==key }
    val type = old?.type ?: when(section) {
        0 -> SourceType.Bank
        1 -> if(product?.dual==true) SourceType.RuPay else SourceType.Card
        else -> SourceType.Debit
    }
    val trimmed=name.trim()
    val billingOn=type.isCredit && billing
    val datesValid=!billingOn || (close.toIntOrNull() in 1..31 && due.toIntOrNull() in 1..31 && close.toIntOrNull()!=due.toIntOrNull())
    val duplicate=book.sources.any { it.id!=old?.id && it.name.equals(trimmed,true) } ||
        (payments+"No account").any { it.equals(trimmed,true) }
    val sensitive=trimmed.count(Char::isDigit)>6
    val valid=trimmed.isNotBlank() && !duplicate && !sensitive && datesValid && digits.length in listOf(0,4)
    fun persist(value: Source) {
        m.change({
            if (m.draft!=null) {
                if(m.draft!!.row.kind==Kind.Transfer && m.addingDestination) {
                    val draft=m.draft!!
                    m.draft=draft.copy(row=draft.row.copy(destination=value.id,category=if(value.type.isCredit) "Card payment" else "Transfer"))
                } else m.choose(value.choice())
            } else {
                m.walletSection=section
                m.tell(if(value.archived) "Archived · History kept" else "Wallet updated")
            }
            m.panel=null
        }) {
            save(value)
            if(old!=null && old.name!=value.name && book.prefs.savedGroup == ReportGroup.Accounts.id && book.prefs.savedReport==old.name)
                save(book.prefs.copy(savedReport=value.name))
        }
    }
    fun select(p: Product?) {
        key=p?.key
        if (old==null) {
            name=p?.short?.let { if(section==2) "$it debit" else it }.orEmpty()
            method="Card"
        }
        picking=false
    }
    Sheet(m,if(picking) "Add bank or card" else old?.let { "Account details" } ?: type.title) {
        if(picking) {
            if(old==null) Segments(walletTabs,section) { section=it;key=null;digits="";billing=false }
            val list = if(old==null) options else options.filter { !type.isCredit || it.dual==(type==SourceType.RuPay) }
            if(old!=null) Action("Keep current design",R.drawable.ic_chevron_left,false) { picking=false }
            Option(R.drawable.ic_pencil,if(section==0) "Other bank" else "Other card","Enter a nickname") { select(null) }
            list.forEach { p ->
                Row(Modifier.fillMaxWidth().heightIn(min=64.dp).clip(RoundedCornerShape(12.dp))
                    .clickable { select(p) }.padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    SourceIcon(p,section!=0,64)
                    Column(Modifier.weight(1f)) {
                        Label(p.title,15,weight=600)
                        if(p.network.isNotBlank()) Label(p.network,14,colors.faint)
                    }
                    Glyph(R.drawable.ic_chevron_right,17,colors.faint)
                }
            }
            return@Sheet
        }
        Row(Modifier.fillMaxWidth().heightIn(min=60.dp).clickable(onClickLabel="Change design") {picking=true},
            horizontalArrangement=Arrangement.spacedBy(13.dp),verticalAlignment=Alignment.CenterVertically) {
            SourceIcon(product,section!=0,if(section==1) 106 else 68)
            Column(Modifier.weight(1f)) {
                Label(product?.title ?: type.title,16,weight=700)
                if(!product?.network.isNullOrEmpty()) Label(product.network,14,colors.faint)
                Label("Change design",14,colors.accent,600)
            }
        }
        Input("Nickname",name,32) { name=it }
        if(duplicate) Label("Choose a different nickname, including from archived accounts.",14,colors.alert)
        if(sensitive) Label("Keep full account and card numbers out of nicknames.",14,colors.alert)
        if(section!=0) {
            Input("Last 4 digits · optional",digits,4,numeric=true) { digits=it.filter { c -> c in '0'..'9' } }
            if(digits.length in 1..3) Label("Enter exactly four digits or leave blank.",14,colors.alert)
        }
        if(type==SourceType.RuPay) {
            Label("Usual payment method",14,colors.faint)
            Segments(type.methods,type.methods.indexOf(method)) { method=type.methods[it] }
        }
        CardGroup {
            Option(R.drawable.ic_pin,"Pin to top",checked=pin) { pin=!pin }
            if(type.isCredit) Option(R.drawable.ic_calendar_days,"Billing cycle",checked=billing) { billing=!billing }
        }
        if(billingOn) {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Input("Statement day",close,2,true) {close=it.filter(Char::isDigit)} }
                Box(Modifier.weight(1f)) { Input("Due day",due,2,true) {due=it.filter(Char::isDigit)} }
            }
            if(!datesValid) Label("Enter two different days from 1 to 31.",14,colors.alert)
        }
        Action(if(old!=null) "Save changes" else if(m.draft!=null) "Add and use" else "Add to wallet",
            enabled=valid && !m.busy) {
            persist((old ?: Source(name=trimmed,type=type)).copy(name=trimmed,product=product?.key,
                lastFour=digits.takeIf { it.isNotEmpty() },preferred=if(type==SourceType.RuPay) method else type.methods.first(),
                pinned=pin,closing=if(billingOn) close.toInt() else 0,due=if(billingOn) due.toInt() else 0))
        }
        if(old!=null) Action(if(old.archived) "Bring back to wallet" else "Archive account",R.drawable.ic_folder_open,false) {
            persist(old.copy(archived=!old.archived))
        }
    }
}
