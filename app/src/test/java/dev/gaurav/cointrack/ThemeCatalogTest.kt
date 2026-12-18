package dev.gaurav.cointrack

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class ThemeCatalogTest {
    @Test fun stableKeysAndLegacyModes() {
        assertEquals(Edition.entries.size, Edition.entries.map { it.id }.distinct().size)
        assertEquals(Edition.entries.size, Edition.entries.map { it.label }.distinct().size)
        assertTrue(Edition.entries.all { it.id.matches(Regex("[a-z][a-z0-9_-]{0,39}")) })
        assertEquals(Appearance(), Preferences().appearance())
        assertEquals(Edition.COAST, Preferences(edition = "retired-id").appearance().edition)
        assertEquals(DisplayMode.DARK, Preferences(theme = "Night").appearance().mode)
        assertEquals(DisplayMode.LIGHT, Preferences(theme = "Daylight").appearance().mode)
        assertEquals(DisplayMode.SYSTEM, Preferences(theme = "System").appearance().mode)
        for (edition in Edition.entries) {
            assertNotEquals(edition.scene.day, edition.scene.night)
            for (mode in DisplayMode.entries) {
                val prefs = Preferences(theme = mode.key, edition = edition.id, reduced = true)
                assertEquals(Appearance(edition, mode, true), prefs.appearance())
                for (dark in listOf(false, true)) {
                    val p = prefs.appearance().palette(dark)
                    assertEquals(if (mode == DisplayMode.SYSTEM) dark else mode != DisplayMode.LIGHT, p.night)
                    assertEquals(edition.scene.image(p.night), p.art)
                    assertEquals(0, p.duration(380))
                    assertEquals(mode == DisplayMode.BLACK, p.paper == Color.Black)
                    assertEquals(p.accent, p.scheme().primary)
                    assertEquals(p.text, p.scheme().onSurface)
                }
            }
        }
    }

    @Test fun android15NavigationContrastOnlyAdaptsForMismatchedButtonBars() {
        for (edition in Edition.entries) for (mode in DisplayMode.entries) for (systemNight in listOf(false, true)) {
            val palette = Appearance(edition, mode).palette(systemNight)
            assertNull(palette.buttonBar(35, systemNight, 0, 0, 0))
            assertNull(palette.buttonBar(34, systemNight, 0, 0, 96))
            assertNull(palette.buttonBar(36, systemNight, 0, 0, 96))
            val bar = palette.buttonBar(35, systemNight, 0, 0, 96)
            assertEquals(palette.night != systemNight, bar != null)
            if (bar != null) {
                assertEquals(bar.copy(left = 96, bottom = 0), palette.buttonBar(35, systemNight, 96, 0, 0))
                assertEquals(bar.copy(right = 96, bottom = 0), palette.buttonBar(35, systemNight, 0, 96, 0))
            }
            // Foregrounds sampled from three-button navigation on the API 35 AOSP image.
            val foreground = if (systemNight) Color(0xFFC5C6D0) else Color(0xFF45464F)
            val background = bar?.color ?: palette.paper
            val a = foreground.luminance()
            val b = background.luminance()
            val ratio = (maxOf(a,b) + .05f) / (minOf(a,b) + .05f)
            assertTrue("$edition $mode device night=$systemNight, navigation button $ratio", ratio >= 3f)
        }
    }

    @Test fun allThemeRolesHaveReadableForegroundsIncludingCharts() {
        val errors = mutableListOf<String>()
        for (edition in Edition.entries) for (mode in listOf(DisplayMode.LIGHT, DisplayMode.DARK, DisplayMode.BLACK)) {
            val p = Appearance(edition, mode).palette(false)
            fun check(label: String, fg: Color, bg: Color, minimum: Float = 4.5f) {
                val a = fg.luminance()
                val b = bg.luminance()
                val ratio = (maxOf(a,b) + .05f) / (minOf(a,b) + .05f)
                if (ratio < minimum) errors.add("$edition $mode $label $ratio")
            }
            val surfaces = mapOf("paper" to p.paper, "surface" to p.surface)
            val accents = mapOf("action" to p.accent, "secondary" to p.secondary, "positive" to p.positive,
                "rose" to p.rose, "warm" to p.warm, "error" to p.alert)
            for ((surface, base) in surfaces) {
                check("text on $surface", p.text, base)
                check("secondary text on $surface", p.faint, base)
                for ((role, ink) in accents) check("$role on $surface", ink, base)
            }
            for ((role, ink) in accents) {
                check("$role icon", ink, p.tint(ink), 3f)
                check("text on $role container", p.text, p.tint(ink))
            }
            check("action on soft", p.accent, p.soft)
            check("secondary on tint", p.secondary, p.tint(p.secondary))
            check("secondary text on soft", p.faint, p.soft)
            check("outline on surface", p.outline, p.surface, 3f)
            check("outline on paper", p.outline, p.paper, 3f)
            check("action on raised", p.accent, p.raised)
            check("text on raised", p.text, p.raised)
            check("tertiary on tint", p.positive, p.tint(p.positive))
            check("button label", p.on, p.accent)
            check("secondary label", p.on, p.secondary)
            check("positive label", p.on, p.positive)
            check("alert label", p.onAlert, p.alert)
            check("inactive tab", p.faint, p.raised)
            for (tone in listOf(p.accent, p.positive)) {
                check("calendar high", p.on, lerp(p.surface, tone, .93f))
                check("calendar low", p.text, lerp(p.surface, tone, .32f))
            }
        }
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }
}
