package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.ContentScale

@Composable fun Settings(m: JournalModel) {
    val p = m.prefs
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (m.screen) {
            Screen.Categories -> {
                Top("Categories") { m.back() }
                Action("New category", R.drawable.ic_plus, false) { m.panel = Panel.NewCategory }
                p.categories().forEach { name ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Badge(name)
                        Label(name, 17, weight = 600)
                    }
                }
            }
            Screen.Cloud -> CloudScreen(m)
            Screen.Data -> {
                Top("Backup & export") { m.back() }
                CloudEntry(m)
                Heading("Manual backup", 24)
                CardGroup {
                    Option(R.drawable.ic_file_lock2,"Create backup","Choose a password and save location") { m.panel = Panel.Backup }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_folder_open,"Restore backup","Review before replacing your ledger") { m.panel = Panel.Restore }
                }
                Heading("Spreadsheets", 24)
                CardGroup {
                    Option(R.drawable.ic_file_spreadsheet,"Export one month","Excel workbook · unencrypted") {
                        m.files.month = m.month
                        m.panel = Panel.Export
                    }
                }
                Label("Manual files go to a location you choose. Automatic uploads are optional.",15,colors.faint)
            }
            Screen.Appearance -> {
                Top("Appearance") { m.back() }
                val modes = listOf("System","Daylight","Night")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(R.drawable.sunrise,R.drawable.grove).forEachIndexed { i, id ->
                        Column(Modifier.weight(1f).clickable { m.settings(p.copy(theme = modes[i+1])) }) {
                            val shape = RoundedCornerShape(20.dp)
                            Image(painterResource(id),null,Modifier.fillMaxWidth().height(110.dp).clip(shape)
                                .border(2.dp, if (p.theme == modes[i+1]) colors.accent else colors.rule,shape), contentScale = ContentScale.Crop)
                            Label(modes[i+1],modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                Segments(modes,modes.indexOf(p.theme)) { m.settings(p.copy(theme = modes[it])) }
                CardGroup {
                    Option(R.drawable.ic_feather,"Reduce motion","Simplify transitions",p.reduced) { m.settings(p.copy(reduced = !p.reduced)) }
                }
                Heading("Preview",26)
                CardGroup {
                    Label("Spent today", 15, colors.faint)
                    Label(m.label(parseAmount("620",m.code)!!),40, weight = 600)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Badge("Dining out")
                        Label("Dining out", modifier = Modifier.weight(1f))
                        Label(m.label(-parseAmount("240",m.code)!!),17)
                    }
                }
            }
            else -> {
                Top("Settings") { m.back() }
                Heading("Everyday use",24)
                CardGroup {
                    Option(R.drawable.ic_palette,"Appearance",p.theme) { m.go(Screen.Appearance) }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_zap,"Open on keypad","Skip Today on launch",p.quick) { m.settings(p.copy(quick = !p.quick)) }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_vibrate,"Keypad feedback", checked = p.vibration) { m.settings(p.copy(vibration = !p.vibration)) }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_eye_off,"Hide amounts on launch","Tap the total on Today to reveal",p.hide) {
                        m.settings(p.copy(hide = !p.hide)) { m.hidden = !p.hide }
                    }
                }
                Heading("Ledger",24)
                CardGroup {
                    Option(R.drawable.ic_wallet_minimal,"Wallet","Banks, cards and billing cycles") { m.openWallet() }
                    Option(R.drawable.ic_repeat2,"Routines","Shortcuts, renewals and refunds") { m.openWallet(Screen.Plans) }
                    Option(R.drawable.ic_tags,"Categories",p.categories().size.toString() + " expense categories") { m.go(Screen.Categories) }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_folder_lock,"Backup & export","Google sync, encrypted copies and Excel") { m.go(Screen.Data) }
                }
                Label("Currency · " + currencies[p.currency] + " (" + p.currency + ")",15,colors.faint)
                Label("Cointrack 0.3.0",14,colors.faint)
            }
        }
    }
}
