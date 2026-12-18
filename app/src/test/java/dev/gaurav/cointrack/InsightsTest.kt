package dev.gaurav.cointrack

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rIN-w390dp-h844dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InsightsTest : NativeFlow() {
    private val day = LocalDate.of(2026, 12, 23)
    private val month = YearMonth.from(day)

    private fun sample() {
        begin()
        val rows = listOf(1, 3, 4, 7, 8, 10, 11, 13, 14, 17, 19, 20, 22, 23).mapIndexed { i, number ->
            Entry(day = day.withDayOfMonth(number).toString(),
                amount = listOf(249, 810, 180, 240, 60, 690, 130, 750, 120, 450, 1560, 89, 299, 515)[i] * 100L,
                merchant = listOf("Blue Tokai", "Blinkit", "Metro", "Udupi Café", "Amazon")[i % 5],
                category = listOf("Coffee", "Groceries", "Transport", "Dining out", "Shopping")[i % 5],
                payment = "UPI")
        }
        val refund = Entry(kind = Kind.Refund, day = "2026-12-15", parent = rows[1].id,
            category = rows[1].category, payment = "UPI", amount = 21000)
        ui.runOnIdle {
            model.today = day
            model.report.month = month
            model.change {
                insert(rows + refund + rows.map { it.copy(id = "old-" + it.id, day = it.day.replace("-12-", "-11-")) })
                save(Limit("Groceries", "2026-12", 180000))
                save(Limit("Transport", "2026-12", 140000))
                save(Limit("Dining out", "2026-12", 200000))
                save(Limit("Coffee", "2026-12", 220000))
            }
        }
        await("₹515")
    }

    @Test fun recapSwipeAndDrillReturnsToTheSamePage() {
        sample()
        tap("Review")
        tap("Recap")
        await("₹5,932")
        ui.waitUntil(5_000) {
            ui.onAllNodesWithTag("scene-coast-true", useUnmergedTree = true).fetchSemanticsNodes().size == 1
        }
        capture("recap")
        tap("Saturday, 19 Dec")
        await("19 December")
        tap("Blue Tokai")
        await("Edit entry")
        icon("Close")
        await("19 December")
        icon("Close")
        tap("See categories")
        await("Where it went")
        await("₹6,142")
        ui.mainClock.advanceTimeBy(750)
        capture("recap-categories")
        tap("Groceries")
        await("₹819")
        icon("Back to report")
        await("Where it went")
        ui.onNodeWithText("Where it went").performTouchInput { swipeLeft() }
        await("Most visited")
        ui.mainClock.advanceTimeBy(750)
        capture("recap-patterns")
        tap("Blue Tokai")
        await("₹2,499")
        icon("Back to report")
        await("Most visited")
        tap("Back to Review")
        await("₹5,932")
        assertEquals(ReportGroup.Entries, model.report.group)
        assertEquals("", model.report.label)
    }

    @Test fun dayDrillAndBackRestoresCalendarWithRefundsAndZeroDays() {
        sample()
        tap("Review")
        capture("trend")
        icon("Spending calendar")
        capture("calendar")
        ui.onNode(hasContentDescription("15 December 2026, 1 entry, −₹210 net spent")).assertIsDisplayed().performClick()
        await("15 December")
        capture("calendar-day", true)
        tap("Refund · Groceries")
        await("Original expense")
        capture("refund-details")
        tap("Original expense")
        await("−₹810")
        capture("purchase-details")
        icon("Close")
        await("Original expense")
        icon("Close")
        await("15 December")
        icon("Next day")
        await("No matching entries on this day.")
        tap("Add for 16 Dec")
        ui.runOnIdle { assertEquals("2026-12-16", model.draft!!.row.day) }
        icon("Close")
        ui.onNodeWithContentDescription("Spending calendar").assertIsSelected()
        icon("Spending trend")
        tap("Categories")
        capture("breakdown")
        tap("Groceries")
        icon("Spending calendar")
        ui.onNode(hasContentDescription("1 December 2026, no entries")).assertExists()
        ui.onNode(hasContentDescription("3 December 2026, 1 entry, ₹810 net spent")).assertExists()
        ui.onNode(hasContentDescription("24 December 2026, no entries")).assertIsNotEnabled()
    }

    @Test fun yearNavigationKeepsTheFilterAndSharesTheSelectedMonthWithBudgets() {
        sample()
        tap("Review")
        tap("December 2026")
        await("Year in view")
        await("₹12,074")
        capture("year", true)
        icon("Previous year")
        await("2025")
        icon("Next year")
        ui.onNode(hasText("Nov") and isSelectable()).performClick()
        await("₹6,142")
        assertEquals(month.minusMonths(1), model.report.month)
        icon("Search")
        ui.onNode(hasSetTextAction()).performTextInput("Groceries")
        await("₹1,029")
        icon("Show chart")
        icon("Spending calendar")
        tap("November 2026")
        ui.onNodeWithText("This month").performScrollTo().performClick()
        await("₹819")
        assertEquals("Groceries", model.report.search)
        tap("Budgets")
        tap("December 2026")
        icon("Next year")
        ui.onNode(hasText("Jan") and isSelectable()).performClick()
        await("January 2027")
        tap("Review")
        ui.onNodeWithContentDescription("Spending calendar").assertIsSelected()
        assertEquals("Groceries", model.report.search)
        tap("January 2027")
        ui.onNodeWithText("This month").performScrollTo().performClick()
        await("₹819")
        tap("Today")
        tap("Dec · ₹5,932")
        await("₹5,932")
        assertFalse(model.report.searching)
        ui.onNodeWithContentDescription("Spending trend").assertIsSelected()
    }

    @Test fun longDayAndReviewKeepTheirScrollPositionsAcrossReceipts() {
        begin()
        val rows = List(60) { i ->
            Entry(day = day.toString(), amount = 100, category = "Coffee", payment = "UPI",
                merchant = "Order ${i + 1}", created = (60 - i).toLong())
        }
        ui.runOnIdle {
            model.today = day
            model.report.month = month
            model.change { insert(rows) }
        }
        await("₹60")
        tap("Review")
        icon("Spending calendar")
        ui.onNodeWithContentDescription("23 December 2026, 60 entries, ₹60 net spent").performClick()
        await("23 December")
        ui.onNode(hasScrollToIndexAction() and hasAnyAncestor(isDialog())).performScrollToIndex(42)
        ui.onNodeWithText("Order 41").assertIsDisplayed().performClick()
        await("Edit entry")
        icon("Close")
        ui.onNodeWithText("Order 41").assertIsDisplayed()
        ui.activity.onBackPressedDispatcher.let { dispatcher -> ui.runOnIdle { dispatcher.onBackPressed() } }
        ui.waitForIdle()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Order 51"))
        tap("Order 51")
        await("Edit entry")
        icon("Close")
        ui.onNodeWithText("Order 51").assertIsDisplayed()
        tap("Today")
        tap("Dec · ₹60")
        ui.onNodeWithText("Net spending").assertIsDisplayed()
    }

    @Test fun spendingLinkUsesTheAccountAndKeepsItsMonthWhileNavigating() {
        begin()
        val card = Source(name = "My card", type = SourceType.Card, lastFour = "4444")
        val first = Entry(day = day.toString(), amount = 20700, merchant = "Lunch", category = "Dining out",
            payment = "Card", sourceId = card.id)
        ui.runOnIdle {
            model.today = day
            model.change {
                save(card)
                insert(listOf(first, first.copy(id = "previous", day = "2026-11-23", merchant = "Coffee shop"),
                    first.copy(id = "unassigned", merchant = "Kiosk", sourceId = null)))
            }
        }
        await("Kiosk")
        tap("Wallet")
        ui.onAllNodesWithText("₹207").onLast().performClick()
        await("Lunch")
        ui.onNodeWithText("Kiosk").assertDoesNotExist()
        icon("Previous month")
        await("Coffee shop")
        tap("Coffee shop")
        icon("Close")
        icon("Back to report")
        await("•• 4444")
        assertEquals(ReportFilters(), model.report.filters)
        tap("My card")
        await("Save expense")
        assertEquals(card.id, model.draft!!.row.sourceId)
    }

    @Test fun hiddenAmountsDoNotReachChartOrAccessibilityTree() {
        sample()
        tap("Spent today")
        tap("Review")
        tap("December 2026")
        await("Year in view")
        ui.onAllNodesWithText("₹", substring = true, useUnmergedTree = true).assertCountEquals(0)
        icon("Close")
        icon("Spending calendar")
        ui.onAllNodes(hasText("₹", substring = true) or hasContentDescription("₹", substring = true),
            useUnmergedTree = true).assertCountEquals(0)
        ui.onNodeWithContentDescription("15 December 2026, 1 entry").performClick()
        await("15 December")
        ui.onAllNodesWithText("₹", substring = true).assertCountEquals(0)
        icon("Close")
        tap("Budgets")
        ui.onAllNodesWithText("₹", substring = true).assertCountEquals(0)
    }

    @Test fun nextMonthHasItsOwnDraftAndUndoRestoresTheScheduledLimit() {
        sample()
        ui.runOnIdle { model.change { save(Limit("Groceries", "2027-01", 230000)) } }
        ui.waitUntil(5000) { !model.busy }
        tap("Budgets")
        tap("Groceries")
        tap("Use ₹1,029")
        ui.onNode(hasSetTextAction()).assertTextContains("1029")
        tap("January 2027")
        ui.onNode(hasSetTextAction()).assertTextContains("2300")
        ui.onNode(hasText("December 2026") and isSelectable()).performClick()
        ui.onNode(hasSetTextAction()).assertTextContains("1029")
        tap("Save limit")
        await("Limit saved")
        assertEquals(102900L, model.book!!.limitsAt("2026-12")["Groceries"])
        assertEquals(230000L, model.book!!.limitsAt("2027-01")["Groceries"])
        tap("Undo")
        await("Undone")
        assertEquals(180000L, model.book!!.limitsAt("2026-12")["Groceries"])
        tap("Groceries")
        ui.onNodeWithText("End limit from December 2026").performScrollTo().performClick()
        await("Budget ended")
        assertNull(model.book!!.limitsAt("2026-12")["Groceries"])
        tap("Undo")
        await("Undone")
        assertEquals(180000L, model.book!!.limitsAt("2026-12")["Groceries"])
    }

    @Test fun budgetPurchaseDrillRespectsMonthAndReturns() {
        sample()
        tap("Budgets")
        capture("budgets")
        tap("Groceries")
        capture("budget-editor", true)
        ui.onNodeWithText("View purchases").performScrollTo().performClick()
        await("Groceries")
        icon("Back to report")
        await("Groceries")
        ui.runOnIdle { assertEquals(Screen.Budgets, model.screen) }
    }

    @Test @Config(qualifiers = "en-rIN-w320dp-h560dp-night-mdpi", fontScale = 2f)
    fun accessibleDailyListOpensDay() {
        sample()
        tap("Review")
        icon("Spending calendar")
        ui.onNodeWithText("Tue, 1 Dec").performScrollTo().assertIsDisplayed().performClick()
        await("1 December")
        ui.onNodeWithText("Blue Tokai").performScrollTo().assertIsDisplayed()
    }
}
