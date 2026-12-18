package dev.gaurav.cointrack

import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class WalletTest {
    private val prefs = Preferences(currency="INR")
    private val bank = Source(name="HDFC Salary",type=SourceType.Bank)
    private val card = Source(name="Axis RuPay",type=SourceType.RuPay,closing=31,due=15)
    private val today = LocalDate.of(2026,12,13)
    private val base = Entry(amount=24000,category="Dining out",payment="UPI",merchant="Udupi Café",
        day=today.toString(),sourceId=bank.id)
    private val visit = Routine(merchant=base.merchant,category="Coffee",sourceId=card.id,method="Card",rule=true)
    private fun data(rows: List<Entry>) = Ledger(prefs,rows,emptyList(),listOf(bank,card))
    @Test fun onlyConfidentLearnedChoicesAndExplicitRules() {
        val rows = (0..4).map { base.copy(id="visit$it") }
        val book = data(rows)
        assertEquals(bank.choice(),book.suggest(" udupi café ").payment)
        assertNull(data(rows.take(3)).suggest(base.merchant).payment)
        val mixed = listOf(base.withPayment(card.choice())) + rows.drop(1)
        assertEquals("4 of last 5 visits",data(mixed).suggest(base.merchant).reason)
        assertNull(data(mixed.take(1) + mixed).suggest(base.merchant).payment)
        assertNull(book.copy(prefs=prefs.copy(learn=false)).suggest(base.merchant).payment)
        val rule = book.copy(routines=listOf(visit)).suggest(base.merchant)
        assertEquals(card.choice("Card"),rule.payment)
        assertEquals("Coffee",rule.category)
        val archived = book.copy(sources=listOf(bank.copy(archived=true),card))
        assertNull(archived.suggest(base.merchant).payment)
        assertEquals(card.id,archived.quickChoices().first().sourceId)
        assertEquals(bank.name,archived.account(base.choice()))
        assertNull(archived.suggest("").payment)
    }
    @Test fun debitCardSuffixRoundTripsOnlyInBackup() {
        val debit=Source(name="Axis debit",type=SourceType.Debit,lastFour="0042",product="axis")
        val row=base.withPayment(debit.choice())
        val book=data(listOf(row)).copy(sources=listOf(debit))
        book.validate()
        assertEquals("Debit card",row.payment)
        assertFalse(debit.type.isCredit)
        assertTrue(book.paidWith(row).contains("•• 0042"))
        val password="fixture-only".toCharArray()
        assertEquals(book,Archive.read(Archive.encrypt(book,password).inputStream(),password))
        val sheets=MonthlyBooks(book).render("2026-12")
        assertTrue(sheets.transactions.rows.single().contains("Axis debit"))
        assertFalse(sheets.tabs.any { tab -> tab.rows.flatten().any { it.toString().contains("•• 0042") || it == "0042" } })
        listOf("42","00x2","12345","1234567812345678").forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { debit.copy(lastFour=value).validate() }
        }
        assertThrows(IllegalArgumentException::class.java) { bank.copy(lastFour="1234").validate() }
        assertThrows(IllegalArgumentException::class.java) { debit.copy(closing=5,due=10).validate() }
    }

    @Test fun catalogsAndHistoricalRoutes() {
        assertEquals(17,merchants.distinctBy { it.name }.size)
        assertTrue(merchants.all { it.category in expenses })
        assertEquals("Shopping",merchantBrand(" Amazon ")!!.category)
        assertEquals("Groceries",merchantBrand("amazon now")!!.category)
        assertEquals(9,creditCards.distinctBy { it.key }.size)
        assertEquals(2,creditCards.count { it.key.startsWith("sapphiro-") })
        val records=List(5) { base.copy(id="trip-$it",payment=if(it%2==0) "UPI" else "Bank") }
        val book=data(records)
        book.validate()
        assertEquals(bank.choice(),book.suggest(base.merchant).payment)
        assertEquals(1,book.paymentSources().count { it.id==bank.id })
        assertEquals(listOf("UPI"),book.quickChoices().filter { it.sourceId==bank.id }.map { it.method })
        assertEquals(1,SourceType.RuPay.section)
        assertEquals(2,SourceType.Debit.section)
    }

    @Test fun purchaseTrackedOnceInBothViews() {
        val purchase = base.copy(sourceId=card.id)
        val secondary = purchase.copy(id="second",payment="Card",amount=13000)
        val refund = purchase.copy(id="refund",kind=Kind.Refund,parent=purchase.id,amount=3000)
        val transfer = base.copy(id="pay",kind=Kind.Transfer,category="Card payment",amount=34000,
            destination=card.id,statement="2026-11-30")
        val book = data(listOf(purchase,secondary,refund,transfer))
        book.validate()
        assertTrue(book.settled(card,card.closedCycle(today)))
        val accounts = book.entries.breakdown(ReportGroup.Accounts,book)
        assertEquals("Axis RuPay",accounts.single().label)
        assertEquals(34000L,accounts.single().spent)
        assertEquals(3,accounts.single().records.size)
        val methods = book.entries.breakdown(ReportGroup.Methods,book)
        assertEquals(listOf(21000L,13000L),methods.map { it.spent })
        assertEquals(34000L,book.entries.sumOf { it.spent() })
        assertEquals(4,book.period(YearMonth.from(today),"Axis").size)
        assertThrows(IllegalArgumentException::class.java) { data(listOf(base.copy(payment="Card"))).validate() }
        assertThrows(IllegalArgumentException::class.java) { data(listOf(transfer.copy(destination=bank.id))).validate() }
    }
    @Test fun cyclesClampAndAdvanceWithoutDateDrift() {
        val feb = card.cycle(YearMonth.of(2028,2))
        assertEquals("2028-02-01",feb.start.toString())
        assertEquals("2028-02-29",feb.end.toString())
        assertEquals("2028-03-15",feb.due.toString())
        val r = visit.copy(frequency=Frequency.Monthly,amount=12000,firstDue="2028-01-31")
        val paid = base.copy(routineId=r.id,occurrence="2028-02-29")
        assertEquals("2028-03-31",r.nextDue(listOf(paid)).toString())
        assertEquals("2028-01-31",r.nextDue(emptyList()).toString())
        assertEquals("2028-02-07",r.copy(frequency=Frequency.Weekly).nextDue(listOf(paid.copy(occurrence=r.firstDue))).toString())
        assertEquals("2029-01-31",r.copy(frequency=Frequency.Yearly).nextDue(listOf(paid.copy(occurrence=r.firstDue))).toString())
        assertEquals(1,data(listOf(base)).dueSoon(today))
        assertEquals(2,data(listOf(base)).copy(routines=listOf(r.copy(firstDue="2026-12-13"))).dueSoon(today))
    }
    @Test fun chartsCompareMatchingDaysAndIncludeNegativeRefunds() {
        val before = listOf(base.copy(day="2026-11-13"),base.copy(day="2026-11-14"))
        val series = spendingSeries(YearMonth.from(today),today,listOf(base.copy(kind=Kind.Refund)),before)
        assertEquals(14,series.now.size)
        assertEquals(-48000L,series.change)
        assertEquals(-24000L,series.floor)
        assertEquals(24000L,series.ceiling)
        val march = spendingSeries(YearMonth.of(2026,3),today,emptyList(),emptyList())
        assertEquals(29,march.before.size)
    }
    @Test fun receiptKeepsOnlyDraftAndDigest() {
        val first = parseReceipt("Paid ₹1,240.50 to Udupi Café via UPI\n12 Dec 2026\nUTR: 9988776655","INR",today)
        assertEquals("Udupi Café",first.merchant)
        assertEquals(124050L,first.amount)
        assertEquals(today.minusDays(1),first.date)
        assertEquals(64,first.reference!!.length)
        val copy = parseReceipt("Paid to Udupi Café\nAmount: Rs. 1240.50\nUPI transaction ID: 9988776655","INR",today)
        assertEquals(first.reference,copy.reference)
        assertEquals(first.amount,copy.amount)
        assertEquals(first.merchant,copy.merchant)
        assertTrue(base.copy(receiptHash=copy.reference).matchesReceipt(base.copy(receiptHash=first.reference,amount=200)))
        assertFalse(base.matchesReceipt(base.copy(amount=250)))
        assertNull(parseReceipt("UTR 123456789012", "INR",today).amount)
        assertNull(parseReceipt("31/02/2026", "INR",today).date)
    }

    @Test fun receiptHeadingsAndIdentifiersCannotBecomeMerchants() {
        for (text in listOf(
            "Total paid INR 240.00\nPaid to Udupi Café",
            "Today\nPaid ₹240 to Udupi Café via UPI",
            "Grand total: ₹240\nMerchant name: Udupi Café",
            "Amount: ₹240\nMerchant ID: SAMPLE\nPayee: Udupi Café",
            "Paid to\nUdupi Café\nTotal ₹240"
        )) {
            val parsed = parseReceipt(text, "INR", today)
            assertEquals(text, "Udupi Café", parsed.merchant)
            assertEquals(text, 24000L, parsed.amount)
        }
        for (text in listOf("Total: ₹240", "Today\nPaid ₹240", "Merchant ID: SAMPLE", "Merchant ID 123", "Payee VPA: sample@bank")) {
            assertEquals(text, "", parseReceipt(text, "INR", today).merchant)
        }
    }

    @Test fun backupCarriesRulesAndOldDataStaysUnassigned() {
        val archive = data(listOf(base.copy(waiting=true))).copy(routines=listOf(visit))
        val pass = "fixture-password".toCharArray()
        assertEquals(archive, Archive.read(Archive.encrypt(archive,pass).inputStream(),pass))
        val old = Json.decodeFromString<Ledger>("""{"prefs":{"currency":"INR"},"entries":[{"category":"Dining out","payment":"UPI","amount":24000}],"limits":[]}""")
        old.validate()
        assertNull(old.entries.single().sourceId)
        assertTrue(old.sources.isEmpty())
        assertEquals(1,archive.pendingRefunds().size)
        val stream = ByteArrayOutputStream()
        Workbook.write(stream,archive,"2026-12")
        ZipInputStream(stream.toByteArray().inputStream()).use { z ->
            while (z.nextEntry != null) if (z.readBytes().decodeToString().contains(bank.name)) return
        }
        fail("Missing account nickname")
    }
}
