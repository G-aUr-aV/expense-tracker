package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun AppearanceScreen(m: JournalModel) {
    val choice = m.appearance
    val today = remember(m.entries, m.today) {
        val day = m.today.toString()
        m.entries.sumOf { if (it.day == day) it.spent() else 0L }
    }
    Top("Appearance") { m.back() }
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).heightIn(min = 154.dp)) {
        Scene(Modifier.matchParentSize(), fade = false, pulse = colors.art,
            wideText = m.label(today).length > 7)
        Column(Modifier.padding(18.dp).align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label("Spent today", 15, weight = 600)
            AmountTitle(m.label(today), 40)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(colors.accent, colors.secondary, colors.positive, colors.warm, colors.rose).forEach {
                    Box(Modifier.size(13.dp).background(it, CircleShape))
                }
            }
        }
    }
    Heading("Display", 21)
    SelectionGrid(DisplayMode.entries) { mode ->
        val on = choice.mode == mode
        val icon = when (mode) {
            DisplayMode.SYSTEM -> R.drawable.ic_smartphone
            DisplayMode.LIGHT -> R.drawable.ic_sun
            DisplayMode.DARK -> R.drawable.ic_night
            DisplayMode.BLACK -> R.drawable.ic_eclipse
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(MaterialTheme.shapes.medium)
                .background(if (on) colors.soft else colors.surface)
                .selectable(on, role = Role.RadioButton) { m.style { it.copy(mode = mode) } }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Glyph(if (on) R.drawable.ic_circle_check else icon, 20, if (on) colors.accent else colors.faint)
            Label(mode.label, 15, if (on) colors.accent else colors.text, if (on) 700 else 600)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Theme", 21)
        Glyph(R.drawable.ic_palette, 20, colors.secondary)
    }
    SelectionGrid(Edition.entries) { editor ->
        ThemeTile(editor, choice) { m.style { it.copy(edition = editor) } }
    }
    CardGroup {
        Option(R.drawable.ic_feather, "Reduce motion", "Keep transitions and artwork still", choice.reduced) {
            m.style { it.copy(reduced = !it.reduced) }
        }
    }
}

@Composable
private fun <T> SelectionGrid(entries: List<T>, item: @Composable (T) -> Unit) {
    val large = LocalDensity.current.fontScale >= 1.6f
    val columns = if (large) 1 else 2
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { value -> Box(Modifier.weight(1f)) { item(value) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ThemeTile(edition: Edition, choice: Appearance, choose: () -> Unit) {
    val palette = rememberPalette(choice.copy(edition = edition))
    val active = choice.edition == edition
    val shape = MaterialTheme.shapes.medium
    Column(
        Modifier.fillMaxWidth().clip(shape).background(palette.surface)
            .then(if (active) Modifier.border(2.dp, colors.accent, shape) else Modifier)
            .selectable(active, role = Role.RadioButton, onClick = choose)
    ) {
        Scene(Modifier.fillMaxWidth().aspectRatio(2.1f), palette, thumbnail = true)
        Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp).heightIn(min = 22.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Label(edition.label, 15, palette.text, 700, Modifier.weight(1f))
            if (active) ThemeCheck(palette)
        }
    }
}

@Composable
internal fun ThemeCheck(palette: Palette, modifier: Modifier = Modifier) {
    Box(modifier.size(22.dp).background(palette.accent, CircleShape), contentAlignment = Alignment.Center) {
        Glyph(R.drawable.ic_check, 16, palette.on)
    }
}

@Composable
internal fun AppearanceLink(m: JournalModel) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surface)
        .clickable(role = Role.Button) { m.go(Screen.Appearance) }.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Scene(Modifier.size(88.dp, 62.dp).clip(MaterialTheme.shapes.small), thumbnail = true)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Label("Appearance", 17, weight = 700)
            Label("${m.appearance.edition.label} · ${m.appearance.mode.label}", 14, colors.faint)
        }
        Glyph(R.drawable.ic_chevron_right, 19, colors.faint)
    }
}
