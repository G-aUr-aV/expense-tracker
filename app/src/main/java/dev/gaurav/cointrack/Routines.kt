package dev.gaurav.cointrack

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable fun TodayTools(m: JournalModel) {
    val book = m.book!!
    val due = remember(book,m.today) { book.dueSoon(m.today) }
    Row(Modifier.heightIn(min=48.dp).clickable { m.openWallet(Screen.Plans) },
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Glyph(R.drawable.ic_repeat2,17,colors.accent)
        Label(if(due>0) "Routines · $due due" else "Routines",14,colors.accent,600)
    }
}

@Composable fun Plans(m: JournalModel) {
    val book = m.book!!
    val waiting = remember(book) { book.pendingRefunds() }
    val renewals = remember(book) { book.routines.filter { it.firstDue != null }.sortedBy { it.nextDue(book.entries) } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=21.dp),contentPadding=PaddingValues(vertical=16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Top("Routines") { m.back() }
            Label("Fill in your usual details with a tap. Review each purchase before saving.",15,colors.faint)
            Spacer(Modifier.height(16.dp))
            Action("New routine",R.drawable.ic_plus) { m.routineSeed = null; m.panel = Panel.Routine }
        }
        val presets = book.routines.filter { it.firstDue == null }
        if (presets.isNotEmpty()) item { Heading("Favourites",24) }
        items(presets,key={it.id}) { r -> RoutineRow(m,r) }
        item { Heading("Upcoming",26) }
        val cards = book.sources.filter { it.closing > 0 && !it.archived }
        if (cards.isEmpty() && renewals.isEmpty()) item {
            Label("Give a card a billing cycle or set a routine to repeat to see your next payments.",15,colors.faint)
        }
        items(cards) { s -> BillRow(m,s) }
        items(renewals,key={it.id}) { r -> RoutineRow(m,r) }
        item {
            CardGroup {
                ReminderOption(m)
                HorizontalDivider(color=colors.rule)
                Option(R.drawable.ic_zap,"Learn from purchases","Suggest a merchant’s category and usual payment on this device",m.prefs.learn) {
                    m.settings(m.prefs.copy(learn=!m.prefs.learn))
                }
            }
        }
        item {
            Heading("Waiting for refunds",24)
            if (waiting.isEmpty()) Label("Mark a purchase as awaiting a refund to track it here.",15,colors.faint)
        }
        items(waiting,key={it.id}) { e -> Purchase(m,e,"Up to " + m.label(book.available(e)) + " remaining") }
    }
}

@Composable private fun RoutineRow(m: JournalModel, r: Routine) {
    val context = LocalContext.current
    val day = r.nextDue(m.entries)
    val source = Payment(r.sourceId,r.method)
    val account = if (m.book!!.usable(source)) m.book!!.paidWith(source) else "Choose another account"
    val manager = context.getSystemService(ShortcutManager::class.java)
    CardGroup {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Badge(r.category)
            Column(Modifier.weight(1f).clickable { m.useRoutine(r) }.padding(vertical=10.dp)) {
                Label(r.title(),17,weight=700)
                Label(account,14,colors.faint)
                Label(listOfNotNull(r.amount?.let(m::label) ?: "Any amount",if (r.rule) "Merchant rule" else null).joinToString(" · "),14,colors.faint)
                if (day != null) Label(r.frequency.name + " · " + day.print("d MMM yyyy"),14,
                    if (day < m.today) colors.alert else colors.accent,600)
            }
            RoundIcon(R.drawable.ic_pencil,"Edit "+r.title()) { m.routineSeed = r; m.panel = Panel.Routine }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Action(if (day == null) "Use routine" else "Log payment", R.drawable.ic_zap,false) { m.useRoutine(r) } }
            if (manager?.isRequestPinShortcutSupported == true) RoundIcon(R.drawable.ic_pin,"Pin "+r.title()+" to home screen") {
                val success = runCatching {
                    val shortcut = ShortcutInfo.Builder(context,"routine-"+r.id).setShortLabel(r.title().take(28))
                        .setIcon(Icon.createWithResource(context,R.mipmap.ic_launcher))
                        .setIntent(Intent(context,MainActivity::class.java).setAction(ROUTINE).putExtra("routine",r.id)).build()
                    manager.requestPinShortcut(shortcut,null)
                }.getOrDefault(false)
                if (!success) m.tell("This launcher couldn’t pin the routine.")
            }
        }
    }
}

@Composable fun RoutineEditor(m: JournalModel) {
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val book = m.book!!
    val seed = m.routineSeed
    val old = book.routines.find { it.id == seed?.id }
    var name by rememberSaveable { mutableStateOf(seed?.merchant.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(seed?.category ?: expenses.first()) }
    var raw by rememberSaveable { mutableStateOf(seed?.amount?.let { number(it,m.code) }.orEmpty()) }
    var sourceId by rememberSaveable { mutableStateOf(if(seed == null) book.quickChoices().first().sourceId else seed.sourceId) }
    var method by rememberSaveable { mutableStateOf(seed?.method ?: book.quickChoices().first().method) }
    var rule by rememberSaveable { mutableStateOf(seed?.rule ?: false) }
    var frequency by rememberSaveable { mutableStateOf(seed?.frequency ?: Frequency.Once) }
    var date by rememberSaveable { mutableStateOf((seed?.nextDue(m.entries) ?: m.today).toString()) }
    var pick by rememberSaveable { mutableStateOf("") }
    val whenDue = LocalDate.parse(date)
    val recurring = frequency != Frequency.Once
    val selected = Payment(sourceId,method)
    val valid = book.usable(selected)
    val duplicate = rule && book.routines.any { it.rule && it.id != old?.id && it.merchant.equals(name.trim(),true) }
    val amount = parseAmount(raw,m.code)
    val ok = !duplicate && valid && (!rule || name.isNotBlank()) && (amount != null || (raw.isBlank() && !recurring))
    Sheet(m,if (old == null) "New routine" else "Edit routine") {
        if (pick.isNotEmpty()) {
            Action("Back to details",R.drawable.ic_chevron_left,false) { pick="" }
            if (pick == "category") book.prefs.categories().forEach { value ->
                Option(R.drawable.ic_tags,value) { category=value; pick="" }
            } else {
                val options = book.sources.filterNot { it.archived }.flatMap { s -> if (s.type==SourceType.RuPay) s.type.methods.map(s::choice) else listOf(s.choice()) } +
                    payments.map { Payment(null,it) }
                options.forEach { p ->
                    Option(p.icon(),book.paidWith(p)) { sourceId=p.sourceId; method=p.method; pick="" }
                }
            }
            return@Sheet
        }
        Input("Merchant · optional",name) { name=it }
        CardGroup {
            Option(R.drawable.ic_tags,category) { pick="category" }
            Option(selected.icon(),if (valid) book.paidWith(selected) else "Choose a payment method") { pick="method" }
        }
        Input(if(recurring) "Payment amount" else "Amount · blank for variable prices",raw,12,true) { raw=it }
        Label("Repeat",15,colors.faint)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Frequency.entries.forEach { f -> Pill(if(f == Frequency.Once) "Never" else f.name,frequency==f) { frequency=f } }
        }
        if (recurring) {
            Option(R.drawable.ic_calendar_days,"Next payment",whenDue.print("d MMM yyyy")) {
                pickingDate = true
            }
            if (pickingDate) ChooseDate(whenDue, dismiss = { pickingDate = false }) { date = it.toString() }
            Label("Log each renewal yourself. Saving it advances the next date.",14,colors.faint)
        }
        if (name.isNotBlank()) Option(R.drawable.ic_zap,"Always use these details","Apply this category and method when you choose this merchant",rule) { rule=!rule }
        if (duplicate) Label("This merchant already has a rule. Edit its routine instead.",14,colors.alert)
        Action("Save routine",enabled=ok && !m.busy) {
            val changed = old?.frequency != frequency || old.nextDue(m.entries)?.toString() != date
            val first = if (!recurring) null else if (changed) date else old.firstDue
            val value = Routine(merchant=name.trim(),category=category,sourceId=sourceId,method=method,
                amount=amount,rule=rule && name.isNotBlank(),frequency=frequency,firstDue=first)
            val result = if (old == null) value else value.copy(id=old.id)
            m.change({ m.panel=null; m.tell("Routine saved") }) {
                if (changed && old != null) detachRoutine(old.id)
                save(result)
            }
        }
        if (old != null) Action("Remove routine",R.drawable.ic_trash2,false) {
            m.change({ m.panel=null; m.tell("Routine removed") { save(old) } }) { remove(old) }
        }
    }
}
