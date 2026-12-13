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
import androidx.compose.ui.layout.ContentScale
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
        journal.today = LocalDate.now()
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
        while (true) { m.today = LocalDate.now(); delay(30000) }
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
        Capture(m, m.draft!!, spent)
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
            if (m.screen in listOf(Screen.Today, Screen.Review, Screen.Budgets)) Dock(m)
        }
    }
    Panels(m)
    TransferDialogs(m)
}

@Composable private fun Feedback(m: JournalModel) {
    val bg = if (colors.night) Color(0xffe2f1dd) else colors.accent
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
    HorizontalDivider(color = colors.rule)
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(Screen.Today to R.drawable.ic_house, Screen.Review to R.drawable.ic_chart_no_axes_column,
            Screen.Budgets to R.drawable.ic_wallet_minimal).forEach { (screen, icon) ->
            val on = screen == m.screen
            val tint by animateColorAsState(if (on) colors.accent else colors.faint, tween(if (m.prefs.reduced) 0 else 150), label = "Tab")
            Column(Modifier.weight(1f).heightIn(min = 52.dp).semantics { selected = on; role = Role.Tab }.clickable {
                if (on && screen == Screen.Review) { m.filter = ""; m.search = ""; m.searching = false }
                m.go(screen)
            }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
                Glyph(icon, 22, tint)
                Label(screen.name, 13, tint, if (on) 700 else 500)
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(colors.accent).clickable(role = Role.Button) { m.start() },
            contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_plus, 29, colors.on, "Add expense") }
    }
}

@Composable fun Landscape(m: JournalModel, total: Long, height: Dp, editing: Boolean = false) {
    val compact = height < 180.dp
    val short = height < 230.dp
    val big = LocalDensity.current.fontScale > 1.25f
    Box(Modifier.fillMaxWidth().height(height)) {
        Image(painterResource(colors.art), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = if (short) 4.dp else 12.dp)) {
            if (!compact) Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Heading("Cointrack", if (big) 23 else 31, Modifier.weight(1f))
                if (!editing) RoundIcon(R.drawable.ic_sliders_horizontal, "Settings", Modifier.background(
                    colors.paper.copy(alpha = .78f), RoundedCornerShape(30.dp)).border(1.dp, colors.faint.copy(alpha = .4f), RoundedCornerShape(30.dp))) { m.go(Screen.Settings) }
            }
            Spacer(Modifier.height(if (short || big) 3.dp else 22.dp))
            var visible by remember { mutableLongStateOf(if (editing) total else m.priorTotal ?: total) }
            LaunchedEffect(total) { visible = total }
            val value = m.label(visible)
            Column(Modifier.clickable(onClickLabel = if (m.hidden) "Show amounts" else "Hide amounts") { m.hidden = !m.hidden }) {
                Label("Spent today", if (big) 14 else 16, if (colors.night) Color(0xffd2eadc) else colors.text)
                AnimatedContent(value, transitionSpec = {
                    val time = if (m.prefs.reduced) 0 else 200
                    (slideInVertically(tween(time)) { it / 4 } + fadeIn(tween(time))) togetherWith fadeOut(tween(time))
                }, label = "Spending") { formatted ->
                    val size = when {
                        formatted.length > 11 -> 27
                        formatted.length > 7 -> 36
                        short -> 35
                        else -> 53
                    }
                    Label(formatted, if (big) (size / LocalDensity.current.fontScale).toInt() else size, weight = 600, lines = 1)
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
        item { Landscape(m, total, 263.dp) }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 21.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Heading(m.today.print("EEEE"), 28, Modifier.weight(1f))
                Label(m.today.print("d MMMM"), 14, colors.faint)
            }
        }
        item { TodayTools(m) }
        if (rows.isEmpty()) item {
            Column(Modifier.padding(horizontal = 22.dp)) {
                EmptyState(R.drawable.ic_sprout, "A fresh start", "Your first expense today will appear here.")
                if (m.entries.isEmpty()) Action("Add first expense", R.drawable.ic_plus) { m.start() }
            }
        }
        items(rows, key = { it.id }) { e ->
            val recent = m.savedId == e.id
            val arrival = remember(e.id) { Animatable(if (recent) 0f else 1f) }
            LaunchedEffect(recent) {
                if (recent) arrival.animateTo(1f, tween(210)) else arrival.snapTo(1f)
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
        if (m.entries.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().clickable {
                m.month = month; m.filter = ""; m.search = ""; m.searching = false; m.section = 0; m.go(Screen.Review)
            }.padding(horizontal = 22.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Glyph(R.drawable.ic_calendar_days, 19, colors.faint)
                Label(m.today.print("MMMM") + " spending", 14, colors.faint, modifier = Modifier.weight(1f))
                Label(m.label(spent), 17, weight = 600)
                Glyph(R.drawable.ic_chevron_right, 17)
            }
        }
    }
}
