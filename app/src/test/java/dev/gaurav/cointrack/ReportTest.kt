package dev.gaurav.cointrack

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ReportTest {
    @Test fun reportsAndBudgetsShareNetSpending() {
        val food = Entry(amount = 24000,day = "2026-12-13",category = "Dining out",merchant = "Cafe",payment = "UPI")
        val refund = food.copy(id="r",amount = 4000,day="2026-12-14",kind=Kind.Refund,parent=food.id)
        val salary = food.copy(id="s",kind=Kind.Income,category="Salary",merchant="Work",amount=500000)
        val other = food.copy(id="o",day="2026-11-26")
        val book = Ledger(Preferences(currency="INR"), listOf(food,refund,salary,other),listOf(Limit("Dining out","2026-11",30000)))
        book.validate()
        val month = YearMonth.of(2026,12)
        val rows = book.period(month)
        assertEquals(3,rows.size)
        assertEquals(2,book.period(month,"cAfE").size)
        assertEquals(20000L,rows.breakdown(1).single().spent)
        assertEquals(20000L,rows.breakdown(2).single().spent)
        assertEquals(10000L,book.allocations(month).single().remainder)
        assertEquals(-4000L,rows.dailySpending(month,LocalDate.of(2026,12,14)).last())
    }
}
