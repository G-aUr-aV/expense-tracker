package dev.gaurav.cointrack

import java.time.LocalDate
import java.time.YearMonth

fun Entry.groupLabel(group: ReportGroup, book: Ledger? = null): String = when (group) {
    ReportGroup.Categories -> category
    ReportGroup.Merchants -> merchant.ifBlank { "No merchant" }
    ReportGroup.Accounts -> book?.source(sourceId)?.name ?: if (payment == "Cash") "Cash" else "No account"
    ReportGroup.Methods -> payment
    ReportGroup.Entries -> ""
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
fun List<Entry>.breakdown(group: ReportGroup, book: Ledger? = null) =
    filter { it.isSpending() }.groupBy { it.groupLabel(group, book) }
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

/** Empty months have no key. A fully refunded month still has its own zero. */
internal class YearSpending(entries: List<Entry>, year: Int) {
    private val prefix = "$year-"
    val months = (1..12).map { YearMonth.of(year, it) }
    private val totals = entries.asSequence().filter { it.day.startsWith(prefix) }
        .groupingBy { it.day.substring(0, 7) }
        .fold(0L) { total, entry -> total + entry.spent() }
    val net = totals.values.sum()
    val peak = totals.values.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1L) ?: 1L
    operator fun get(month: YearMonth) = totals[month.toString()]
}

data class CalendarDay(val date: LocalDate, val entries: List<Entry>) {
    val spending = entries.sumOf(Entry::spent)
}

data class SpendingCalendar(val month: YearMonth, val days: List<CalendarDay>) {
    val leadingSpaces = month.atDay(1).dayOfWeek.value - 1
    val peak = days.maxOf { kotlin.math.abs(it.spending) }.coerceAtLeast(1L)

    fun weeks(): List<List<CalendarDay?>> {
        val first = List<CalendarDay?>(leadingSpaces) { null }
        val last = List<CalendarDay?>((7 - (leadingSpaces + days.size) % 7) % 7) { null }
        return (first + days + last).chunked(7)
    }
}

/** Use exactly the report's filtered entries and keep offsetting refunds visible on zero-net days. */
fun List<Entry>.spendingCalendar(month: YearMonth): SpendingCalendar {
    val indexed = groupBy(Entry::day)
    val days = (1..month.lengthOfMonth()).map {
        val date = month.atDay(it)
        CalendarDay(date, indexed[date.toString()].orEmpty())
    }
    return SpendingCalendar(month, days)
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
