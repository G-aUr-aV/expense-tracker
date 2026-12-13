package dev.gaurav.cointrack

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

fun Payment.icon() = when (method) {
    "Card","Debit card" -> R.drawable.ic_credit_card
    "UPI" -> R.drawable.ic_smartphone
    "Bank" -> R.drawable.ic_landmark
    else -> R.drawable.ic_banknote
}

@Composable fun QuickPick(m: JournalModel, d: Draft, tight: Boolean) {
    val book = m.book!!
    val choice = d.row.choice()
    val source = book.source(choice.sourceId)
    Row(Modifier.fillMaxWidth().heightIn(min=if(tight) 52.dp else 68.dp),verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.weight(1f).heightIn(min=if(tight) 48.dp else 56.dp).clip(RoundedCornerShape(14.dp))
            .clickable(role=Role.Button,onClickLabel="Choose payment method") { m.panel=Panel.Payment },
            horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
            AnimatedContent(choice,transitionSpec={
                val ms = if(m.prefs.reduced) 0 else 160
                (fadeIn(tween(ms))+slideInVertically(tween(ms)){it/4}) togetherWith fadeOut(tween(ms))
            },label="Selected payment") { value ->
                val s = book.source(value.sourceId)
                if (s != null) SourceIcon(s.productDetails(),s.type!=SourceType.Bank,48)
                else Box(Modifier.size(44.dp),contentAlignment=Alignment.Center) { Glyph(value.icon(),22,colors.accent) }
            }
            Column(Modifier.weight(1f)) {
                val verb = if (d.row.kind==Kind.Income) "Received via" else "Paid with"
                val digits=source?.lastFour
                val caption=when {
                    digits!=null -> "${choice.method} · •• $digits"
                    source==null || tight -> verb
                    else -> "$verb · ${choice.method}"
                }
                if(!tight || source!=null) Label(caption,13,colors.faint,lines=1)
                Label(source?.name ?: choice.method,16,weight=600,lines=2)
            }
            Glyph(R.drawable.ic_chevron_down,18,colors.faint)
        }
        Spacer(Modifier.width(14.dp))
        if(tight || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f)
            RoundIcon(R.drawable.ic_plus,"Add bank or card",Modifier.background(colors.soft,CircleShape)) { m.editAccount() }
        else AddSourceButton { m.editAccount() }
    }
    if (!tight && d.reason.isNotBlank() && d.reason != "Your choice") {
        Label(d.reason,13,colors.accent,600,Modifier.padding(start=4.dp,bottom=4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PaymentSheet(m: JournalModel, d: Draft) {
    val book = m.book!!
    val destination = m.panel == Panel.Destination
    val selected = if (destination) d.row.destination else d.row.sourceId
    val excluded = if (destination) d.row.sourceId else d.row.destination
    val sources = remember(book,excluded) { book.paymentSources().filterNot { it.id == excluded } }
    var tab by rememberSaveable(destination) { mutableIntStateOf(book.source(selected)?.type?.section ?:
        sources.firstOrNull()?.type?.section ?: 0) }
    var generic by rememberSaveable { mutableStateOf(false) }
    fun pick(value: Payment) {
        if (destination) {
            val credit = book.source(value.sourceId)?.type?.isCredit == true
            m.draft = d.copy(row=d.row.copy(destination=value.sourceId,category=if(credit) "Card payment" else "Transfer"))
        } else m.choose(value)
        m.back()
    }
    ModalBottomSheet(onDismissRequest={m.back()},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        containerColor=colors.surface,contentColor=colors.text,dragHandle=null,
        shape=RoundedCornerShape(topStart=30.dp,topEnd=30.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).padding(bottom=12.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top=10.dp,bottom=6.dp)
                .size(40.dp,4.dp).background(colors.rule,CircleShape))
            Row(Modifier.heightIn(min=72.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Heading(if(destination) "Transfer to" else if(d.row.kind==Kind.Income) "Received via" else "Paid with",25)
                    val amount = parseAmount(d.raw,m.code)?.let(m::label)
                    Label(listOfNotNull(d.row.merchant.ifBlank { d.row.category },amount).joinToString("  ·  "),14,colors.faint,lines=1)
                }
                AddSourceButton { m.editAccount(section=tab,destination=destination) }
                RoundIcon(R.drawable.ic_x,"Close") { m.back() }
            }
            Spacer(Modifier.height(10.dp))
            Segments(walletTabs,tab) { tab=it;generic=false }
            Spacer(Modifier.height(8.dp))
            key(tab,generic) {
                val scroll=rememberScrollState()
                Column(Modifier.fillMaxWidth().weight(1f,fill=false).heightIn(max=396.dp).verticalScroll(scroll)) choices@{
                    if(generic) {
                        payments.filterNot { it=="Cash" }.forEach { method ->
                            val value=Payment(null,method)
                            Option(value.icon(),if(method=="Card") "Credit card" else method,"Without a saved account") { pick(value) }
                        }
                        return@choices
                    }
                    val items = sources.filter { it.type.section == tab }
                    if(items.isEmpty()) Option(R.drawable.ic_circle_plus,listOf("Add UPI bank","Add credit card","Add debit card")[tab]) {
                        m.editAccount(section=tab,destination=destination)
                    }
                    items.forEach { s ->
                        val active = selected == s.id
                        val dual = !destination && s.type == SourceType.RuPay
                        val method = if(active && dual) d.row.payment else s.choice().method
                        Row(Modifier.fillMaxWidth().heightIn(min=66.dp).semantics { this.selected=active }
                            .clickable(role=Role.Button) { pick(s.choice(method)) }.padding(vertical=7.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Box {
                                SourceIcon(s.productDetails(),s.type!=SourceType.Bank)
                                if(active) Box(Modifier.align(Alignment.BottomEnd).offset(3.dp,4.dp)
                                    .background(colors.accent,CircleShape).border(2.dp,colors.surface,CircleShape).padding(4.dp)) {
                                    Glyph(R.drawable.ic_check,12,colors.on,"Selected")
                                }
                            }
                            Label(s.name,16,weight=600,modifier=Modifier.weight(1f),lines=2)
                            s.lastFour?.let { Label("•• $it",14,colors.faint) }
                        }
                        if(dual) Row(Modifier.padding(start=60.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            s.type.methods.forEach { route ->
                                Pill(route,active && route==method) { pick(s.choice(route)) }
                            }
                        }
                    }
                }
                if(scroll.maxValue>0 && scroll.maxValue<Int.MAX_VALUE) Box(Modifier.fillMaxWidth().height(16.dp),contentAlignment=Alignment.Center) {
                    if(scroll.canScrollForward) Glyph(R.drawable.ic_chevron_down,16,colors.faint,"Scroll for more")
                }
            }
            HorizontalDivider(color=colors.rule)
            if(destination) Option(R.drawable.ic_banknote,"Other destination") { pick(Payment(null,"Bank")) }
            else Row(verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min=58.dp).clickable { pick(Payment(null,"Cash")) },
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Glyph(R.drawable.ic_banknote,22,colors.faint)
                    Label("Cash",16,weight=600)
                    if(d.row.payment=="Cash") Glyph(R.drawable.ic_check,18,colors.accent)
                }
                TextButton(onClick={generic=!generic}) {
                    Label(if(generic) "Back to wallet" else "Other methods",14,colors.accent,600)
                }
            }
        }
    }
}
