package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val journal by viewModels<JournalModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) accept(intent)
        setContent {
            val appearance = journal.appearance
            val palette = rememberPalette(appearance)
            val night = palette.night
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !night
                    isAppearanceLightNavigationBars = !night
                }
            }
            CointrackTheme(palette) {
                Box(Modifier.fillMaxSize().background(colors.paper).safeDrawingPadding().imePadding()) {
                    Journal(journal)
                }
            }
        }
    }
    private val dateChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = journal.refreshDate(LocalDate.now())
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(this, dateChanged, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        unregisterReceiver(dateChanged)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        journal.refreshDate(LocalDate.now())
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); accept(intent) }
    private fun accept(intent: Intent) {
        when (intent.action) {
            "dev.gaurav.cointrack.ADD" -> journal.launchAdd()
            OPEN_PLANS -> journal.queue { openWallet(Screen.Plans) }
            ROUTINE -> intent.getStringExtra("routine")?.let { id ->
                journal.queue {
                    val r = book?.routines?.find { it.id == id }
                    if (r == null) tell("This routine has been removed") else useRoutine(r)
                }
            }
            Intent.ACTION_SEND -> {
                val uri = if (intent.type?.startsWith("image/") == true)
                    androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java)
                    else null
                val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.take(16000)?.toString()
                if (uri?.scheme == "content" || !text.isNullOrBlank()) {
                    journal.queue { receive(text,uri) }
                }
                setIntent(Intent(Intent.ACTION_MAIN))
            }
        }
    }
}

fun LocalDate.print(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))

@Composable fun Journal(m: JournalModel) {
    val accessibility = LocalAccessibilityManager.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(m.feedbackId) {
        if (m.message.isNotEmpty()) {
            if (m.canUndo() && m.prefs.vibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            delay(accessibility?.calculateRecommendedTimeoutMillis(6500, true, true, m.canUndo()) ?: 6500)
            m.dismiss()
        }
    }
    BackHandler(m.draft != null || m.screen != Screen.Today || m.panel != null || m.homeDate != m.today) { m.back() }
    if (m.book == null) {
        Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
            if (m.error.isBlank()) CircularProgressIndicator()
            else Action("Retry opening ledger", R.drawable.ic_repeat2) { m.load() }
        }
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(m.prefs.reminders) {
        if (!scheduleChecks(context,m.prefs.reminders) && m.prefs.reminders) m.tell("Couldn’t schedule payment reminders")
    }
    LaunchedEffect(m.prefs.currency,m.draft == null,m.panel,m.busy,m.pending,m.reading) {
        m.deliverPending()
    }

    val scope = rememberCoroutineScope()
    val reviewScroll = key(m.mainReport) { rememberLazyListState() }
    val drillScroll = key(m.report, m.report.label) { rememberLazyListState() }
    val dayScroll = key(m.report, m.report.month, m.report.day) { rememberLazyListState() }
    val todayScroll = key(m.homeDate) { rememberLazyListState() }
    val walletScroll = walletTabs.map { key(it) { rememberLazyListState() } }
    val budgetScroll = rememberLazyListState()
    val settingsScroll = rememberScrollState()
    LaunchedEffect(m.feedbackId) {
        if (m.screen == Screen.Today && m.savedId != null) todayScroll.scrollToItem(0)
    }
    if (m.prefs.currency.isEmpty()) {
        Welcome(m)
    } else if (m.reading) {
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Heading("Reading receipt…",26,Modifier.padding(16.dp))
            Label("On this device",15,colors.faint)
        }
    } else if (m.draft != null) {
        Capture(m, m.draft!!)
    } else {
        LedgerShell(m, onReselect = { tab ->
            when (tab) {
                Screen.Review -> m.resetReport()
                Screen.Today -> {
                    m.browse(m.today)
                    scope.launch { todayScroll.scrollToItem(0) }
                }
                Screen.Budgets -> scope.launch { budgetScroll.scrollToItem(0) }
                Screen.Wallet -> scope.launch { walletScroll[m.walletSection].scrollToItem(0) }
                else -> Unit
            }
        }) {
            when (m.screen) {
                Screen.Today -> Today(m, todayScroll)
                Screen.Recap -> Recap(m, dayScroll)
                Screen.Review -> Review(m, reviewScroll, drillScroll, dayScroll)
                Screen.Budgets -> Budgets(m, budgetScroll)
                Screen.Expense -> Details(m)
                Screen.Wallet -> WalletScreen(m, walletScroll[m.walletSection])
                Screen.Statement -> Statement(m)
                Screen.Plans -> Plans(m)
                else -> key(m.screen) { Settings(m, if (m.screen == Screen.Settings) settingsScroll else rememberScrollState()) }
            }
        }
    }
    Panels(m)
    TransferDialogs(m)
}
