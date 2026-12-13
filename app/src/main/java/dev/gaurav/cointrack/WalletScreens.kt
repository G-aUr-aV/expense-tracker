package dev.gaurav.cointrack

import android.app.DatePickerDialog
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
import java.time.YearMonth

@Composable fun TodayTools(m: JournalModel) {
    val book = m.book!!
    val due = remember(book,m.today) { book.dueSoon(m.today) }
    Row(Modifier.heightIn(min=48.dp).clickable { m.openWallet(Screen.Plans) },
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Glyph(R.drawable.ic_repeat2,17,colors.accent)
        Label(if(due>0) "Routines · $due due" else "Routines",14,colors.accent,600)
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
    val tab=m.walletSection
    val active=remember(book,tab) { book.paymentSources().filter { it.type.section==tab } }
    val month=YearMonth.from(m.today)
    val totals=remember(book,month) {
        book.period(month).groupBy { it.sourceId }.mapValues { (_,rows) -> rows.sumOf { it.spent() } }
    }
    val archived=book.sources.filter { it.archived && it.type.section==tab }
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
            Heading("Wallet",29,Modifier.weight(1f))
            AddSourceButton("Add account") { m.editAccount(section=tab) }
        }
        Segments(walletTabs,tab) { m.walletSection=it }
        key(tab) {
            LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=12.dp)) {
                if(active.isEmpty()) item {
                    val label=listOf("UPI bank","credit card","debit card")[tab]
                    EmptyState(if(tab==0) R.drawable.ic_landmark else R.drawable.ic_credit_card,
                        "No "+listOf("banks","credit cards","debit cards")[tab]+" yet",
                        "Add a $label to see spending here and use it when recording purchases.")
                } else item {
                    Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                        Label(m.today.print("MMMM")+" spending",15,colors.faint,modifier=Modifier.weight(1f))
                        Label(m.label(active.sumOf { totals[it.id] ?: 0L }),20,weight=700)
                    }
                    HorizontalDivider(color=colors.rule)
                }
                items(active,key={it.id}) { source ->
                    Row(Modifier.fillMaxWidth().heightIn(min=78.dp),verticalAlignment=Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).heightIn(min=68.dp).clickable(onClickLabel="Add expense with "+source.displayName()) {
                            m.start(); m.choose(source.choice())
                        },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            SourceIcon(source.productDetails(),tab!=0,60)
                            Column(Modifier.weight(1f).padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                Label(source.name,16,weight=600)
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                    if(source.pinned) Glyph(R.drawable.ic_pin,14,colors.accent)
                                    source.lastFour?.let { Label("•• $it",14,colors.faint) }
                                    Spacer(Modifier.weight(1f))
                                    Label(m.label(totals[source.id] ?: 0L),14,colors.faint,600)
                                }
                            }
                        }
                        RoundIcon(R.drawable.ic_pencil,"Edit account "+source.name) { m.editAccount(source) }
                    }
                    HorizontalDivider(color=colors.rule)
                }
                val statements=active.filter { it.closing>0 }
                if(statements.isNotEmpty()) item { Heading("Card statements",23,Modifier.padding(vertical=16.dp)) }
                items(statements) { s -> BillRow(m,s);Spacer(Modifier.height(8.dp)) }
                if(archived.isNotEmpty()) item {
                    Heading("Archived",22,Modifier.padding(top=16.dp))
                    archived.forEach { s -> Option(R.drawable.ic_folder_open,s.displayName(),"View or bring back") { m.editAccount(s) } }
                }
                item { Option(R.drawable.ic_repeat2,"Routines & subscriptions") { m.openWallet(Screen.Plans) } }
            }
        }
    }
}

@Composable private fun BillRow(m: JournalModel,s: Source) {
    val cycle = s.closedCycle(m.today)
    val paid = m.book!!.settled(s,cycle)
    val status = if (paid) "Payment logged" else if (cycle.due < m.today) "Check payment" else "Due"
    CardGroup {
        Option(R.drawable.ic_credit_card,s.displayName(),"$status · " + cycle.due.print("d MMM yyyy")) { m.statement(s) }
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
            Top(s.displayName()) { m.back() }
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
                val from = book.sources.firstOrNull { it.type == SourceType.Bank && !it.archived }?.choice() ?: Payment(null,"UPI")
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
