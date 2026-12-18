package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun Welcome(m: JournalModel) {
    var currency by rememberSaveable { mutableStateOf("INR") }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 760.dp && maxWidth > maxHeight
        val scroll = rememberScrollState()
        if (wide) {
            Row(Modifier.widthIn(max = 1120.dp).fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                WelcomePicture(Modifier.weight(1f))
                Column(Modifier.weight(1f).verticalScroll(scroll)) { Setup(m, currency) }
            }
        } else {
            Column(Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(scroll)) {
                WelcomePicture(Modifier.fillMaxWidth())
                Setup(m, currency)
            }
        }
    }
    if (m.panel == Panel.Currency) Sheet(m, "Currency") {
        currencies.forEach { (code, name) ->
            Option(R.drawable.ic_coins, name, code, code == currency) { currency = code; m.back() }
        }
    }
}

@Composable
private fun WelcomePicture(modifier: Modifier) {
    val large = LocalDensity.current.fontScale > 1.35f
    Box(modifier.heightIn(min = 246.dp)) {
        Scene(Modifier.matchParentSize(), pulse = colors.art, wideText = large)
        Column(Modifier.padding(start = 22.dp, top = 22.dp, end = 16.dp, bottom = 30.dp)) {
            Wordmark()
            Spacer(Modifier.height(27.dp))
            Heading("What did\nyou spend\ntoday?", if (large) 25 else 36)
        }
    }
}

@Composable
private fun Setup(m: JournalModel, currency: String) {
    val edition = m.appearance.edition
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 10.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Label("Track purchases on this device. No account required.", 17, colors.faint)
        Spacer(Modifier.height(2.dp))
        Heading("Pick a scene", 21)
        ScenePicker(edition, m::previewScene)
        Spacer(Modifier.height(1.dp))
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surface)
            .clickable(role = Role.Button, onClickLabel = "Choose currency") { m.panel = Panel.Currency }
            .padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Symbol(R.drawable.ic_coins, colors.positive)
            Column(Modifier.weight(1f)) {
                Label("Currency", 14, colors.faint)
                Label(currencies.getValue(currency) + " · " + currency, 17, weight = 700)
            }
            Glyph(R.drawable.ic_chevron_down, 19)
        }
        Label("You can change the scene anytime. The currency stays fixed once you start.", 14, colors.faint)
        if (m.error.isNotEmpty()) Label(m.error, 15, colors.alert)
        Action("Get started", R.drawable.ic_arrow_right, enabled = !m.busy) {
            m.settings(m.prefs.copy(currency = currency, edition = edition.id))
        }
        Action("Restore a backup", R.drawable.ic_folder_open, false) { m.panel = Panel.Restore }
    }
}

@Composable
private fun ScenePicker(selected: Edition, choose: (Edition) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val large = LocalDensity.current.fontScale > 1.3f
        val width = (maxWidth / Edition.entries.size).coerceAtLeast(if (large) 120.dp else 79.dp)
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
            Edition.entries.forEach { edition ->
                val on = selected == edition
                val p = rememberPalette(Appearance(edition))
                Column(Modifier.width(width).clip(MaterialTheme.shapes.medium)
                    .selectable(on, role = Role.RadioButton) { choose(edition) }.padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(64.dp)
                        .then(if (on) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier)) {
                        Scene(Modifier.fillMaxSize().padding(5.dp).clip(CircleShape), p, thumbnail = true)
                        if (on) Box(Modifier.align(Alignment.BottomEnd).size(22.dp).background(colors.accent, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Glyph(R.drawable.ic_check, 15, colors.on)
                        }
                    }
                    Label(edition.label, 13, if (on) colors.accent else colors.text, if (on) 700 else 500, center = true)
                }
            }
        }
    }
}
