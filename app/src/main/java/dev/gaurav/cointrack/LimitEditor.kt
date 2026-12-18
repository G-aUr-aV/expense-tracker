package dev.gaurav.cointrack

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.YearMonth

@Composable
internal fun LimitEditor(m: JournalModel) {
    val name = m.budgetCategory
    val book = m.book!!
    Sheet(m, name.ifBlank { "Choose category" }) {
        if (name.isBlank()) {
            val existing = remember(book, m.report.month) { book.limitsAt(m.report.month.toString()) }
            book.prefs.categories().forEach { category ->
                val (icon, tint) = colors.categoryArt(category)
                Option(icon, category, existing[category]?.let { "Edit · " + m.label(it) } ?: "", tint = tint) {
                    m.budgetCategory = category
                }
            }
        } else EditLimit(m, name)
    }
}

@Composable
private fun EditLimit(m: JournalModel, name: String) {
    val book = m.book!!
    val first = maxOf(m.report.month, YearMonth.from(m.today))
    val choices = listOf(first, first.plusMonths(1)).filter { it.year <= 9999 }
    var offset by rememberSaveable(name, first) { mutableIntStateOf(0) }
    val start = choices[offset.coerceIn(choices.indices)]
    val previous = remember(book, choices) { choices.associateWith { book.limitsAt(it.toString())[name] } }
    val before = previous[start]
    // Switching start months must never overwrite a planned change with a different month's value.
    val drafts = choices.map { period ->
        rememberSaveable(name, period) {
            mutableStateOf(if (m.hidden) "" else previous[period]?.let { number(it, m.code) }.orEmpty())
        }
    }
    var raw by drafts[choices.indexOf(start)]
    val value = parseAmount(raw, m.code)
    fun apply(amount: Long) {
        val limit = Limit(name, start.toString(), amount)
        val revision = book.limits.find { it.category == name && it.month == limit.month }
        m.change({
            m.back()
            m.report.month = start
            m.tell(if (amount == 0L) "Budget ended" else "Limit saved") {
                if (revision == null) remove(limit) else save(revision)
            }
        }) { save(limit) }
    }

    Input("Monthly limit · " + m.code, raw, 12, true) { raw = it }
    if (raw.isNotEmpty() && value == null) Label("Enter a positive amount in " + m.code + ".", 14, colors.alert)
    if (choices.size > 1) Segments(choices.map { it.title() }, offset) { offset = it }
    Label("Applies from " + start.title() + " until the next change. Earlier months stay the same.", 15, colors.faint)
    if (!m.hidden) {
        val period = YearMonth.from(m.today).minusMonths(1)
        val reference = remember(book, period, name) {
            book.period(period).sumOf { if (it.category == name) it.spent() else 0L }
        }
        if (reference > 0 && parseAmount(number(reference, m.code), m.code) != null) {
            val title = "Use " + m.label(reference)
            CardGroup {
                Option(R.drawable.ic_trend, title, "Net spending in " + period.title(), tint = colors.positive) {
                    raw = number(reference, m.code)
                }
            }
        }
    }
    Action("Save limit", enabled = value != null && !m.busy) { value?.let { apply(it) } }
    Action("View purchases", R.drawable.ic_receipt_text, false) {
        m.reviewPurchases(ReportGroup.Categories, name)
    }
    if (before != null) Action("End limit from " + start.title(), R.drawable.ic_x, false, !m.busy) { apply(0L) }
}
