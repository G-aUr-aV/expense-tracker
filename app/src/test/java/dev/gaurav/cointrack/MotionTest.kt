package dev.gaurav.cointrack

import android.graphics.Bitmap
import androidx.compose.ui.test.onAllNodesWithTag
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Run the real save and Undo actions with a controlled Compose frame clock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rIN-w390dp-h844dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MotionTest : NativeFlow() {
    private val record = System.getenv("COINTRACK_MOTION_FRAMES") == "1"

    @Test fun savePlaysOnceAndCanBeSilenced() {
        begin()
        val today = LocalDate.of(2026, 12, 13)
        ui.runOnIdle {
            model.today = today
            model.change {
                insert(listOf(
                    Entry(day = today.toString(), created = 30, amount = 32000, category = "Dining out",
                        merchant = "Udupi Café", payment = "UPI"),
                    Entry(day = today.toString(), created = 10, amount = 6000, category = "Transport",
                        merchant = "Metro", payment = "Card"),
                    Entry(day = "2026-12-12", created = 1, amount = 824000, category = "Bills", payment = "UPI")
                ))
            }
        }
        await("₹380")
        for (edition in Edition.entries) {
            cycle(edition, reduced = false)
            cycle(edition, reduced = true)
        }
    }

    private fun cycle(edition: Edition, reduced: Boolean) {
        ui.runOnIdle {
            model.dismiss()
            model.style { Appearance(edition, DisplayMode.DARK, reduced) }
        }
        ui.waitUntil(5000) {
            !model.busy && ui.onAllNodesWithTag("scene-${edition.id}-true", useUnmergedTree = true)
                .fetchSemanticsNodes().size == 1
        }
        ui.waitForIdle()
        var index = 0
        fun advance(ticks: Int) {
            if (record && !reduced) {
                repeat(ticks) {
                    ui.mainClock.advanceTimeBy(32)
                    writeFrame("motion/${edition.id}/" + index++.toString().padStart(3, '0'))
                }
            } else ui.mainClock.advanceTimeBy(ticks * 32L)
        }

        ui.mainClock.autoAdvance = false
        try {
            advance(24)
            icon("Add expense")
            advance(17)
            for (key in listOf("2", "4", "0")) {
                tap(key)
                advance(9)
            }
            advance(11)
            tap("Save ₹240")
            ui.waitUntil(5000) { model.draft == null && !model.busy }
            advance(17)
            val playing = rightSide(render())
            advance(27)
            val settled = rightSide(render())
            advance(11)
            assertArrayEquals("$edition still animating after 1.4 s", settled, rightSide(render()))
            assertEquals("$edition reduced=$reduced", reduced, playing.contentEquals(settled))
            assertEquals(4, model.entries.size)
            tap("Undo")
            ui.waitUntil(5000) { model.entries.size == 3 && !model.busy }
            advance(22)
        } finally {
            ui.mainClock.autoAdvance = true
        }
        await("₹380")
    }

    // Omit the animated total, status buttons and feedback. Compare only the painting.
    private fun rightSide(image: Bitmap) = IntArray(150 * 135).also {
        image.getPixels(it, 0, 150, 240, 60, 150, 135)
    }
}
