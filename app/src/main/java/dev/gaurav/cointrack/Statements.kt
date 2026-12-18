package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

fun JournalModel.statement(s: Source) {
    statementFrom = screen
    statementId = s.id
    statementMonth = YearMonth.from(s.closedCycle(today).end)
    go(Screen.Statement)
}

@Composable internal fun BillRow(m: JournalModel,s: Source) {
    val cycle = s.closedCycle(m.today)
    val paid = m.book!!.settled(s,cycle)
    val status = if (paid) "Payment logged" else if (cycle.due < m.today) "Check payment" else "Due"
    CardGroup {
        Option(R.drawable.ic_credit_card,s.displayName(),"$status · " + cycle.due.print("d MMM yyyy"),
            tint = if (paid) colors.positive else if (cycle.due < m.today) colors.warm else colors.secondary) { m.statement(s) }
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
            WalletTotal("Logged in this cycle", m.label(total), 1)
            Label("Due " + cycle.due.print("d MMM yyyy"), 16, colors.accent, 700,
                modifier = Modifier.padding(top = 12.dp))
            Label("Check your card statement for the actual balance. Fees and unlogged purchases can change it.", 14,
                colors.faint, modifier = Modifier.padding(vertical = 8.dp))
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
