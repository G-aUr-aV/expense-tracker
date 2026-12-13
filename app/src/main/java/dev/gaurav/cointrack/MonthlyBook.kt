package dev.gaurav.cointrack

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// One projection for both formats. User-entered strings are never formulas.
internal typealias Cells = List<Any>
internal data class Tab(val title: String, val widths: List<Int>, val header: Cells, val rows: List<Cells>)
internal data class MonthlyBook(val month: String, val tabs: List<Tab>) {
    val transactions get() = tabs[1]
}

internal class MonthlyBooks(private val data: Ledger) {
    private val code = data.prefs.currency
    private val byMonth = data.entries.groupBy { it.day.take(7) }
    private val refunds = data.entries.filter { it.parent != null }.groupBy { it.parent }
        .mapValues { (_, rows) -> rows.sumOf { it.amount } }
    private val names = data.sources.associate { it.id to it.name }
    val months get() = byMonth.keys + data.limits.map { it.month }
    private fun amount(minor: Long) = BigDecimal.valueOf(minor, scale(code)).stripTrailingZeros()
    private fun List<Entry>.total(kind: Kind) = sumOf { if (it.kind == kind) it.amount else 0L }
    private fun Entry.outstanding() = if (waiting) amount - (refunds[id] ?: 0L) else 0L
    private fun bar(value: Long, max: Long) = if (max <= 0L || value <= 0L) "" else
        "▮".repeat((value.toDouble() * 16 / max).toInt().coerceIn(1, 16))

    fun render(month: String): MonthlyBook {
        val date = YearMonth.parse(month)
        val title = date.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
        val entries = byMonth[month].orEmpty().sortedWith(compareBy({ it.created }, { it.id }))
        val income = entries.total(Kind.Income)
        val spent = entries.sumOf { it.spent() }
        val limits = data.limitsAt(month)
        val categories = entries.filter { it.isSpending() }.groupBy { it.category }
        val totals = categories.mapValues { (_, rows) -> rows.sumOf { it.spent() } }
        val peak = totals.values.maxOrNull() ?: 0L
        val overview = Tab("Overview", listOf(30,21,40),
            listOf("Cointrack   /   $title", code, "Monthly report"), buildList {
                add(listOf("Net spending", amount(spent), "Purchases less refunds"))
                add(listOf("Income", amount(income), ""))
                add(listOf("Income less spending", amount(income - spent), "Transfers excluded"))
                add(listOf("Purchases", amount(entries.total(Kind.Expense)), "Before refunds"))
                add(listOf("Refunds received", amount(entries.total(Kind.Refund)), "By refund date"))
                add(listOf("Awaiting refund", amount(entries.sumOf { it.outstanding() }), "Still due on this month’s purchases"))
                add(listOf("Transfers", amount(entries.total(Kind.Transfer)), "Includes card payments"))
                add(listOf("Top categories", "Net · $code", "Relative spending"))
                totals.entries.sortedByDescending { it.value }.take(5).forEach {
                    add(listOf(it.key, amount(it.value), bar(it.value, peak)))
                }
                add(listOf("Week", "Net · $code", "Relative spending"))
                val weeks = (1..date.lengthOfMonth() step 7).map { first ->
                    val last = minOf(first + 6, date.lengthOfMonth())
                    "Days $first–$last" to entries.filter { it.day.takeLast(2).toInt() in first..last }.sumOf { it.spent() }
                }
                weeks.forEach { (label,value) -> add(listOf(label, amount(value), bar(value, weeks.maxOf { it.second }))) }
            })
        val transactions = Tab("Transactions", listOf(16,16,19,22,25,16,24,24,19,19,19,36,19,17,17,39,39),
            listOf("Date","Type","Amount · $code","Category","Merchant","Method","Account","Destination",
                "Net spend","Net flow","Refund due","Note","Reflection","Statement","Renewal","Related ID","Entry ID"),
            entries.map { row ->
                val flow = if (row.kind == Kind.Income) row.amount else -row.spent()
                listOf(LocalDate.parse(row.day), row.kind.name, amount(row.amount), row.category, row.merchant,
                    row.payment, names[row.sourceId] ?: row.payment, names[row.destination].orEmpty(), amount(row.spent()),
                    amount(flow), amount(row.outstanding()), row.note, row.reflection, row.statement.orEmpty(),
                    row.occurrence.orEmpty(), row.parent.orEmpty(), row.id)
            })
        val budget = Tab("Budget", listOf(26,18,18,18,18,18,23),
            listOf("Category · $code","Budget","Purchases","Refunds","Net spend","Remaining","Progress"),
            (totals.keys + limits.keys).sortedByDescending { totals[it] ?: 0L }.map { name ->
                val rows = categories[name].orEmpty()
                val net = totals[name] ?: 0L
                val limit = limits[name]
                listOf(name, limit?.let(::amount) ?: "", amount(rows.total(Kind.Expense)), amount(rows.total(Kind.Refund)),
                    amount(net), limit?.let { amount(it - net) } ?: "",
                    when { limit == null -> "No limit"; net > limit -> "Over budget"; else -> bar(net, limit) })
            })
        val groups = entries.groupBy { it.sourceId to it.payment }
        val incoming = entries.filter { it.destination != null }.groupBy { it.destination }
        val accounts = Tab("Accounts", listOf(25,18,18,18,18,18,18,18,16),
            listOf("Account · $code","Method","Purchases","Refunds","Net spend","Income","Sent","Received","Entries"),
            groups.map { (key,rows) ->
                listOf(names[key.first] ?: key.second, key.second, amount(rows.total(Kind.Expense)), amount(rows.total(Kind.Refund)),
                    amount(rows.sumOf { it.spent() }), amount(rows.total(Kind.Income)), amount(rows.total(Kind.Transfer)), amount(0), rows.size)
            } + incoming.map { (id,rows) ->
                listOf(names[id].orEmpty(), "Transfer in", amount(0), amount(0), amount(0), amount(0), amount(0),
                    amount(rows.total(Kind.Transfer)), rows.size)
            })
        return MonthlyBook(month, listOf(overview, transactions, budget, accounts))
    }
}

internal fun Tab.style(row: Int): Int = when {
    row == 0 -> 1
    title == "Overview" && row in 1..3 -> 2
    title == "Overview" && rows[row - 1][1] is String -> 1
    row % 2 == 0 -> 3
    else -> 0
}
