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
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class Transfer {
    var password = CharArray(0)
    var preview: Ledger? by mutableStateOf(null)
    var month: YearMonth by mutableStateOf(YearMonth.now())
    fun clear() {
        password.fill(' ')
        password = CharArray(0)
        preview = null
    }
}

private fun JournalModel.fileAction(uri: Uri?, restore: Boolean = false, export: Boolean = false) {
    if (uri == null || busy) { files.clear(); return }
    val data = book ?: return
    val month = files.month.toString()
    val password = files.password
    files.password = CharArray(0)
    busy = true
    error = ""
    viewModelScope.launch {
        try {
            val copy = withContext(Dispatchers.IO) {
                val resolver = getApplication<android.app.Application>().contentResolver
                if (restore) {
                    requireNotNull(resolver.openInputStream(uri)).use { Archive.read(it, password) }
                } else {
                    val payload = if (!export) Archive.encrypt(data, password) else null
                    requireNotNull(resolver.openOutputStream(uri,"wt")).use {
                        if (payload != null) it.write(payload) else Workbook.write(it,data,month)
                    }
                    null
                }
            }
            if (copy != null) { files.preview = copy; panel = Panel.Replace }
            else { panel = null; tell(if (export) "Spreadsheet saved" else "Backup saved") }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = if (restore) "Couldn’t open the backup. Check the password and file. Your ledger is unchanged."
                else "Couldn’t write this file. Try another location."
        } finally { password.fill(' '); busy = false }
    }
}

@Composable fun TransferDialogs(m: JournalModel) {
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        m.fileAction(uri)
    }
    val workbook = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri -> m.fileAction(uri,export = true) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> m.fileAction(uri,restore = true) }
    val panel = m.panel
    when (panel) {
        Panel.Backup, Panel.Restore -> {
            val restore = panel == Panel.Restore
            Sheet(m, if (restore) "Restore backup" else "Create backup") {
                var password by remember { mutableStateOf("") }
                var second by remember { mutableStateOf("") }
                Label(if (restore) "Choose a Cointrack backup from your device or Google Drive. Older .grove files also work. You’ll review it first."
                    else "Use at least 10 characters. Keep this password safe. You’ll need it to restore your ledger.", 16,colors.faint)
                Input("Password", password, 128, secret = true) { password = it }
                if (!restore) {
                    Input("Confirm password",second,128,secret = true) { second = it }
                    if (second.isNotEmpty() && password != second) Label("Passwords don’t match.", 14, colors.alert)
                }
                Action(if (m.busy) "Working…" else if (restore) "Choose backup" else "Choose file location",
                    R.drawable.ic_folder_open,enabled = !m.busy && password.isNotBlank() && (restore || (password.length >= 10 && password == second))) {
                    m.files.clear()
                    m.files.password = password.toCharArray()
                    m.error = ""
                    if (restore) open.launch(arrayOf("*/*")) else create.launch("Cointrack-" + m.today + ".cointrack")
                }
            }
        }
        Panel.Replace -> m.files.preview?.let { data ->
            Sheet(m,"Restore this backup?") {
                CardGroup {
                    Label(data.prefs.currency + " · " + data.entries.size + " entries", 20, weight = 600)
                    Label("Last entry · " + (data.entries.maxOfOrNull { it.day } ?: "None"), 15, colors.faint)
                    Label("Budget revisions · " + data.limits.size, 15, colors.faint)
                    Label("Wallet · ${data.sources.size} accounts · ${data.routines.size} routines",15,colors.faint)
                }
                Label("This replaces all current entries, accounts, routines, budgets and settings. This action can’t be undone.", 16, colors.alert)
                val context = androidx.compose.ui.platform.LocalContext.current
                if (remember { CloudStore(context).plan().enabled }) {
                    Label("Automatic sync is on. The restored ledger will update this phone’s Drive files.",15,colors.alert)
                }
                Action("Replace ledger", R.drawable.ic_upload, enabled = !m.busy) {
                    m.change({
                        m.files.clear(); m.draft = null; m.filter = ""; m.search = ""; m.searching = false
                        m.hidden = data.prefs.hide; m.go(Screen.Today); m.tell("Backup restored")
                    }) { replaceWith(data) }
                }
                Action("Cancel", R.drawable.ic_x, false) { m.back() }
            }
        }
        Panel.Export -> Sheet(m,"Export spreadsheet") {
            val month = m.files.month
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(R.drawable.ic_chevron_left,"Previous month") { m.files.month = month.minusMonths(1) }
                Label(month.format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH)), 17, weight = 600,
                    modifier = Modifier.weight(1f),center = true)
                RoundIcon(R.drawable.ic_chevron_right,"Next month") { m.files.month = month.plusMonths(1) }
            }
            val count = m.entries.count { it.day.startsWith(month.toString()) }
            Label("$count entries · " + m.code, 17)
            Label("This Excel file includes merchants, account nicknames, payment methods, notes and reflections. Anyone with the file can read it.", 15,colors.faint)
            Action("Save Excel file",R.drawable.ic_file_spreadsheet,enabled = count > 0 && !m.busy) {
                workbook.launch("Cointrack-$month.xlsx")
            }
        }
        else -> Unit
    }
}
