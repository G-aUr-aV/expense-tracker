package dev.gaurav.cointrack

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.*
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit

@Composable private fun CloudStore.observe(): CloudStatus {
    var status by remember(this) { mutableStateOf(status()) }
    DisposableEffect(this) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> status = status() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        status = status()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return status
}

private fun time(ms: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(ms))
private fun CloudStatus.summary() = when {
    plan.owner.isEmpty() -> "Encrypted backups and monthly Sheets"
    !plan.enabled -> "Connected · Uploads off"
    error != null -> error
    pending -> "Saved here · Sync queued"
    last > 0 -> "Synced · " + time(last)
    else -> "Ready to sync"
}

@Composable fun CloudEntry(m: JournalModel) {
    val context = LocalContext.current
    val status = remember { CloudStore(context.applicationContext) }.observe()
    CardGroup {
        Option(R.drawable.ic_cloud,"Google Drive & Sheets",status.summary()) { m.go(Screen.Cloud) }
    }
}

@Composable fun CloudScreen(m: JournalModel) {
    val context = LocalContext.current
    val store = remember { CloudStore(context.applicationContext) }
    val state = store.observe()
    val plan = state.plan
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        connecting = false
        if (result.resultCode == Activity.RESULT_OK && selected.isNotEmpty()) {
            runCatching {
                val auth = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data)
                requireNotNull(auth.token())
                store.connect(selected)
            }.onFailure { m.error = "Google didn’t grant file access. Try connecting again." }
        }
        selected = ""
    }

    fun connect(account: String) {
        m.error = ""
        selected = account
        connecting = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    Tasks.await(authorization(context,account),45,TimeUnit.SECONDS)
                }
                if (result.hasResolution()) {
                    consent.launch(IntentSenderRequest.Builder(requireNotNull(result.pendingIntent)).build())
                } else {
                    requireNotNull(result.token())
                    store.connect(account)
                    selected = ""
                    connecting = false
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                connecting = false
                m.error = "Couldn’t connect. Check your internet connection, Google account and Play services."
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val name = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (result.resultCode == Activity.RESULT_OK && !name.isNullOrBlank()) connect(name)
    }
    fun visit(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,url.toUri())) }
            .onFailure { m.error = "Couldn’t open the link. Check your browser or Drive app." }
    }
    Top("Google sync") { m.back() }
    if (plan.owner.isBlank()) {
        Label("Save even when you’re offline. Your changes sync in the background when you’re back online.",16,colors.faint)
        CardGroup {
            Column(Modifier.padding(vertical=10.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Glyph(R.drawable.ic_file_lock2,26,colors.accent)
                Label("Encrypted backups",19,weight=700)
                Label("Recover your ledger, accounts, routines and settings with one password.",15,colors.faint)
                HorizontalDivider(color=colors.rule)
                Glyph(R.drawable.ic_file_spreadsheet,26,colors.accent)
                Label("Monthly spreadsheets",19,weight=700)
                Label("A Google Sheet and an Excel file for each month. Anyone with file access can read them.",15,colors.faint)
            }
        }
        Action(if (connecting) "Connecting…" else "Connect Google account", R.drawable.ic_cloud,enabled=!connecting) {
            runCatching {
                picker.launch(AccountManager.newChooseAccountIntent(null,null,arrayOf("com.google"),null,null,null,null))
            }.onFailure { m.error = "Add a Google account in Android settings first." }
        }
        Label("You choose what to turn on after connecting. Cointrack requests access only to files it creates or you open with it.",14,colors.faint)
        Action("Privacy policy",R.drawable.ic_file_lock2,false) {
            visit("https://g-aur-av.github.io/expense-tracker/privacy.html")
        }
        return
    }

    CardGroup {
        Column(Modifier.padding(vertical=10.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(if (state.pending) R.drawable.ic_cloud else R.drawable.ic_circle_check,28,colors.accent)
            Label(state.summary(),18,if (state.error == null) colors.text else colors.alert,600)
            Label(plan.owner,15,colors.faint)
            if (state.pending && state.last > 0) Label("Last sync · " + time(state.last),14,colors.faint)
        }
    }
    CardGroup {
        Option(R.drawable.ic_file_lock2,"Encrypted backups",
            if (state.backup > 0) "Backed up · " + time(state.backup) else "Automatic · Up to 7 daily copies",
            plan.secret != null) {
            if (plan.secret == null) m.panel = Panel.CloudPassword
            else {
                store.configure(null,plan.sheets)
                scope.launch { withContext(Dispatchers.IO) { runCatching { BackupKey.forget() } } }
            }
        }
        HorizontalDivider(color=colors.rule)
        Option(R.drawable.ic_file_spreadsheet,"Monthly spreadsheets","Google Sheets and Excel · Readable", plan.sheets) {
            if (!plan.sheets) m.panel = Panel.CloudSheets
            else store.configure(plan.secret,false)
        }
    }
    if (state.error == RECONNECT) {
        Action("Reconnect Google",R.drawable.ic_cloud,enabled=!connecting) { connect(plan.owner) }
    } else if (plan.enabled) {
        Action("Sync now",R.drawable.ic_repeat2) { store.request(true) }
    }
    if (plan.sheets) {
        val month = m.today.toString().take(7)
        val id = store.prefs.getString("sheet-$month",null)?.substringBefore('/')
        if (id != null) Action("Open this month’s Sheet",R.drawable.ic_file_spreadsheet,false) {
            visit("https://docs.google.com/spreadsheets/d/$id/edit")
        }
    }
    state.folder?.let { folder ->
        Action("Open Cointrack in Drive",R.drawable.ic_folder_open,false) {
            visit("https://drive.google.com/drive/folders/$folder")
        }
    }
    Label("This phone updates its own Cointrack folder. To recover a backup, choose Restore backup and open the file from Drive.",15,colors.faint)
    Action("Disconnect this phone",R.drawable.ic_x,false) { m.panel = Panel.Disconnect }

    when (m.panel) {
        Panel.CloudPassword -> Sheet(m,"Protect your backup") {
            var password by remember { mutableStateOf("") }
            var again by remember { mutableStateOf("") }
            var saving by remember { mutableStateOf(false) }
            Label("Use at least 10 characters. Save the password somewhere safe. It can’t be reset for existing copies.",15,colors.faint)
            Input("Backup password",password,128,secret=true) { password=it }
            Input("Confirm password",again,128,secret=true) { again=it }
            if (again.isNotEmpty() && again != password) Label("Passwords don’t match.",14,colors.alert)
            Label("Android Keystore protects the password on this phone. Drive keeps up to seven daily copies.",14,colors.faint)
            val panelScope = rememberCoroutineScope()
            Action("Enable encrypted backups",R.drawable.ic_file_lock2,
                enabled=!saving && password.length >= 10 && password.isNotBlank() && password == again) {
                val pass = password
                saving = true
                panelScope.launch {
                    try {
                        val sealed = withContext(Dispatchers.IO) { BackupKey.wrap(pass) }
                        store.configure(sealed,plan.sheets)
                        m.back()
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { m.error = "Android couldn’t protect this password. Check your device security and retry." }
                    finally { saving = false }
                }
            }
        }
        Panel.CloudSheets -> Sheet(m,"Sync monthly files?") {
            Label("Cointrack will copy all months into Google Sheets and Excel in your Drive, including amounts, merchants, account nicknames, notes and reflections.",16)
            Label("Anyone with access can read these files. Your backup password only protects backup files.",15,colors.alert)
            Label("Make edits in Cointrack. Changes in the four managed tabs or Excel file can be replaced on the next sync.",15,colors.faint)
            Action("Enable monthly spreadsheets",R.drawable.ic_file_spreadsheet) {
                store.configure(plan.secret,true)
                m.back()
            }
            Action("Cancel",R.drawable.ic_x,false) { m.back() }
        }
        Panel.Disconnect -> Sheet(m,"Disconnect Google?") {
            Label("This stops uploads and forgets the saved password. Existing files stay in Drive. You can revoke access under Google Account → Third-party connections.",16)
            Action("Disconnect",R.drawable.ic_x) {
                store.disconnect()
                scope.launch { withContext(Dispatchers.IO) { runCatching { BackupKey.forget() } } }
                m.back()
            }
            Action("Cancel",R.drawable.ic_chevron_left,false) { m.back() }
        }
        else -> Unit
    }
}
