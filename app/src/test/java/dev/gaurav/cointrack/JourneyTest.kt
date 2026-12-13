package dev.gaurav.cointrack

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rIN-w390dp-h844dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JourneyTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val model get() = ViewModelProvider(ui.activity)[JournalModel::class.java]
    private fun await(label: String) {
        ui.waitUntil(15000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun tap(name: String) = ui.onNodeWithText(name).performClick()
    private fun icon(name: String) = ui.onNodeWithContentDescription(name).performClick()
    private fun capture(name: String, sheet: Boolean=false) {
        ui.waitForIdle()
        ui.runOnIdle {
            val root = ui.activity.window.decorView
            val image = Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(image)
            root.draw(canvas)
            if(sheet) {
                val window=android.view.inspector.WindowInspector.getGlobalWindowViews().last { it!=root }
                window.draw(canvas)
            }
            val file = File("build/reports/grove/$name.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
    }
    private fun begin() {
        await("Get started")
        ui.onNodeWithText("Get started").performScrollTo().performClick()
        await("A fresh start")
    }

    @Test fun addUndoAndEdit() {
        begin()
        val day = LocalDate.of(2026,12,13)
        val metro = Entry(day = day.toString(), amount = 6000, category = "Transport", payment = "Card", merchant = "Metro", created = 1)
        val groceries = Entry(day = day.toString(), amount = 32000, category = "Groceries", payment = "UPI", created = 2)
        val lunch = Entry(amount = 24000, category = "Dining out", payment = "UPI",
            merchant = "Lunch", pinned = true, day = day.minusDays(1).toString())
        ui.runOnIdle {
            model.today = day
            model.change { insert(listOf(metro,groceries,lunch,lunch.copy(id="month",pinned=false,amount=800000,merchant="Rent",category="Bills"))) }
        }
        await("₹380")
        capture("start")
        icon("Add expense")
        tap("2"); tap("4"); tap("0")
        tap("Groceries")
        tap("Dining out")
        await("Save ₹240")
        capture("entry")
        tap("Save ₹240")
        await("₹620")
        capture("saved")
        tap("Undo")
        await("₹380")
        tap("Repeat Lunch"); tap("Save ₹240")
        await("₹620")
        tap("Lunch")
        tap("Edit entry"); tap("0"); icon("Close")
        ui.onNodeWithText("−₹240").assertExists()
        ui.runOnIdle { Assert.assertEquals(5, model.entries.size) }
    }

    @Test @Config(qualifiers = "en-rIN-w320dp-h560dp-notnight-mdpi", fontScale = 1.5f)
    fun tightLayout() {
        begin()
        icon("Add expense")
        tap("2"); tap("4"); tap("0")
        capture("compact")
        ui.onNodeWithText("Save ₹240").assertIsDisplayed().performClick()
        await("₹240")
    }

    @Test fun reviewRefundAndBudget() {
        begin()
        val day = LocalDate.of(2026,12,13)
        val row = Entry(day = day.toString(), amount = 24000, category = "Dining out", payment = "UPI", merchant = "Lunch")
        ui.runOnIdle {
            model.today = day
            model.month = java.time.YearMonth.from(day)
            model.change {
                save(row)
                save(Limit("Dining out", "2026-12", 20000))
            }
        }
        await("Lunch")
        tap("Budgets")
        await("₹40 over")
        capture("over")
        tap("Review")
        tap("Categories")
        tap("Dining out")
        tap("Lunch")
        ui.onNodeWithText("Record a refund").performScrollTo().performClick()
        tap("6"); tap("0"); tap("Save ₹60")
        await("₹180")
        tap("Budgets")
        await("₹20 left")
        capture("adjusted")
    }

    @Test fun shortcutAndCorrection() {
        begin()
        ui.runOnIdle { model.launchAdd() }
        tap("2"); tap("9"); icon("Backspace"); tap("4"); tap("0")
        tap("UPI"); ui.onAllNodesWithText("Cash").onLast().performClick()
        tap("Save ₹240")
        await("₹240 saved · Cash")
        ui.runOnIdle {
            Assert.assertEquals(24000L, model.entries.single().amount)
            Assert.assertEquals("Cash",model.entries.single().payment)
        }
    }

    @Test fun quickPickWalletAndReport() {
        begin()
        val first = Source(name="HDFC Salary",type=SourceType.Bank)
        val second = Source(name="SBI Daily",type=SourceType.Bank)
        val credit = Source(name="Axis RuPay",type=SourceType.RuPay,closing=5,due=22)
        val lunch = Entry(amount=24000,category="Dining out",payment="UPI",merchant="Udupi Café",sourceId=first.id)
        val metro = lunch.copy(id="train",amount=2400,category="Transport",merchant="Metro",sourceId=credit.id)
        val renewal = Routine(merchant="Studio",category="Leisure",amount=42000,method="Card",sourceId=credit.id,
            frequency=Frequency.Monthly,firstDue=LocalDate.now().toString())
        ui.runOnIdle {
            model.change {
                save(first); save(second); save(credit); save(renewal)
                insert((0..4).map { lunch.copy(id="lunch$it",created=11L+it,sourceId=if (it==0) second.id else first.id) }+metro.copy(created=1))
            }
        }
        await("₹1,224")
        capture("wallet-today")
        icon("Add expense")
        tap("2"); tap("4"); tap("0")
        tap("Merchant")
        tap("Udupi Café")
        await("4 of last 5 visits")
        capture("quick-pick")
        tap("HDFC Salary")
        tap("SBI Daily")
        tap("Udupi Café")
        tap("Metro")
        ui.runOnIdle {
            Assert.assertEquals(second.id,model.draft!!.row.sourceId)
            Assert.assertEquals("Transport",model.draft!!.row.category)
            Assert.assertEquals("240",model.draft!!.raw)
        }
        tap("Save ₹240")
        await("₹1,464")
        tap("Review")
        tap("Accounts")
        capture("accounts")
        tap("SBI Daily")
        await("₹480")
        tap("Metro")
        icon("Close")
        await("₹480")
        icon("Back to report")
        tap("Today")
        tap("Wallet")
        capture("wallet")
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Routines & subscriptions"))
        ui.onNodeWithText("Routines & subscriptions").performScrollTo().performClick()
        await("Log payment")
        capture("upcoming")
        ui.onNodeWithText("Log payment").performScrollTo().performClick()
        tap("Save ₹420")
        await("Undo")
        ui.runOnIdle { Assert.assertEquals(model.today.plusMonths(1),renewal.nextDue(model.entries)) }
        tap("Undo")
        await("Undone")
        ui.runOnIdle { Assert.assertEquals(model.today,renewal.nextDue(model.entries)) }
    }

    @Test fun addCardsSwitchPaymentAndKeepMerchant() {
        begin()
        tap("Add account")
        tap("Credit")
        capture("catalog",true)
        tap("Amazon Pay ICICI Bank Credit Card")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("0042")
        capture("card-details",true)
        ui.onNodeWithText("Add to wallet").performScrollTo().performClick()
        await("Wallet updated")
        tap("Wallet")
        await("•• 0042")
        tap("Debit")
        tap("Add account")
        tap("HDFC Bank")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("1209")
        ui.onNodeWithText("Add to wallet").performScrollTo().performClick()
        await("•• 1209")
        icon("Add expense")
        tap("6");tap("8");tap("4")
        tap("Merchant")
        capture("merchants",true)
        tap("Amazon Now")
        ui.runOnIdle { Assert.assertEquals("Groceries",model.draft!!.row.category) }
        tap("Amazon Pay ICICI")
        tap("Debit")
        tap("HDFC Bank debit")
        tap("Save ₹684")
        await("Undo")
        ui.runOnIdle {
            val entry=model.entries.single()
            Assert.assertEquals("Debit card",entry.payment)
            Assert.assertEquals("Amazon Now",entry.merchant)
            Assert.assertEquals("1209",model.book!!.source(entry.sourceId)?.lastFour)
        }
    }

    @Test fun dualRouteCreditCardAndManualMerchantChoice() {
        begin()
        val bank=Source(name="Axis",type=SourceType.Bank)
        val card=Source(name="CRED IndusInd",type=SourceType.RuPay,product="cred",lastFour="5123",preferred="Card")
        ui.runOnIdle {
            model.change {
                save(bank)
                save(card)
                save(Routine(merchant="Amazon",category="Bills",sourceId=bank.id,method="UPI",rule=true))
            }
        }
        ui.waitUntil(5000) { model.book!!.sources.size==2 }
        icon("Add expense")
        tap("5");tap("9")
        tap("Axis")
        tap("Credit")
        ui.onNodeWithText("RuPay").assertDoesNotExist()
        ui.onAllNodesWithText("UPI").onLast().performClick()
        await("UPI · •• 5123")
        tap("Merchant")
        tap("Amazon")
        ui.runOnIdle {
            Assert.assertEquals("Bills",model.draft!!.row.category)
            Assert.assertEquals(card.choice("UPI"),model.draft!!.row.choice())
        }
        tap("Save ₹59")
        await("Undo")
        await("₹59")
        ui.runOnIdle {
            Assert.assertEquals("UPI",model.entries.single().payment)
            Assert.assertEquals(5900L,model.entries.single().spent())
        }
    }

    @Test fun fullWalletAndBankUpgrade() {
        begin()
        val day=LocalDate.of(2026,12,13)
        val axis=Source(name="Axis Bank",type=SourceType.Bank,preferred="Bank",pinned=true)
        val hdfc=Source(name="HDFC Bank",type=SourceType.Bank,preferred="UPI")
        val cards=creditCards.mapIndexed { i,p ->
            Source(name=p.short,product=p.key,type=if(p.dual) SourceType.RuPay else SourceType.Card,
                lastFour=listOf("0042","3401","6310","8219","7056","2345","9128","6558","5201")[i])
        }
        val rows=listOf("Blinkit","Uber","Amazon","BookMyShow","Rapido","Myntra","Decathlon").mapIndexed { i,name ->
            val source=listOf(axis,cards[1],cards[0],hdfc,cards[2],cards[3],cards[5])[i]
            Entry(amount=listOf(385L, 212, 849, 540, 113, 1780, 2200)[i]*100,
                category=merchantBrand(name)!!.category,merchant=name,sourceId=source.id,
                payment=if(i==0) "Bank" else source.choice().method,day=day.minusDays(if(i<4) 0L else 2L).toString(),
                created=100L-i)
        }
        ui.runOnIdle {
            model.today=day
            model.change { save(axis);save(hdfc);cards.forEach { save(it) };insert(rows) }
        }
        await("₹1,986")
        capture("today-night")
        icon("Add expense")
        tap("6");tap("8");tap("4")
        tap("Merchant")
        tap("Amazon Now")
        await("Axis Bank")
        capture("purchase")
        tap("Axis Bank")
        ui.onAllNodes(hasText("Axis Bank") and isSelectable()).assertCountEquals(1)
        ui.onAllNodes(hasText("HDFC Bank") and isSelectable()).assertCountEquals(1)
        ui.onNodeWithText("Bank").assertDoesNotExist()
        ui.onNodeWithText("RuPay").assertDoesNotExist()
        capture("upi",true)
        tap("Credit")
        capture("cards",true)
        ui.onNodeWithText("Sapphiro Amex").performScrollTo().performClick()
        await("Sapphiro Amex")
        await("Card · •• 6310")
        capture("selected-card")
        tap("Save ₹684")
        await("₹2,670")
        tap("Wallet")
        tap("Credit")
        ui.runOnIdle { model.dismiss() }
        capture("wallet-cards")
        ui.runOnIdle { model.settings(model.prefs.copy(theme="Daylight")) }
        ui.waitUntil(5000) { model.prefs.theme=="Daylight" }
        capture("wallet-day")
        tap("Today")
        capture("today-day")
    }

    @Test fun exceedingRestoreLimitRollsBackAndLedgerIsStillWritable() {
        begin()
        ui.runOnIdle {
            model.change {
                repeat(MAX_SOURCES+1) { save(Source(name="Bank $it",type=SourceType.Bank)) }
            }
        }
        ui.waitUntil(5000) { !model.busy }
        ui.runOnIdle {
            Assert.assertTrue(model.error.contains("250 accounts"))
            model.change { save(Source(name="Everyday",type=SourceType.Bank)) }
        }
        ui.waitUntil(5000) { !model.busy }
        ui.runOnIdle {
            Assert.assertEquals("Everyday",model.book!!.sources.single().name)
            model.refreshDate(LocalDate.of(2026,12,31))
            model.refreshDate(LocalDate.of(2027,1,1))
            Assert.assertEquals("2027-01",model.month.toString())
            model.month = model.month.minusMonths(3)
            model.refreshDate(LocalDate.of(2027,2,1))
            Assert.assertEquals("2026-10",model.month.toString())
        }
    }

    @Test fun calculatorPreservesDraftAndPreviewsBudget() {
        begin()
        val month = LocalDate.now().toString().take(7)
        ui.runOnIdle { model.change { save(Limit("Groceries",month,50000)) } }
        ui.waitUntil(5000) { !model.busy }
        icon("Add expense")
        tap("Merchant");tap("Amazon Now")
        tap("6");tap("8");tap("4")
        await("₹184 over budget after saving")
        icon("Calculator")
        tap("÷");ui.onAllNodesWithText("2").onLast().performClick()
        await("Use ₹342")
        capture("math",true)
        tap("Use ₹342")
        await("₹158 left in budget after saving")
        capture("budget-preview")
        tap("Save ₹342")
        await("Undo")
        ui.runOnIdle {
            Assert.assertEquals(34200L,model.entries.single().amount)
            Assert.assertEquals("Amazon Now",model.entries.single().merchant)
        }
    }

    @Test fun filterWalletAcrossMonthsAndReturnFromPurchase() {
        begin()
        val bank=Source(name="HDFC Bank",type=SourceType.Bank)
        val other=Source(name="Axis Bank",type=SourceType.Bank)
        val row=Entry(amount=36000,merchant="Uber",category="Transport",payment="UPI",sourceId=bank.id)
        ui.runOnIdle {
            model.change {
                save(bank);save(other);save(row)
                save(row.copy(id="earlier",merchant="Rapido",day=LocalDate.parse(row.day).minusMonths(1).toString(),amount=15600))
                save(row.copy(id="other",merchant="Myntra",sourceId=other.id,amount=130000))
            }
        }
        await("Uber")
        tap("Review");icon("Search")
        icon("Filter transactions")
        tap("All months");tap("Largest");tap("All accounts");tap("HDFC Bank")
        capture("filter-options",true)
        tap("Apply filters")
        await("₹516")
        capture("matching")
        tap("Rapido");icon("Close")
        await("₹516")
        ui.onNodeWithText("Myntra").assertDoesNotExist()
        icon("Clear filters")
        await("Myntra")
        ui.onNodeWithText("Rapido").assertDoesNotExist()
        icon("Close search")
        ui.onNodeWithContentDescription("Search").assertIsDisplayed()
    }

    @Test fun sharedPaymentRequiresReviewAndChecksDuplicates() {
        begin()
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT,"Paid ₹240 to Udupi Café via UPI")
        ui.runOnIdle { model.queue { receive(intent.getStringExtra(android.content.Intent.EXTRA_TEXT),null) } }
        await("Save ₹240")
        tap("Save ₹240")
        await("−₹240")
        ui.runOnIdle { model.queue { receive(intent.getStringExtra(android.content.Intent.EXTRA_TEXT),null) } }
        await("Save ₹240")
        tap("Save ₹240")
        await("Already recorded?")
        tap("Keep existing purchase")
        await("−₹240")
        ui.runOnIdle { Assert.assertEquals(1,model.entries.size) }
    }

    @Test fun createBankDuringEntryThenUseWallet() {
        begin()
        icon("Add expense")
        tap("5"); tap("0")
        tap("Add")
        tap("Other bank")
        ui.onNode(hasSetTextAction()).performTextInput("SBI Daily")
        ui.onNodeWithText("Add and use").performScrollTo().performClick()
        ui.waitUntil(5000) { model.panel == null && model.draft?.row?.sourceId != null }
        await("SBI Daily")
        tap("Save ₹50")
        await("₹50 saved · SBI Daily · UPI")
        tap("Wallet")
        ui.runOnIdle {
            val bank = model.book!!.sources.single()
            Assert.assertEquals("SBI Daily",bank.name)
            Assert.assertEquals(bank.id,model.entries.single().sourceId)
        }
        ui.onAllNodesWithText("SBI Daily").onFirst().performClick()
        await("Save expense")
        tap("7"); tap("0")
        tap("Save ₹70")
        await("₹120")
    }

    @Test @Config(qualifiers = "en-rIN-w390dp-h844dp-notnight-mdpi")
    fun dayReportAndStatement() {
        begin()
        val day = LocalDate.of(2026,12,13)
        val bank = Source(name="Salary",type=SourceType.Bank)
        val card = Source(name="Axis RuPay",type=SourceType.RuPay,closing=5,due=22)
        val home = Source(name="Home",type=SourceType.Bank)
        val entries = (0..1).flatMap { offset ->
            listOf(1,2,4,5,7,8,9,11,13).mapIndexed { i, date ->
                val source = listOf(bank,card,home,card)[i%4]
                Entry(day=day.minusMonths(offset.toLong()).withDayOfMonth(date).toString(),
                    amount=(if(offset == 0) listOf(160,690,40,240,935,450,2825,350,60) else listOf(300,200,400,90,530,1205,430,150,495))[i]*100L,
                    merchant=listOf("Udupi Café","Metro","Blue Tokai","Blinkit")[i%4],
                    category=listOf("Dining out","Transport","Coffee","Groceries")[i%4],sourceId=source.id,payment=if (i%4 == 1) "Card" else "UPI")
            }
        }
        ui.runOnIdle {
            model.today = day
            model.month = java.time.YearMonth.from(day)
            model.change { save(bank); save(card); save(home); insert(entries) }
        }
        await("₹60")
        tap("Review")
        tap("Accounts")
        ui.mainClock.advanceTimeBy(550)
        capture("day-report")
        ui.onNode(hasContentDescription("Cumulative spending",substring=true)).performTouchInput { click(androidx.compose.ui.geometry.Offset(width - 3f, center.y)) }
        await("13 December")
        icon("Previous day")
        await("12 December")
        icon("Close")
        tap("Axis RuPay")
        ui.mainClock.advanceTimeBy(550)
        capture("day-drill")
        ui.runOnIdle { model.openWallet() }
        tap("Credit")
        ui.onNodeWithText("Card statements").performScrollTo()
        ui.onAllNodesWithText("Axis RuPay").onLast().performScrollTo().performClick()
        await("Record full bill payment")
        capture("day-statement")
        tap("Record full bill payment")
        tap("9"); tap("3"); tap("0"); tap("Save ₹930")
        await("Payment logged")
        ui.runOnIdle {
            Assert.assertEquals(0L,model.entries.single { it.kind == Kind.Transfer }.spent())
            Assert.assertTrue(model.book!!.settled(card,card.closedCycle(day)))
        }
    }

    @Test fun createAndRemoveMerchantRule() {
        begin()
        tap("Routines")
        tap("New routine")
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Blue Tokai")
        ui.onNodeWithText("Always use these details").performScrollTo().performClick()
        ui.onNodeWithText("Save routine").performScrollTo().performClick()
        await("Routine saved")
        ui.runOnIdle { Assert.assertEquals("Your rule",model.book!!.suggest("blue tokai").reason) }
        tap("Use routine")
        await("Save expense")
        tap("9"); tap("0"); tap("Save ₹90")
        await("₹90 saved · UPI")
        icon("Edit Blue Tokai")
        ui.onNodeWithText("Remove routine").performScrollTo().performClick()
        await("Routine removed")
        ui.runOnIdle {
            Assert.assertTrue(model.book!!.routines.isEmpty())
            Assert.assertEquals("Blue Tokai",model.entries.single().merchant)
        }
    }

    @Test @Config(qualifiers = "en-rIN-w360dp-h720dp-notnight-mdpi")
    fun cloudInDaylight() {
        begin()
        ui.runOnIdle { model.go(Screen.Cloud) }
        await("Connect Google account")
        ui.onNodeWithText("Connect Google account").performScrollTo().assertIsDisplayed()
        capture("day-cloud")
        ui.onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed()
        ui.runOnIdle { model.back() }
        await("Backup & export")
    }

    @Test fun cloudChoicesAreOptIn() {
        begin()
        icon("Settings")
        ui.onNodeWithText("Backup & export").performScrollTo().performClick()
        await("Google Drive & Sheets")
        capture("data")
        tap("Google Drive & Sheets")
        await("Connect Google account")
        capture("cloud")
        val store = CloudStore(ui.activity)
        ui.runOnIdle { store.connect("demo@example.org") }
        await("Connected · Uploads off")
        tap("Encrypted backups")
        await("Enable encrypted backups")
        ui.onNodeWithText("Enable encrypted backups").assertIsNotEnabled()
        ui.runOnIdle { model.back() }
        tap("Monthly spreadsheets")
        await("Enable monthly spreadsheets")
        Assert.assertFalse(store.plan().enabled)
        tap("Enable monthly spreadsheets")
        await("Sync now")
        Assert.assertTrue(store.plan().sheets)
        Assert.assertNull(store.plan().secret)
        capture("queued")
        ui.onNodeWithText("Disconnect this phone").performScrollTo().performClick()
        await("Disconnect")
        tap("Disconnect")
        await("Connect Google account")
        Assert.assertFalse(store.plan().enabled)
    }
}
