package dev.gaurav.cointrack

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class Draft(
    val row: Entry,
    val raw: String = "",
    val editing: Boolean = false,
    val manualPayment: Boolean = false,
    val manualCategory: Boolean = false,
    val reason: String = "",
    val shared: Boolean = false
) {
    fun isEmpty() = !editing && !shared && raw.isEmpty() && row.amount == 0L && row.kind == Kind.Expense &&
        row.note.isBlank() && row.merchant.isBlank() && !manualPayment && !manualCategory && row.routineId == null

    fun withKey(key: String, currency: String): Draft {
        val decimals = scale(currency)
        val next = when (key) {
            "DEL" -> raw.dropLast(1)
            "CLEAR" -> ""
            "." -> if ('.' in raw || decimals == 0) return this else raw.ifEmpty { "0" } + "."
            else -> {
                if (key.length != 1 || key.single() !in '0'..'9') return this
                (if (raw == "0") "" else raw) + key
            }
        }
        if (next.substringBefore('.').length > 9 || next.substringAfter('.', "").length > decimals) return this
        return copy(raw = next)
    }

    fun payingWith(payment: Payment) = copy(row = row.withPayment(payment), manualPayment = true, reason = "Your choice")

    fun withMerchant(name: String, book: Ledger): Draft {
        val text = name.trim().take(80)
        val updated = row.copy(merchant = text)
        if (row.kind != Kind.Expense || row.merchant.equals(text, true)) return copy(row = updated)
        val suggestion = book.suggest(text)
        val payment = if (manualPayment) row.choice() else suggestion.payment ?: book.quickChoices().first()
        val category = if (manualCategory) row.category else
            suggestion.category ?: merchantBrand(text)?.category ?: book.defaultCategory()
        return copy(row = updated.withPayment(payment).copy(category = category),
            reason = if (manualPayment) reason else suggestion.reason)
    }

    fun withRoutine(routine: Routine, book: Ledger): Draft {
        val payment = book.normalize(Payment(routine.sourceId, routine.method))
        val available = book.usable(payment)
        val pick = if (manualPayment || !available) row.choice() else payment
        return copy(
            row = row.withPayment(pick).copy(
                merchant = routine.merchant, category = if (manualCategory) row.category else routine.category,
                routineId = routine.id, occurrence = routine.nextDue(book.entries)?.toString()
            ),
            raw = raw.ifBlank { routine.amount?.let { number(it, book.prefs.currency) }.orEmpty() },
            reason = when {
                !available -> "Check account"
                manualPayment -> "Your choice"
                else -> "Routine"
            }
        )
    }
}

private fun Ledger.defaultCategory() = entries.firstOrNull { it.kind == Kind.Expense }?.category ?: expenses.first()

/** Edits retain identity. Repeats and refunds always get a new id and their own date. */
internal fun Ledger.createDraft(source: Entry?, edit: Boolean, refund: Boolean, date: LocalDate): Draft {
    if (source != null && edit) {
        return Draft(source, number(source.amount, prefs.currency), editing = true, manualPayment = true, manualCategory = true)
    }
    if (source == null) {
        val choice = quickChoices().first()
        return Draft(Entry(amount = 0, category = defaultCategory(), payment = choice.method,
            sourceId = choice.sourceId, day = date.toString()))
    }
    val new = Entry(day = date.toString(), amount = 0, category = source.category, merchant = source.merchant,
        payment = source.payment, sourceId = source.sourceId)
    if (refund) return Draft(new.copy(kind = Kind.Refund, parent = source.id))
    val payment = if (usable(new.choice())) normalize(new.choice()) else Payment(null, new.payment)
    return Draft(new.withPayment(payment).copy(kind = source.kind, note = source.note), number(source.amount, prefs.currency))
}
