package dev.gaurav.cointrack

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ReportTest {
    @Test fun calendarHonorsMonthBoundariesAndRetainsZeroNetDays() {
        val row = Entry(day = "2024-02-29", amount = 100, category = "Groceries", payment = "UPI")
        val offset = row.copy(id = "return", kind = Kind.Refund, parent = row.id)
        val rows = listOf(row, offset, row.copy(day = "2024-03-29"), row.copy(day = "2024-02-13", kind = Kind.Income))
        val feb = rows.spendingCalendar(YearMonth.of(2024, 2))
        assertEquals(29, feb.days.size)
        assertEquals(3, feb.leadingSpaces)
        assertTrue(feb.weeks().all { it.size == 7 })
        assertEquals(feb.days, feb.weeks().flatten().filterNotNull())
        assertEquals(listOf(row, offset), feb.days.last().entries)
        assertEquals(0L, feb.days.last().spending)
        assertEquals(0L, feb.days[12].spending)
        assertEquals(1L, feb.peak)
        val march = rows.spendingCalendar(YearMonth.of(2024, 3))
        assertEquals(100L, march.peak)
        assertEquals(100L, march.days.sumOf { it.spending })
    }

    @Test fun recapSeparatesGrossFromRefundsAndExcludesTransfers() {
        val row = Entry(day = "2026-12-12", amount = 12345, category = "Coffee", merchant = "Blue Tokai", payment = "UPI")
        val recap = MonthlyRecap(listOf(
            row, row.copy(id = "again", day = "2026-12-19"),
            row.copy(id = "refund", kind = Kind.Refund, amount = 1234, parent = row.id),
            row.copy(id = "move", kind = Kind.Transfer, amount = 100000),
            row.copy(id = "wages", kind = Kind.Income, amount = 51000)
        ))
        assertEquals(2, recap.purchaseCount)
        assertEquals(24690L, recap.gross)
        assertEquals(23456L, recap.net)
        assertEquals(1234L, recap.refunds)
        assertEquals(51000L, recap.income)
        assertEquals(2, recap.dayCount)
        assertEquals(2, recap.weekdays[5])
        assertEquals(2, recap.merchants.single().count)
        assertEquals("Coffee", recap.categories.single().name)
        assertEquals("2026-12-12", recap.peak!!.date.toString())
        assertNull(MonthlyRecap(emptyList()).peak)
        val refundOnly = MonthlyRecap(listOf(row.copy(kind = Kind.Refund, parent = "previous")))
        assertEquals(-12345L, refundOnly.net)
        assertEquals(0L, refundOnly.gross)
        assertTrue(refundOnly.categories.isEmpty())
    }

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
        assertEquals(20000L,rows.breakdown(ReportGroup.Categories).single().spent)
        assertEquals(20000L,rows.breakdown(ReportGroup.Merchants).single().spent)
        assertEquals(10000L,book.allocations(month).single().remainder)
        assertEquals(-4000L,rows.dailySpending(month,LocalDate.of(2026,12,14)).last())
    }

    @Test fun yearTotalsSeparateEmptyAndZeroAndUseRefundDate() {
        val purchase = Entry(day = "2025-12-04", amount = 1000, category = "Coffee", payment = "Cash")
        val refund = purchase.copy(id = "refund", day = "2026-01-05", kind = Kind.Refund, parent = purchase.id)
        val other = purchase.copy(id = "other", day = "2026-02-08", amount = 900)
        val rows = listOf(purchase, refund, other, other.copy(id = "back", kind = Kind.Refund, parent = other.id),
            other.copy(id = "income", kind = Kind.Income), other.copy(id = "transfer", kind = Kind.Transfer))
        val year = YearSpending(rows, 2026)
        assertEquals(12, year.months.size)
        assertEquals(-1000L, year.net)
        assertEquals(1000L, year.peak)
        assertEquals(-1000L, year[YearMonth.of(2026, 1)])
        assertEquals(0L, year[YearMonth.of(2026, 2)])
        assertNull(year[YearMonth.of(2026, 3)])
        assertEquals(1000L, YearSpending(rows, 2025).net)
        assertEquals(1L, YearSpending(rows, 2027).peak)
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
