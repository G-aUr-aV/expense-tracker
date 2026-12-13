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

    @Test fun budgetExcludesTheEditedRowAndUsesTheDraftMonth() {
        val purchase=Entry(day="2026-11-01",amount=20000,merchant="Rapido",category="Transport",payment="UPI")
        val refund=purchase.copy(id="return",amount=9000,parent=purchase.id,kind=Kind.Refund)
        val ledger=Ledger(Preferences(currency="INR"),listOf(purchase,refund),listOf(
            Limit("Transport","2026-10",45000),Limit("Transport","2026-12",30000)))
        assertEquals(54000L,ledger.budgetBefore(purchase))
        assertEquals(25000L,ledger.budgetBefore(refund))
        assertEquals(30000L,ledger.budgetBefore(purchase.copy(day="2026-12-01")))
        assertEquals(34000L,ledger.budgetBefore(purchase.copy(id="new")))
        assertNull(ledger.budgetBefore(purchase.copy(category="Bills")))
        assertNull(ledger.budgetBefore(purchase.copy(kind=Kind.Transfer)))
    }

    @Test fun searchByAccountIncludesTransfersAndCombinesCriteria() {
        val bank=Source(name="HDFC",type=SourceType.Bank)
        val card=Source(name="Travel",type=SourceType.Card,lastFour="0042")
        val row=Entry(day="2026-12-10",amount=255000,category="Shopping",merchant="Amazon",payment="Card",sourceId=card.id)
        val payment=row.copy(id="bill",merchant="",category="Card payment",amount=480000,kind=Kind.Transfer,
            sourceId=bank.id,payment="UPI",destination=card.id)
        val prior=row.copy(id="prev",day="2026-11-29",amount=100000)
        val ledger=Ledger(Preferences(currency="INR"),listOf(row,payment,prior),emptyList(),listOf(bank,card))
        val month=YearMonth.of(2026,12)
        val filters=ReportFilters(allMonths=true,accountId=card.id,order=ReportOrder.Largest)
        assertEquals(listOf(payment,row,prior),ledger.period(month,"0042",filters))
        assertEquals(listOf(row),ledger.period(month,"2,550"))
        assertEquals(listOf(row),ledger.period(month,"amazon",filters.copy(minimum=255000,maximum=255000)))
        assertEquals(listOf(prior,row),ledger.period(month,"",filters.copy(kind=Kind.Expense,order=ReportOrder.Smallest)))
        assertEquals(listOf(payment),ledger.period(month,"",filters.copy(accountId=bank.id)))
        assertEquals(355000L,ledger.period(month,"",filters).sumOf { it.spent() })
    }

    @Test fun arithmeticRoundsOnlyAtTheCurrencyBoundary() {
        assertEquals(23000L,calculateAmount("180+25×2","INR"))
        assertEquals(3333L,calculateAmount("100÷3","INR"))
        assertEquals(10000L,calculateAmount("100÷3×3","INR"))
        assertEquals(101L,calculateAmount("2.01÷2","INR"))
        assertEquals(1L,calculateAmount("1÷3×0.01+1÷6×0.01","INR"))
        assertEquals(1L,calculateAmount("1÷18×0.09","INR"))
        assertEquals(3350L,calculateAmount("100÷3+1÷2−1÷3","INR"))
        assertEquals(2L,calculateAmount("3÷2","JPY"))
        assertEquals(20L,calculateAmount("1−0.8","INR"))
        listOf("1÷0","3+","0","−1","2−3","999999999×2","8..9","1+−2").forEach {
            assertNull(it,calculateAmount(it,"INR"))
        }
        assertEquals("100÷",mathKey("100+","÷","INR"))
        assertEquals("100+0.",mathKey("100+",".","INR"))
        assertEquals("10",mathKey("10",".","JPY"))
        assertEquals("0.05",mathKey("0.05","2","INR"))
    }
}
