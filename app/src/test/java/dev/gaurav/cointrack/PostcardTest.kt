package dev.gaurav.cointrack

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.*
import androidx.room.Room
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rIN-w390dp-h844dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PostcardTest : NativeFlow() {
    private val sunday = LocalDate.of(2026, 12, 13)

    private fun fixture() {
        begin()
        val day = sunday.toString()
        ui.runOnIdle {
            model.today = sunday
            model.report.month = java.time.YearMonth.from(sunday)
            model.change {
                insert(listOf(
                    Entry(day = day, created = 40, amount = 38500, category = "Groceries", merchant = "Blinkit", payment = "UPI"),
                    Entry(day = day, created = 30, amount = 21200, category = "Transport", merchant = "Metro", payment = "Card"),
                    Entry(day = day, created = 20, amount = 84900, category = "Shopping", merchant = "Amazon", payment = "Card"),
                    Entry(day = day, created = 10, amount = 54000, category = "Dining out", merchant = "Udupi Café", payment = "UPI"),
                    Entry(day = sunday.minusDays(2).toString(), amount = 409300, category = "Bills", payment = "UPI")
                ))
            }
        }
        await("₹1,986")
    }

    private fun stored(): Ledger {
        val db = Room.databaseBuilder(ui.activity.application, Accounts::class.java, "cointrack.db")
            .allowMainThreadQueries().build()
        return try { db.dao().snapshot() } finally { db.close() }
    }

    private fun waitGallery(edition: Edition, night: Boolean) {
        val marks = Edition.entries.map { "tile-${it.id}-$night" } + "scene-${edition.id}-$night"
        ui.waitUntil(10_000) {
            !model.busy && model.appearance.edition == edition && marks.all {
                ui.onAllNodesWithTag(it, useUnmergedTree = true).fetchSemanticsNodes().size == 1
            }
        }
        ui.onNodeWithText(edition.label).assertIsSelected()
    }

    @Test fun catalogUpdatesOpenPreviewsThenReopensWithoutChangingTheLedger() {
        fixture()
        val entries = model.entries
        icon("Settings")
        capture("settings")
        tap("Appearance")
        waitGallery(Edition.COAST, true)
        for (mode in listOf(DisplayMode.LIGHT, DisplayMode.DARK, DisplayMode.BLACK)) {
            ui.onNodeWithText(mode.label).performScrollTo().performClick()
            for (edition in Edition.entries) {
                ui.onNodeWithText(edition.label).performScrollTo().performClick()
                waitGallery(edition, mode != DisplayMode.LIGHT)
                assertEquals(mode, model.appearance.mode)
                capture("gallery-${edition.id}-${mode.key}")
                icon("Close")
                icon("Close")
                ui.runOnIdle {
                    assertEquals("Return from $edition $mode", Screen.Today, model.screen)
                    assertEquals("Fixture day for $edition $mode", sunday, model.homeDate)
                }
                await("₹1,986")
                capture("home-${edition.id}-${mode.key}")
                icon("Settings")
                tap("Appearance")
                waitGallery(edition, mode != DisplayMode.LIGHT)
            }
        }
        val final = Edition.entries.last()
        // No idle frames between choices. Only the last requested combination should win.
        ui.runOnIdle {
            model.style { it.copy(edition = Edition.COAST, mode = DisplayMode.LIGHT) }
            model.style { it.copy(mode = DisplayMode.SYSTEM) }
            model.style { it.copy(edition = final, reduced = true) }
        }
        waitGallery(final, true)
        val saved = stored()
        assertEquals(Appearance(final, DisplayMode.SYSTEM, reduced = true), saved.prefs.appearance())
        assertEquals(entries, saved.entries)
        ui.activityRule.scenario.recreate()
        waitGallery(final, true)
        ui.onNodeWithText("Reduce motion").assertIsOn()
    }

    @Test fun thumbnailRingLeavesTheCheckmarkVisible() {
        await("Get started")
        for (edition in listOf(Edition.COAST, Edition.CHRISTMAS)) {
            tap(edition.label)
            waitGallery(edition, true)
            val badge = ui.onNodeWithTag("selected-scene", useUnmergedTree = true).fetchSemanticsNode()
            val center = badge.boundsInWindow.center
            val accent = model.appearance.palette(systemDark()).accent.luminance()
            val bitmap = render()
            // The ring can overlap the tick's rising arm. Check its length in this mdpi fixture.
            val visible = (1..6).count { x ->
                (-6..2).any { y ->
                    val ink = Color(bitmap.getPixel(center.x.toInt() + x, center.y.toInt() + y)).luminance()
                    (maxOf(ink, accent) + .05f) / (minOf(ink, accent) + .05f) >= 3f
                }
            }
            assertTrue("$edition only $visible columns of the checkmark are visible", visible >= 4)
        }
    }

    @Test fun chooseSceneBeforeCreatingLedgerAndHideWhileUndoIsAvailable() {
        await("Get started")
        waitGallery(Edition.COAST, true)
        capture("welcome")
        tap("Christmas")
        waitGallery(Edition.CHRISTMAS, true)
        capture("welcome-winter")
        assertTrue(stored().prefs.currency.isEmpty())
        ui.onNodeWithText("Get started").performScrollTo().performClick()
        await("A fresh start")
        capture("empty-winter")
        assertEquals("christmas", stored().prefs.edition)
        icon("Add expense")
        tap("2"); tap("4"); tap("0")
        tap("Save ₹240")
        await("₹240 saved · UPI")
        tap("Spent today")
        await("Saved")
        ui.onAllNodesWithText("₹", substring = true).assertCountEquals(0)
        tap("Undo")
        await("A fresh start")
        assertTrue(stored().entries.isEmpty())
    }

    @Test fun addAccountRemainsWithinReachAfterTheFirstPurchase() {
        fixture()
        ui.onNodeWithText("Add account").performScrollTo().performClick()
        await("Add bank or card")
        icon("Close")
        ui.onNodeWithText("Wallet").performTouchInput { longClick() }
        await("Add bank or card")
        assertEquals(Screen.Today, model.screen)
        icon("Close")
        tap("Today")
        ui.onNodeWithText("Spent today").assertIsDisplayed()
        assertEquals(5, stored().entries.size)
    }

    @Test fun earlierDayAddRepeatCancelAndUndoKeepTheDate() {
        fixture()
        ui.onNodeWithContentDescription("Friday, 11 December 2026, has entries").performClick()
        await("₹4,093")
        icon("Add expense")
        tap("7")
        assertEquals("2026-12-11", model.draft!!.row.day)
        icon("Close")
        assertEquals(5, stored().entries.size)
        tap("Repeat Blinkit")
        tap("Save ₹385")
        await("₹4,478")
        assertEquals("2026-12-11", stored().entries.first { it.created > 40 && it.merchant == "Blinkit" }.day)
        tap("Undo")
        await("₹4,093")
        tap("Back to today")
        await("₹1,986")
        assertEquals(5, stored().entries.size)
    }

    @Test fun changeDateDialogAndPrivacyDoNotExposeSavedAmounts() {
        fixture()
        tap("Sun, 13 Dec")
        ui.onNodeWithText("Cancel").assertIsDisplayed().performClick()
        tap("Spent today")
        ui.onNodeWithText("₹1,986").assertDoesNotExist()
        ui.onNodeWithText("−₹212").assertDoesNotExist()
        icon("Settings")
        tap("Appearance")
        ui.onNodeWithText("₹1,986").assertDoesNotExist()
        icon("Close")
        icon("Close")
        tap("Spent today")
        await("₹1,986")
    }

    @Test @Config(qualifiers = "en-rIN-w320dp-h560dp-night-mdpi", fontScale = 2f)
    fun narrowWithLargeFont() {
        fixture()
        capture("compact-home")
        icon("Add expense")
        tap("2"); tap("4"); tap("0")
        capture("compact-draft")
        ui.onNodeWithText("Save ₹240").assertIsDisplayed().performClick()
        await("₹2,226")
        ui.onNodeWithText("Undo").assertIsDisplayed().performClick()
        await("₹1,986")
        icon("Settings")
        tap("Appearance")
        ui.onNodeWithText("Christmas").performScrollTo().performClick()
        waitGallery(Edition.CHRISTMAS, true)
        capture("compact-appearance")
    }

    @Test @Config(qualifiers = "en-rIN-w1024dp-h768dp-notnight-mdpi")
    fun landscapeRailAndKeypad() {
        fixture()
        capture("wide-home")
        icon("Add expense")
        tap("2"); tap("4"); tap("0")
        capture("wide-draft")
        ui.onNodeWithText("Save ₹240").assertIsDisplayed().performClick()
        await("₹2,226")
        ui.onNodeWithText("−₹240").assertIsDisplayed()
    }
}
