package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.YearMonth

@Composable
fun WalletScreen(m: JournalModel, scroll: LazyListState) {
    val book = m.book!!
    val tab = m.walletSection
    val active = remember(book, tab) { book.paymentSources().filter { it.type.section == tab } }
    val month = YearMonth.from(m.today)
    val totals = remember(book, month) {
        book.period(month).groupBy(Entry::sourceId).mapValues { (_, rows) -> rows.sumOf(Entry::spent) }
    }
    val archived = book.sources.filter { it.archived && it.type.section == tab }
    val large = LocalDensity.current.fontScale > 1.3f
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Heading("Wallet", 30, Modifier.weight(1f))
            if (large) RoundIcon(R.drawable.ic_circle_plus, "Add account") { m.editAccount(section = tab) }
            else AddSourceButton("Add account") { m.editAccount(section = tab) }
        }
        Segments(walletTabs, tab) { m.walletSection = it }
        LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(vertical = 14.dp)) {
            if (active.isEmpty()) item {
                val kind = listOf("UPI bank", "credit card", "debit card")[tab]
                EmptyState(if (tab == 0) R.drawable.ic_landmark else R.drawable.ic_credit_card,
                    "No " + listOf("banks", "credit cards", "debit cards")[tab] + " yet",
                    "Save a $kind to select it in one tap when logging a purchase.")
                Action("Add " + listOf("bank", "credit card", "debit card")[tab], R.drawable.ic_plus) {
                    m.editAccount(section = tab)
                }
                Label("Use a nickname. No sign-in or full card number needed.", 14, colors.faint,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp), center = true)
            } else item {
                val amount = active.sumOf { totals[it.id] ?: 0L }
                WalletTotal(m.today.print("MMMM") + " spending", m.label(amount), tab)
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(active, key = { _, source -> source.id }) { index, source ->
                if (index > 0) HorizontalDivider(color = colors.rule)
                AccountRow(m, source, totals[source.id] ?: 0L)
            }
            val statements = active.filter { it.closing > 0 }
            if (statements.isNotEmpty()) item { Heading("Card statements", 23, Modifier.padding(vertical = 16.dp)) }
            items(statements, key = { "bill:" + it.id }) { source ->
                BillRow(m, source)
                Spacer(Modifier.height(8.dp))
            }
            if (archived.isNotEmpty()) item { Heading("Archived", 22, Modifier.padding(top = 16.dp)) }
            items(archived, key = { "archived:" + it.id }) { source ->
                Option(R.drawable.ic_folder_open, source.displayName(), "View or bring back") { m.editAccount(source) }
            }
            item {
                Spacer(Modifier.height(8.dp))
                CardGroup {
                    Option(R.drawable.ic_repeat2, "Routines & subscriptions", tint = colors.secondary) { m.openWallet(Screen.Plans) }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(m: JournalModel, source: Source, total: Long) {
    val amount = m.label(total)
    val expanded = LocalDensity.current.fontScale > 1.25f || amount.length > 8
    Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClickLabel = "Add expense with " + source.displayName()) {
                    m.start()
                    m.choose(source.choice())
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceIcon(source.productDetails(), source.type != SourceType.Bank, 60)
                Column(Modifier.weight(1f).padding(end = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Label(source.name, 16, weight = 700)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (source.pinned) Glyph(R.drawable.ic_pin, 14, colors.accent, "Pinned")
                        Label(source.lastFour?.let { "•• $it" } ?: source.choice().method, 14, colors.faint)
                    }
                }
            }
            if (expanded) SpendingLink(m, source, amount)
        }
        if (!expanded) SpendingLink(m, source, amount)
        RoundIcon(R.drawable.ic_pencil, "Edit account " + source.name) { m.editAccount(source) }
    }
}

@Composable
private fun SpendingLink(m: JournalModel, source: Source, amount: String) {
    Box(Modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
        .clickable(role = Role.Button, onClickLabel = "Review spending with " + source.displayName()) {
            m.reviewPurchases(ReportGroup.Accounts, source.name, source)
        }, contentAlignment = Alignment.Center) {
        Row(Modifier.background(colors.surface, MaterialTheme.shapes.medium).padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Label(amount, 15, colors.accent, 700, modifier = Modifier.weight(1f, false))
            Glyph(R.drawable.ic_chevron_right, 15, colors.accent)
        }
    }
}

/** Abstract line work, intentionally separate from product logos and real card artwork. */
@Composable
internal fun WalletTotal(title: String, amount: String, tab: Int) {
    val p = colors
    val color = listOf(p.positive, p.secondary, p.warm)[tab]
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(p.surface)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawRect(Brush.horizontalGradient(listOf(p.surface, p.tint(color))))
            repeat(14) { i ->
                val bend = i / 13f
                val path = Path().apply {
                    moveTo(w * (.44f + .34f * bend), h)
                    cubicTo(w * (.67f + .25f * bend), h * .96f, w * (.57f + .34f * bend),
                        -h * (.55f - bend), w * 1.06f, h * (.09f + bend))
                }
                drawPath(path, Brush.linearGradient(listOf(color.copy(0f), color.copy(.63f)),
                    Offset(.52f * w, h), Offset(w, 0f)), style = Stroke(1.25.dp.toPx()))
            }
        }
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label(title, 15, colors.faint, 600)
            AmountTitle(amount, 34)
        }
    }
}
