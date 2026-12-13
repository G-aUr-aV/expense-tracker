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
    private fun capture(name: String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val root = ui.activity.window.decorView
            val image = Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            root.draw(Canvas(image))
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
        tap("UPI"); tap("Cash")
        tap("Save ₹240")
        await("₹240 saved · Cash")
        ui.runOnIdle {
            Assert.assertEquals(24000L, model.entries.single().amount)
            Assert.assertEquals("Cash",model.entries.single().payment)
        }
    }
}
