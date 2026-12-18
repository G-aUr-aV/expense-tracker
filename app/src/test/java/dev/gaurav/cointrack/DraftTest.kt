package dev.gaurav.cointrack

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DraftTest {
    private val day = LocalDate.of(2026, 12, 17)
    private val row = Entry(day = day.toString(), category = "Dining out", payment = "UPI", amount = 24010,
        merchant = "Lunch", note = "Noodles", pinned = true)
    private val book = Ledger(Preferences(currency = "INR"), listOf(row), emptyList())

    @Test fun editRepeatAndRefundHaveDifferentIdentitiesAndDates() {
        val tomorrow = day.plusDays(1)
        val edit = book.createDraft(row, true, false, tomorrow)
        assertEquals(row, edit.row)
        assertTrue(edit.editing && edit.manualPayment && edit.manualCategory)
        val repeat = book.createDraft(row, false, false, tomorrow)
        assertNotEquals(row.id, repeat.row.id)
        assertEquals(tomorrow.toString(), repeat.row.day)
        assertEquals("240.1", repeat.raw)
        assertEquals("Noodles", repeat.row.note)
        assertFalse(repeat.row.pinned)
        val refund = book.createDraft(row, false, true, tomorrow)
        assertEquals(row.id, refund.row.parent)
        assertNotEquals(row.id, refund.row.id)
        assertEquals(Kind.Refund, refund.row.kind)
        assertEquals("", refund.raw)
        assertEquals("", refund.row.note)
    }

    @Test fun userChoicesOverrideSuggestionsAndDecimalInputRespectsCurrency() {
        val start = book.createDraft(null, false, false, day)
        assertTrue(start.isEmpty())
        val chosen = start.copy(manualCategory = true).payingWith(Payment(null, "Cash")).withMerchant("Amazon", book)
        assertEquals("Cash", chosen.row.payment)
        assertEquals("Dining out", chosen.row.category)
        assertFalse(chosen.isEmpty())
        fun type(string: String, code: String) = string.fold(start) { d, c -> d.withKey(c.toString(), code) }
        assertEquals("0.09", type(".098", "INR").raw)
        assertEquals("19", type("01.9", "JPY").raw)
        assertEquals("123456789", type("1234567890", "INR").raw)
        assertEquals("", type("30", "INR").withKey("CLEAR", "INR").raw)
        assertEquals("3", type("30", "INR").withKey("DEL", "INR").raw)
        assertEquals("3", type("3x", "INR").raw)
    }

    @Test fun aSingleChangeAgreesWithFullValidationForRefundsAndParentEdits() {
        val a = row.copy(id = "a", kind = Kind.Refund, parent = row.id, amount = 10000)
        val b = a.copy(id = "b", amount = 2000)
        val base = book.copy(entries = listOf(row, a, b))
        val candidates = listOf(a.copy(amount = 22010), a.copy(amount = 22011),
            b.copy(parent = "missing"), a.copy(day = "2026-11-30"), b.copy(category = "Health"),
            row.copy(amount = 11999), row.copy(amount = 12000), row.copy(category = "Bills"),
            row.copy(day = "2026-12-18"), a.copy(id = "extra", amount = 14000))
        for (candidate in candidates) {
            val all = base.copy(entries = base.entries.filterNot { it.id == candidate.id } + candidate)
            assertEquals(candidate.id, runCatching { all.validate() }.isSuccess,
                runCatching { base.checkChange(candidate) }.isSuccess)
        }
    }
}
