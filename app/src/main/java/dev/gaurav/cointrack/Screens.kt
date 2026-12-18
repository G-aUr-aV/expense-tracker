package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.*

@Composable fun Settings(m: JournalModel, scroll: ScrollState) {
    val p = m.prefs
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(22.dp),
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
                        m.files.month = m.report.month
                        m.panel = Panel.Export
                    }
                }
                Label("Manual files go to a location you choose. Automatic uploads are optional.",15,colors.faint)
            }
            Screen.Appearance -> AppearanceScreen(m)
            else -> {
                Top("Settings") { m.back() }
                AppearanceLink(m)
                Heading("Everyday use", 21)
                CardGroup {
                    Option(R.drawable.ic_zap,"Open on keypad","Skip Today on launch",p.quick, colors.warm) { m.settings(p.copy(quick = !p.quick)) }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_vibrate,"Keypad feedback", checked = p.vibration, tint = colors.secondary) { m.settings(p.copy(vibration = !p.vibration)) }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_eye_off,"Hide amounts on launch","Tap the total on Today to reveal",p.hide, colors.positive) {
                        m.settings(p.copy(hide = !p.hide)) { m.hidden = !p.hide }
                    }
                }
                Heading("Ledger", 21)
                CardGroup {
                    Option(R.drawable.ic_wallet_minimal,"Wallet","Banks, cards and billing cycles", tint = colors.positive) { m.openWallet() }
                    Option(R.drawable.ic_repeat2,"Routines","Shortcuts, renewals and refunds", tint = colors.secondary) { m.openWallet(Screen.Plans) }
                    Option(R.drawable.ic_tags,"Categories",p.categories().size.toString() + " expense categories", tint = colors.rose) { m.go(Screen.Categories) }
                    HorizontalDivider(color = colors.rule)
                    Option(R.drawable.ic_folder_lock,"Backup & export","Google sync, encrypted copies and Excel", tint = colors.warm) { m.go(Screen.Data) }
                }
                Label("Currency · " + currencies[p.currency] + " (" + p.currency + ")",15,colors.faint)
                Label("Cointrack " + BuildConfig.VERSION_NAME,14,colors.faint)
            }
        }
    }
}
