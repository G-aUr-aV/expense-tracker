package dev.gaurav.cointrack

import java.time.LocalDate
import java.time.YearMonth

fun Entry.groupLabel(section: Int, book: Ledger? = null): String = when (section) {
    1 -> category
    2 -> merchant.ifBlank { "No merchant" }
    3 -> book?.source(sourceId)?.name ?: if (payment == "Cash") "Cash" else "No account"
    4 -> payment
    else -> ""
}

fun Ledger.period(month: YearMonth, query: String = ""): List<Entry> {
    val prefix = month.toString()
    val term = query.trim()
    return entries.filter { e ->
        e.day.startsWith(prefix) && (term.isBlank() ||
            listOf(e.merchant, e.category, e.note, e.day, e.payment, e.reflection, e.kind.name, paidWith(e),
                number(e.amount, prefs.currency)).any { it.contains(term, true) })
    }
}

data class Breakdown(val label: String, val records: List<Entry>) {
    val spent = records.sumOf { it.spent() }
}
fun List<Entry>.breakdown(section: Int, book: Ledger? = null) =
    filter { it.isSpending() }.groupBy { it.groupLabel(section,book) }
        .map { Breakdown(it.key, it.value) }.sortedByDescending { it.spent }

data class Allocation(val name: String, val spent: Long, val limit: Long) {
    val remainder get() = limit - spent
    val fraction get() = if (limit == 0L) 0f else (spent.toDouble() / limit).toFloat().coerceIn(0f,1f)
}
fun Ledger.allocations(month: YearMonth): List<Allocation> {
    val groups = period(month).groupBy { it.category }
    return limitsAt(month.toString()).map { (category, amount) ->
        Allocation(category, groups[category].orEmpty().sumOf { it.spent() }, amount)
    }.sortedByDescending { it.limit }
}

fun List<Entry>.dailySpending(month: YearMonth, today: LocalDate): List<Long> {
    val days = if (YearMonth.from(today) == month) today.dayOfMonth else month.lengthOfMonth()
    val indexed = groupBy { LocalDate.parse(it.day).dayOfMonth }
    return (1..days).map { indexed[it].orEmpty().sumOf { e -> e.spent() } }
}

data class SpendingSeries(val now: List<Long>, val before: List<Long>) {
    val change = now.last() - before.last()
    val floor = minOf(0,now.min(),before.min())
    val ceiling = maxOf(0,now.max(),before.max())
}

fun spendingSeries(month: YearMonth, today: LocalDate, rows: List<Entry>, earlier: List<Entry>): SpendingSeries {
    val current = rows.dailySpending(month,today)
    val previous = earlier.dailySpending(month.minusMonths(1),today).take(current.size)
    return SpendingSeries(current.runningFold(0L,Long::plus),previous.runningFold(0L,Long::plus))
}
