package dev.gaurav.cointrack

import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

@Composable fun TodayTools(m: JournalModel) {
    val book = m.book!!
    val due = remember(book,m.today) { book.dueSoon(m.today) }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=22.dp,vertical=8.dp),
        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        ToolChip(R.drawable.ic_wallet_minimal,"Wallet") { m.openWallet() }
        ToolChip(R.drawable.ic_repeat2,if (due > 0) "Routines · $due due" else "Routines") { m.openWallet(Screen.Plans) }
        book.routines.filter { it.frequency == Frequency.Once }.forEach {
            ToolChip(R.drawable.ic_zap,it.title()) { m.useRoutine(it) }
        }
    }
}

@Composable private fun ToolChip(icon: Int,text: String,action: () -> Unit) {
    Row(Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(17.dp)).background(colors.soft)
        .clickable(onClick=action).padding(horizontal=12.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Glyph(icon,18,colors.accent)
        Label(text,15,colors.accent,600)
    }
}

fun JournalModel.statement(s: Source) {
    statementFrom = screen
    statementId = s.id
    statementMonth = YearMonth.from(s.closedCycle(today).end)
    go(Screen.Statement)
}

@Composable fun WalletScreen(m: JournalModel) {
    val book = m.book!!
    val active = book.sources.filterNot { it.archived }
    val totals = remember(book,m.today) { book.period(YearMonth.from(m.today)).groupBy { it.sourceId }
        .mapValues { (_,rows) -> rows.sumOf { it.spent() } } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=21.dp),contentPadding=PaddingValues(vertical=16.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item {
            Top("Wallet") { m.back() }
            Label(m.today.print("MMMM") + " · Logged spending",15,colors.faint)
        }
        if (active.isEmpty()) item {
            EmptyState(R.drawable.ic_wallet_minimal,"Your first account","Name a bank or credit card once. Pick it in a tap next time.")
        }
        items(active.chunked(2)) { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                pair.forEach { s ->
                    val bank = s.type == SourceType.Bank
                    val tint = if (colors.night) {
                        if (bank) Color(0xff205844) else Color(0xff303d5a)
                    } else if (bank) Color(0xffd1e8c9) else Color(0xffdae4f7)
                    Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(tint,colors.surface)))
                        .clickable(onClickLabel="Add expense with "+s.name) { m.start(); m.choose(s.choice()) }
                        .padding(start=14.dp,end=8.dp,top=4.dp,bottom=14.dp),
                        verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                            Glyph(if (bank) R.drawable.ic_landmark else R.drawable.ic_credit_card,20)
                            Label(s.preferred,13,weight=600,modifier=Modifier.weight(1f))
                            RoundIcon(R.drawable.ic_pencil,"Edit account "+s.name) { m.editAccount(s) }
                        }
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            if (s.pinned) Glyph(R.drawable.ic_pin,15)
                            Label(s.name,17,weight=700,lines=2)
                        }
                        Label(m.label(totals[s.id] ?: 0L),18,weight=600)
                        Spacer(Modifier.weight(1f))
                        Label("+  Add expense",13,colors.accent,600)
                    }
                }
                if (pair.size == 1) {
                    val shape = RoundedCornerShape(22.dp)
                    Column(Modifier.weight(1f).fillMaxHeight().clip(shape).border(1.dp,colors.rule,shape)
                        .clickable { m.editAccount() }.padding(14.dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterVertically)) {
                        Glyph(R.drawable.ic_circle_plus,28,colors.accent)
                        Label("Add bank or card",15,colors.accent,600,center=true)
                    }
                }
            }
        }
        if (active.size % 2 == 0) item { Action("Add bank or card",R.drawable.ic_plus) { m.editAccount() } }
        if (active.any { it.closing > 0 }) item { Heading("Card statements",25) }
        items(active.filter { it.closing > 0 }) { s -> BillRow(m,s) }
        item {
            CardGroup {
                ReminderOption(m)
                HorizontalDivider(color=colors.rule)
                Option(R.drawable.ic_repeat2,"Routines & subscriptions","Shortcuts, rules and pending refunds") { m.openWallet(Screen.Plans) }
            }
        }
        val archived = book.sources.filter { it.archived }
        if (archived.isNotEmpty()) item {
            Heading("Archived",24)
            archived.forEach { s -> Option(R.drawable.ic_folder_open,s.name,"View or bring back") { m.editAccount(s) } }
        }
    }
}

@Composable private fun BillRow(m: JournalModel,s: Source) {
    val cycle = s.closedCycle(m.today)
    val paid = m.book!!.settled(s,cycle)
    val status = if (paid) "Payment logged" else if (cycle.due < m.today) "Check payment" else "Due"
    CardGroup {
        Option(R.drawable.ic_credit_card,s.name,"$status · " + cycle.due.print("d MMM yyyy")) { m.statement(s) }
    }
}

@Composable fun Statement(m: JournalModel) {
    val book = m.book!!
    val s = book.source(m.statementId) ?: return
    val cycle = s.cycle(m.statementMonth)
    val rows = remember(book,cycle,s) { book.cycleRows(s,cycle) }
    val total = rows.sumOf { it.spent() }
    val paid = book.entries.firstOrNull { it.destination == s.id && it.statement == cycle.end.toString() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=21.dp),contentPadding=PaddingValues(vertical=16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            Top(s.name) { m.back() }
            Row(verticalAlignment=Alignment.CenterVertically) {
                RoundIcon(R.drawable.ic_chevron_left,"Earlier cycle") { m.statementMonth = m.statementMonth.minusMonths(1) }
                Label(cycle.start.print("d MMM") + " – " + cycle.end.print("d MMM yyyy"),16,
                    modifier=Modifier.weight(1f),center=true)
                if (cycle.end < m.today) RoundIcon(R.drawable.ic_chevron_right,"Later cycle") {
                    m.statementMonth = m.statementMonth.plusMonths(1)
                } else Spacer(Modifier.size(48.dp))
            }
            CardGroup {
                Label("Logged in this cycle",15,colors.faint)
                Label(m.label(total),34,weight=600)
                Label("Due " + cycle.due.print("d MMM yyyy"),16,colors.accent,600)
                Label("Check your card statement for the actual balance. Fees and unlogged purchases can change it.",14,colors.faint,
                    modifier=Modifier.padding(vertical=10.dp))
            }
        }
        if (paid != null) item {
            Option(R.drawable.ic_circle_check,"Payment logged",m.label(paid.amount) + " · " + paid.day) { m.view(paid) }
        } else if (cycle.end <= m.today) item {
            Action("Record full bill payment",R.drawable.ic_check) {
                val from = book.sources.firstOrNull { it.type == SourceType.Bank && !it.archived }?.choice() ?: Payment(null,"Bank")
                m.draft = Draft(Entry(day=m.today.toString(), amount=0,category="Card payment", payment=from.method,
                    sourceId=from.sourceId,kind=Kind.Transfer,statement=cycle.end.toString(),destination=s.id))
                m.dismiss()
            }
            Label("Enter the amount actually paid. This transfer stays out of spending.",14,colors.faint,modifier=Modifier.padding(top=6.dp))
        }
        item { Heading("Purchases & refunds",24) }
        if (rows.isEmpty()) item { Label("No entries for this cycle.",15,colors.faint) }
        items(rows,key={it.id}) { e -> Purchase(m,e,LocalDate.parse(e.day).print("d MMM") + " · " + e.payment) }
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
    val context = LocalContext.current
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
                val options = book.sources.filterNot { it.archived }.flatMap { s -> s.type.methods.map(s::choice) } +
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
                DatePickerDialog(context,{ _,y,month,d -> date = LocalDate.of(y,month+1,d).toString() },
                    whenDue.year,whenDue.monthValue-1,whenDue.dayOfMonth).show()
            }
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
