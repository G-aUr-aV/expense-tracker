package dev.gaurav.cointrack

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Measure actual composited pixels without the foreground glyphs obscuring the background. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rIN-w390dp-h844dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Queue the four simultaneous bitmap completions on the test clock. An unconfined
// continuation can re-enter the composition on a decoder thread during a palette swap.
class ArtworkTest : NativeFlow(StandardTestDispatcher()) {
    @Test fun textZonesStayReadableOverDayAndNightArt() {
        begin()
        val active = mutableStateOf(Appearance().palette(true))
        ui.runOnIdle {
            ui.activity.setContent {
                CointrackTheme(active.value) {
                    Column {
                        Scene(Modifier.size(390.dp, 225.dp))
                        Scene(Modifier.size(390.dp, 193.dp))
                        Scene(Modifier.size(390.dp, 225.dp), wideText = true)
                        Scene(Modifier.size(320.dp, 174.dp), wideText = true)
                    }
                }
            }
        }
        val problems = mutableListOf<String>()
        // The second pass revisits pictures evicted by the 12 MiB cache.
        repeat(2) {
            for (edition in Edition.entries) for (dark in listOf(true, false)) {
                val palette = Appearance(edition).palette(dark)
                ui.runOnIdle { active.value = palette }
                val tag = "scene-${edition.id}-$dark"
                try {
                    ui.waitUntil(5000) {
                        ui.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size == 4
                    }
                } catch (timeout: ComposeTimeoutException) {
                    throw AssertionError("$tag failed to load: " + ui.onRoot(useUnmergedTree = true).printToString(), timeout)
                }
                val image = render()
                fun check(label: String, first: Int, last: Int, end: Int, threshold: Float, ink: Color = palette.text) {
                    val fg = ink.luminance()
                    var worst = Float.MAX_VALUE
                    for (y in first..last step 2) for (x in 20..end step 2) {
                        val bg = Color(image.getPixel(x, y)).luminance()
                        worst = minOf(worst, (maxOf(bg, fg) + .05f) / (minOf(bg, fg) + .05f))
                    }
                    if (worst < threshold) problems.add("$edition dark=$dark $label $worst < $threshold")
                }
                check("Today labels", 12, 92, 165, 4.5f)
                check("Today amount", 99, 161, 218, 3f)
                check("Entry type", 235, 281, 162, 4.5f)
                check("Draft", 300, 378, 214, 3f)
                check("Empty draft", 302, 375, 102, 3f, palette.faint)
                check("Long totals", 517, 575, 370, 3f)
                check("Compact labels", 657, 713, 224, 4.5f)
                check("Compact totals", 719, 787, 300, 3f)
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
