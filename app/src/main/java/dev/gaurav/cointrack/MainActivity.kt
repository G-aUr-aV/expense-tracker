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
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val journal by viewModels<JournalModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) accept(intent)
        setContent {
            val night = when (journal.prefs.theme) {
                "Night" -> true
                "Daylight" -> false
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !night
                    isAppearanceLightNavigationBars = !night
                }
            }
            GroveTheme(night) {
                Box(Modifier.fillMaxSize().background(colors.paper).safeDrawingPadding().imePadding()) {
                    Journal(journal)
                }
            }
        }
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
    LaunchedEffect(Unit) {
        while (true) { m.refreshDate(LocalDate.now()); delay(30000) }
    }
    val accessibility = LocalAccessibilityManager.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(m.feedbackId) {
        if (m.message.isNotEmpty()) {
            if (m.canUndo() && m.prefs.vibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            delay(accessibility?.calculateRecommendedTimeoutMillis(6500, true, true, m.canUndo()) ?: 6500)
            m.dismiss()
        }
    }
    BackHandler(m.draft != null || m.screen != Screen.Today || m.panel != null) { m.back() }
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
    val today = m.today
    val rows = remember(m.entries, today) { m.entries.filter { it.day == today.toString() } }
    val spent = rows.sumOf { it.spent() }
    val reviewScroll = rememberLazyListState()
    val drillScroll = key(m.filter) { rememberLazyListState() }
    val todayScroll = rememberLazyListState()
    LaunchedEffect(m.feedbackId) { if (m.screen == Screen.Today && m.message.isNotEmpty()) todayScroll.scrollToItem(0) }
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
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (m.screen) {
                    Screen.Today -> Today(m, rows, spent, todayScroll)
                    Screen.Review -> Review(m, reviewScroll, drillScroll)
                    Screen.Budgets -> Budgets(m)
                    Screen.Expense -> Details(m)
                    Screen.Wallet -> WalletScreen(m)
                    Screen.Statement -> Statement(m)
                    Screen.Plans -> Plans(m)
                    else -> Settings(m)
                }
            }
            if (m.error.isNotBlank()) Label(m.error, 15, colors.alert, modifier = Modifier.padding(16.dp))
            if (m.message.isNotBlank()) Feedback(m)
            if (m.screen in listOf(Screen.Today, Screen.Review, Screen.Wallet, Screen.Budgets)) Dock(m)
        }
    }
    Panels(m)
    TransferDialogs(m)
}

@Composable private fun Feedback(m: JournalModel) {
    val bg = colors.accent
    Row(Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 14.dp).fillMaxWidth().heightIn(min = 60.dp)
        .background(bg, RoundedCornerShape(17.dp)).padding(horizontal = 14.dp)
        .semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Glyph(R.drawable.ic_circle_check, 21, colors.on)
        Label(m.message, 15, colors.on, 600, Modifier.weight(1f))
        if (m.canUndo()) Box(Modifier.heightIn(min = 48.dp).clickable { m.revert() }.padding(8.dp),
            contentAlignment = Alignment.Center) { Label("Undo", 15, colors.on, 700) }
    }
}

@Composable private fun Dock(m: JournalModel) {
    HorizontalDivider(color=colors.rule)
    Row(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        listOf(Screen.Today to R.drawable.ic_house, Screen.Review to R.drawable.ic_chart_no_axes_column,
            Screen.Wallet to R.drawable.ic_wallet_minimal, Screen.Budgets to R.drawable.ic_piggy_bank).forEach { (screen,icon) ->
            if(screen == Screen.Wallet) Box(Modifier.size(54.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(colors.accent).clickable(role=Role.Button) { m.start() },contentAlignment=Alignment.Center) {
                Glyph(R.drawable.ic_plus,28,colors.on,"Add expense")
            }
            val on=screen==m.screen
            val tint by animateColorAsState(if(on) colors.accent else colors.faint,
                tween(if(m.prefs.reduced) 0 else 150),label="Tab")
            Column(Modifier.weight(1f).heightIn(min=52.dp).semantics { selected=on;role=Role.Tab }.clickable {
                if (on && screen==Screen.Review) { m.filter="";m.search="";m.searching=false }
                if(screen==Screen.Wallet) m.openWallet() else m.go(screen)
            }, horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterVertically)) {
                Glyph(icon,22,tint)
                val compact=LocalDensity.current.fontScale>1.2f
                Label(screen.name,if(compact) 11 else 13,tint,if(on) 700 else 500,center=true)
            }
        }
    }
}

@Composable private fun Overview(m: JournalModel, total: Long, monthly: Long) {
    Column(Modifier.padding(horizontal=20.dp,vertical=10.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom=14.dp),verticalAlignment=Alignment.CenterVertically) {
            val scale=LocalDensity.current.fontScale
            val compact=scale>1.2f || androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 365
            Heading("Cointrack",if(compact) 23 else 28,Modifier.weight(1f))
            if(compact) RoundIcon(R.drawable.ic_circle_plus,"Add account") { m.editAccount() }
            else AddSourceButton("Add account") { m.editAccount() }
            RoundIcon(R.drawable.ic_sliders_horizontal,"Settings") { m.go(Screen.Settings) }
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))) {
            Horizon(colors.night,Modifier.matchParentSize())
            Column(Modifier.padding(start=20.dp,end=12.dp,top=12.dp,bottom=10.dp)) {
                var visible by remember { mutableLongStateOf(m.priorTotal ?: total) }
                LaunchedEffect(total) { visible=total }
                Column(Modifier.clickable(role=Role.Button,onClickLabel=if(m.hidden) "Show amounts" else "Hide amounts") {
                    m.hidden=!m.hidden
                }) {
                    Row(Modifier.heightIn(min=36.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        Label("Spent today",15,weight=600)
                        Glyph(R.drawable.ic_eye_off,16)
                    }
                    AnimatedContent(m.label(visible),transitionSpec={
                        val time=if(m.prefs.reduced) 0 else 200
                        (slideInVertically(tween(time)) { it / 4 } + fadeIn(tween(time))) togetherWith fadeOut(tween(time))
                    },label="Spending") { formatted ->
                        val size=when { formatted.length>12 -> 22; formatted.length>9 -> 28; formatted.length>7 -> 36;else -> 48 }
                        Label(formatted,(size/LocalDensity.current.fontScale.coerceAtLeast(1f)).toInt(),weight=600,lines=1)
                    }
                }
                Row(Modifier.heightIn(min=48.dp).clickable(role=Role.Button,onClickLabel="Review monthly spending") {
                    m.month=YearMonth.from(m.today);m.filter="";m.search="";m.searching=false;m.section=0;m.go(Screen.Review)
                },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Label(m.today.print("MMM")+"  ·  "+m.label(monthly),14,weight=600,modifier=Modifier.weight(1f,false))
                    Glyph(R.drawable.ic_chevron_right,15)
                }
            }
        }
    }
}

@Composable fun Today(m: JournalModel, rows: List<Entry>, total: Long, scroll: androidx.compose.foundation.lazy.LazyListState) {
    val month = YearMonth.from(m.today)
    val spent = remember(m.entries, month) { m.entries.filter { it.day.startsWith(month.toString()) }.sumOf { it.spent() } }
    val repeat = remember(m.entries) {
        m.entries.filter { it.kind == Kind.Expense && it.pinned }.ifEmpty { m.entries.filter { it.kind == Kind.Expense }.take(1) }
    }
    LazyColumn(Modifier.fillMaxSize(), state = scroll) {
        item { Overview(m,total,spent) }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {
                Label(m.today.print("EEE, d MMM"),19,weight=700,modifier=Modifier.weight(1f))
                TodayTools(m)
            }
        }
        if (rows.isEmpty()) item {
            Column(Modifier.padding(horizontal = 22.dp)) {
                EmptyState(R.drawable.ic_sprout, "A fresh start", "Your first expense today will appear here.")
                if (m.entries.isEmpty()) Action("Add first expense", R.drawable.ic_plus) { m.start() }
            }
        }
        items(rows, key = { it.id }) { e ->
            val recent = m.savedId == e.id
            val arrival = remember(e.id) { Animatable(if (recent && !m.prefs.reduced) 0f else 1f) }
            LaunchedEffect(recent) {
                if (recent && !m.prefs.reduced) arrival.animateTo(1f, tween(210)) else arrival.snapTo(1f)
            }
            Column(Modifier.padding(horizontal = 22.dp).graphicsLayer {
                translationY = (arrival.value - 1f) * 14.dp.toPx()
                alpha = .5f + .5f * arrival.value
            }) {
                Purchase(m, e)
                if (e != rows.last()) HorizontalDivider(color = colors.rule)
            }
        }
        items(repeat, key = { "repeat:" + it.id }) { e ->
            Row(Modifier.padding(start = 22.dp, end = 22.dp, top = 16.dp).fillMaxWidth().heightIn(min = 54.dp)
                .clip(RoundedCornerShape(16.dp)).background(colors.soft).clickable { m.start(e) }.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(R.drawable.ic_repeat2, 19, colors.accent)
                Label("Repeat " + e.label(), 16, colors.accent, 600, Modifier.weight(1f), 2)
                Label(m.label(e.amount), 16, colors.accent, 700)
                Glyph(R.drawable.ic_chevron_right, 17, colors.accent)
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
