package dev.gaurav.cointrack

import java.time.LocalDate

internal data class RecapItem(val name: String, val total: Long, val count: Int, val category: String)
internal data class PeakDay(val date: LocalDate, val amount: Long)

/** A purchase counts on its original date. Only the totals marked net include refunds. */
internal class MonthlyRecap(val rows: List<Entry>) {
    private val purchases = rows.filter { it.kind == Kind.Expense }
    val purchaseCount = purchases.size
    val gross = purchases.sumOf(Entry::amount)
    val refunds = rows.sumOf { if (it.kind == Kind.Refund) it.amount else 0L }
    val income = rows.sumOf { if (it.kind == Kind.Income) it.amount else 0L }
    val net = rows.sumOf(Entry::spent)
    val categories = purchases.summarise(Entry::category).sortedByDescending { it.total }
    val merchants = purchases.filter { it.merchant.isNotBlank() }.summarise(Entry::merchant)
        .sortedWith(compareByDescending<RecapItem> { it.count }.thenByDescending { it.total })
    private val days = purchases.groupBy(Entry::day)
    val dayCount = days.size
    val weekdays = IntArray(7).also { counts ->
        days.forEach { (day, visits) -> counts[LocalDate.parse(day).dayOfWeek.ordinal] += visits.size }
    }
    val peak = days.map { (day, entries) -> PeakDay(LocalDate.parse(day), entries.sumOf(Entry::amount)) }
        .sortedBy { it.date }.maxByOrNull(PeakDay::amount)

    private fun List<Entry>.summarise(key: (Entry) -> String) =
        groupBy(key).map { (name, group) -> RecapItem(name, group.sumOf(Entry::amount), group.size, group.first().category) }
}
