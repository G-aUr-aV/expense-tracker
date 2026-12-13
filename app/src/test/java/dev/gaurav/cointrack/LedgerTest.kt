package dev.gaurav.cointrack

import org.junit.Test
import org.junit.Assert.*

class LedgerTest {
    private val lunch = Entry(amount = 24000, category = "Dining out", payment = "UPI")
    private fun ledger(vararg rows: Entry) = Ledger(Preferences(currency = "INR"), rows.toList(), emptyList())
    @Test fun exactMoney() {
        assertEquals(24010L, parseAmount("240.10", "INR"))
        assertEquals("₹1,23,456.70", money(12345670L, "INR"))
        assertEquals("−₹240", money(-24000L, "INR"))
        for (bad in listOf("0","-1","1.125","1e5","1000000000","")) assertNull(parseAmount(bad, "INR"))
        assertNull(parseAmount("12.2","JPY"))
    }
    @Test fun linkedRefunds() {
        val partial = lunch.copy(id="a", kind=Kind.Refund, parent=lunch.id, amount=6000)
        val income = lunch.copy(id="b", kind=Kind.Income, category="Salary")
        val data = ledger(lunch, partial, income)
        data.validate()
        assertEquals(18000L, data.available(lunch))
        assertEquals(18000L, data.entries.sumOf { it.spent() })
        listOf(ledger(partial), ledger(lunch,partial,partial.copy(id="c",amount=18001)),
            ledger(lunch.copy(amount=5900),partial), ledger(lunch,partial.copy(category="Coffee"))).forEach { bad ->
            assertThrows(IllegalArgumentException::class.java) { bad.validate() }
        }
    }
    @Test fun revisionHistory() {
        val data = ledger().copy(limits=listOf(Limit("Dining out","2027-01",250000),Limit("Dining out","2026-12",200000),Limit("Dining out","2027-03",0)))
        assertEquals(200000L,data.limitsAt("2026-12")["Dining out"])
        assertEquals(250000L,data.limitsAt("2027-02")["Dining out"])
        assertTrue(data.limitsAt("2027-03").isEmpty())
    }
}
