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

enum class ReportOrder(val label: String) { Latest("Newest"), Largest("Largest"), Smallest("Smallest") }

data class ReportFilters(
    val allMonths: Boolean = false,
    val kind: Kind? = null,
    val accountId: String? = null,
    val minimum: Long? = null,
    val maximum: Long? = null,
    val order: ReportOrder = ReportOrder.Latest
) {
    val count get() = listOf(allMonths,kind!=null,accountId!=null,minimum!=null || maximum!=null,order!=ReportOrder.Latest).count { it }
}

fun Ledger.period(month: YearMonth, query: String = "", filters: ReportFilters = ReportFilters()): List<Entry> {
    val prefix = month.toString()
    val term = query.trim()
    val numeric = term.replace(",","").takeIf { it.isNotBlank() && it.all { digit -> digit.isDigit() || digit=='.' } }
    val accounts = if(term.isEmpty()) emptyMap() else sources.associate { it.id to it.displayName() }
    val rows = entries.filter { e ->
        (filters.allMonths || e.day.startsWith(prefix)) &&
            (filters.kind == null || filters.kind == e.kind) &&
            (filters.accountId == null || filters.accountId == e.sourceId || filters.accountId == e.destination) &&
            (filters.minimum == null || e.amount >= filters.minimum) &&
            (filters.maximum == null || e.amount <= filters.maximum) &&
            (term.isEmpty() || e.merchant.contains(term,true) || e.category.contains(term,true) ||
                e.note.contains(term,true) || e.day.contains(term) || e.payment.contains(term,true) ||
                e.reflection.contains(term,true) || e.kind.name.contains(term,true) ||
                accounts[e.sourceId]?.contains(term,true)==true || accounts[e.destination]?.contains(term,true)==true ||
                (numeric!=null && number(e.amount,prefs.currency).contains(numeric)))
    }
    return when(filters.order) {
        ReportOrder.Latest -> rows // The DAO returns day and creation time descending.
        ReportOrder.Largest -> rows.sortedByDescending { it.amount }
        ReportOrder.Smallest -> rows.sortedBy { it.amount }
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
