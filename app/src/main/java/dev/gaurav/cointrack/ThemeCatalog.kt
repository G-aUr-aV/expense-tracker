package dev.gaurav.cointrack

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Keep the original preference values so 0.1–0.5 ledgers and backups retain their mode. */
enum class DisplayMode(val key: String, val label: String) {
    SYSTEM("System", "System"),
    LIGHT("Daylight", "Light"),
    DARK("Night", "Dark"),
    BLACK("Black", "Pure black");

    fun isDark(systemDark: Boolean) = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK, BLACK -> true
    }
}

@Immutable
data class Appearance(
    val edition: Edition = Edition.COAST,
    val mode: DisplayMode = DisplayMode.SYSTEM,
    val reduced: Boolean = false
) {
    fun palette(systemDark: Boolean) = Palette(edition, mode.isDark(systemDark), mode == DisplayMode.BLACK, reduced)
}

fun Preferences.appearance() = Appearance(
    Edition.entries.find { it.id == edition } ?: Edition.COAST,
    DisplayMode.entries.find { it.key == theme } ?: DisplayMode.SYSTEM,
    reduced
)

enum class Landscape(@DrawableRes val day: Int, @DrawableRes val night: Int, val effect: Effect) {
    TRAM(R.drawable.coast_day, R.drawable.coast_night, Effect.GLOW),
    WINTER(R.drawable.christmas_day, R.drawable.christmas_night, Effect.SNOW),
    POND(R.drawable.koi_day, R.drawable.koi_night, Effect.RIPPLE),
    PLANET(R.drawable.orbit_day, R.drawable.orbit_night, Effect.METEOR);
    fun image(isNight: Boolean) = if (isNight) night else day
}

enum class Effect { GLOW, SNOW, RIPPLE, METEOR }

/** One entry owns both light and dark. A scene can be reused by any number of palettes. */
enum class Edition(
    val id: String,
    val label: String,
    val scene: Landscape,
    val day: Inks,
    val night: Inks
) {
    COAST("coast", "Coast", Landscape.TRAM,
        Inks(0xF5F7FF, 0x162343, 0xFFFFFF, 0x234DA8, 0x6942AB, 0x006654, 0xA13E22, 0x993567),
        Inks(0x10142B, 0xFFF9F1, 0x1C2340, 0xFFCF66, 0xC1B2FF, 0x81E4D0, 0xFFA384, 0xFF9EC5)),
    CHRISTMAS("christmas", "Christmas", Landscape.WINTER,
        Inks(0xF8FAF4, 0x112F2B, 0xFFFFFF, 0xA12334, 0x20628D, 0x08614C, 0x8E4F0D, 0x96325B),
        Inks(0x081F20, 0xFFF9E8, 0x153333, 0xFF9D9E, 0xA2D4FF, 0x80EAC2, 0xFFCF7C, 0xFFB2DF)),
    KOI("koi", "Koi", Landscape.POND,
        Inks(0xF0FAF8, 0x102F3A, 0xFFFFFF, 0x00645D, 0x2A5799, 0x296219, 0x9E441E, 0xAB285A),
        Inks(0x081C2A, 0xEDFCFF, 0x122F40, 0x6AEED6, 0xA4CFFF, 0xC4EB8E, 0xFFBA81, 0xFFAFC7)),
    ORBIT("orbit", "Orbit", Landscape.PLANET,
        Inks(0xFAF4FF, 0x2F1945, 0xFFFFFF, 0x6826B3, 0x3048AF, 0x00665F, 0xA43819, 0xA52365),
        Inks(0x180F30, 0xFFFAFF, 0x2F1F48, 0xFFACCF, 0xC3ACFF, 0x73EBD1, 0xFFB580, 0xFFA0B5));
}

@Immutable
data class Inks(
    val canvas: Int, val ink: Int, val panel: Int, val action: Int,
    val secondary: Int, val positive: Int, val warm: Int, val rose: Int
)

private fun rgb(value: Int) = Color(value or 0xFF000000.toInt())

/** A complete, immutable set of roles shared by Compose and Android services. */
@Immutable
class Palette(
    val edition: Edition,
    val night: Boolean,
    val black: Boolean = false,
    val reduced: Boolean = false
) {
    private val inks = if (night) edition.night else edition.day
    val art = edition.scene.image(night)
    val sky = rgb(inks.canvas)
    val paper = if (black) Color.Black else sky
    val text = rgb(inks.ink)
    val surface = if (black) lerp(Color.Black, rgb(inks.panel), .74f) else rgb(inks.panel)
    val raised = lerp(surface, text, if (night) .085f else .055f)
    val accent = rgb(inks.action)
    val secondary = rgb(inks.secondary)
    val positive = rgb(inks.positive)
    val warm = rgb(inks.warm)
    val rose = rgb(inks.rose)
    val on = if (night) rgb(inks.canvas) else Color.White
    val faint = lerp(paper, text, if (night) .78f else .74f)
    val rule = lerp(surface, text, if (night) .14f else .15f)
    val outline = lerp(surface, text, .6f)
    val alert = rgb(if (night) 0xFF9F99 else 0xA02021)
    val onAlert = if (night) rgb(0x410009) else Color.White
    val soft = tint(accent)
    val chart = listOf(accent, positive, warm, secondary, rose)

    fun tint(color: Color) = lerp(surface, color, if (night) .18f else .11f)
    fun duration(millis: Int) = if (reduced) 0 else millis
}
