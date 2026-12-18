package dev.gaurav.cointrack

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.*
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/** Same records and routes for every edition. These native frames also drive the offline tour. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rIN-w390dp-h844dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeFlowTest : NativeFlow() {
    private val day = LocalDate.of(2026, 12, 23)

    private fun seed() {
        begin()
        val bank = Source(name = "Axis Bank", type = SourceType.Bank)
        val cards = listOf(2, 0, 3, 5).mapIndexed { i, index ->
            val product = creditCards[index]
            Source(name = product.short, type = SourceType.Card, product = product.key,
                lastFour = listOf("6310", "0042", "8219", "2345")[i])
        }
        val rows = listOf(1,3,4,7,8,10,11,13,14,17,19,20,22,23,23,23,23).mapIndexed { i, number ->
            val merchant = listOf("Blue Tokai", "Blinkit", "Metro", "Udupi Café", "Amazon")[i % 5]
            val category = listOf("Coffee", "Groceries", "Transport", "Dining out", "Shopping")[i % 5]
            val amount = listOf(249,810,180,240,60,690,130,750,120,450,1560,89,299,540,849,212,385)[i] * 100L
            val account = if (i == 13 || i == 16) bank else cards[i % cards.size]
            Entry(day = day.withDayOfMonth(number).toString(), created = i.toLong() + 120, amount = amount,
                merchant = if (i == 15) "Metro" else merchant,
                category = if (i == 15) "Transport" else category, sourceId = account.id,
                payment = account.choice().method)
        }
        val refund = Entry(kind = Kind.Refund, day = "2026-12-15", parent = rows[1].id,
            category = "Groceries", payment = "Card", sourceId = cards[1].id, amount = 21000)
        ui.runOnIdle {
            model.today = day
            model.report.month = YearMonth.from(day)
            model.change {
                insert(listOf(4050, 5780, 6800, 5010, 6720, 8910, 7230, 6980, 7140, 5020).mapIndexed { i, value ->
                    rows[i].copy(id = "sample-$i", day = day.withMonth(i + 1).toString(), amount = value * 100L)
                })
                save(bank)
                cards.forEach { save(it) }
                save(Routine(merchant = "Coffee beans", category = "Coffee", sourceId = bank.id, method = "UPI",
                    amount = 48000, frequency = Frequency.Monthly, firstDue = "2027-01-06"))
                save(Routine(merchant = "Airport metro", category = "Transport", sourceId = cards[3].id,
                    method = "Card", amount = 21200))
                insert(rows + refund + rows.take(13).map { it.copy(id = "before-" + it.id, day = it.day.replace("-12-", "-11-")) })
                save(Limit("Groceries", "2026-12", 180000))
                save(Limit("Transport", "2026-12", 170000))
                save(Limit("Dining out", "2026-12", 200000))
                save(Limit("Coffee", "2026-12", 220000))
            }
        }
        await("₹1,986")
        model.book!!.validate()
    }

    private fun frame(place: String, picture: Boolean = false) {
        val palette = model.appearance.palette(systemDark())
        val filename = "tour-${palette.edition.id}-${model.appearance.mode.key}-$place"
        if (picture) ui.waitUntil(5000) {
            ui.onAllNodesWithTag("scene-${palette.edition.id}-${palette.night}", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        ui.waitForIdle()
        val bitmap = writeFrame(filename, sheet = model.panel != null)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        fun present(role: String, expected: Color) {
            val rgb = expected.toArgb()
            assertTrue("$filename lacks $role", pixels.count { it == rgb } > 100)
        }
        if (model.panel == Panel.Payment) present("divider", palette.rule)
        else present("canvas", palette.paper)
        present("surface", palette.surface)
        if (place == "backup" || place == "receipt") {
            present("action tile", palette.soft)
        } else present("action", palette.accent)
        if (place == "receipt") {
            present("refund tile", palette.tint(palette.positive))
            present("repeat tile", palette.tint(palette.secondary))
            present("pin tile", palette.tint(palette.warm))
            present("reflection tile", palette.tint(palette.rose))
        }
        present("text", palette.text)
    }

    @Test fun everyEditionFlowsThroughEveryPrimaryDestination() {
        seed()
        val untouched = model.entries
        val modes = listOf(DisplayMode.DARK, DisplayMode.LIGHT, DisplayMode.BLACK)
        for (mode in modes) {
            for (edition in Edition.entries) {
                ui.runOnIdle { model.style { Appearance(edition, mode, reduced = true) } }
                ui.waitUntil(5000) { !model.busy }
                frame("today", picture = true)
                tap("Blinkit")
                frame("receipt")
                icon("Close")
                icon("Add expense")
                tap("2"); tap("4"); tap("0")
                tap("Groceries"); tap("Dining out")
                frame("entry", picture = true)
                tap("Axis Bank")
                tap("Credit")
                frame("payment")
                ui.onNodeWithText("Axis MY ZONE").performScrollTo().performClick()
                assertEquals("240", model.draft!!.raw)
                icon("Close")
                tap("Review")
                frame("review")
                icon("Spending calendar")
                frame("calendar")
                tap("December 2026")
                frame("year")
                icon("Close")
                icon("Spending trend")
                tap("Recap")
                frame("recap", picture = true)
                tap("See categories")
                frame("categories")
                tap("See patterns")
                frame("patterns")
                icon("Close recap")
                tap("Wallet")
                tap("Credit")
                frame("wallet")
                ui.onNodeWithText("Routines & subscriptions").performScrollTo().performClick()
                frame("routines")
                icon("Close")
                tap("Budgets")
                frame("budgets")
                tap("Today")
                icon("Settings")
                frame("settings")
                ui.onNodeWithText("Backup & export").performScrollTo().performClick()
                frame("backup")
                tap("Google Drive & Sheets")
                frame("cloud")
                icon("Close")
                icon("Close")
                icon("Close")
                assertEquals(untouched, model.entries)
            }
        }
        // Feed the tour directly from the running app. No second theme list or Kotlin source parser.
        File("build/reports/grove/postcards.json").writeText(buildJsonObject {
            put("version", BuildConfig.VERSION_NAME)
            putJsonObject("editions") { Edition.entries.forEach { put(it.id, it.label) } }
            putJsonObject("modes") { modes.forEach { put(it.key, it.label) } }
        }.toString())
    }
}
