package dev.gaurav.cointrack

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

private val tabs = linkedMapOf(
    Screen.Today to R.drawable.ic_house,
    Screen.Review to R.drawable.ic_chart_no_axes_column,
    Screen.Wallet to R.drawable.ic_wallet_minimal,
    Screen.Budgets to R.drawable.ic_piggy_bank
)

@Composable
internal fun LedgerShell(m: JournalModel, onReselect: (Screen) -> Unit, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val main = m.screen in tabs
        val rail = main && maxWidth >= 600.dp && maxHeight >= 424.dp
        Row(Modifier.fillMaxSize()) {
            if (rail) {
                Column(
                    Modifier.width(96.dp).fillMaxHeight().background(colors.surface).selectableGroup().padding(top = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AddExpense(m)
                    tabs.forEach { (screen, icon) -> Destination(m, screen, icon, Modifier.fillMaxWidth(), onReselect) }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                val limit = if (m.screen == Screen.Today) 1180.dp else 680.dp
                Box(Modifier.weight(1f).widthIn(max = limit).fillMaxWidth()) { content() }
                if (m.error.isNotBlank()) Label(m.error, 15, colors.alert, modifier = Modifier.padding(16.dp))
                if (m.message.isNotBlank()) Feedback(m)
                if (main && !rail) Dock(m, onReselect)
            }
        }
    }
}

@Composable
private fun Dock(m: JournalModel, onReselect: (Screen) -> Unit) {
    Row(
        Modifier.background(colors.surface).fillMaxWidth().heightIn(min = 80.dp).padding(horizontal = 5.dp).selectableGroup(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { (screen, icon) ->
            if (screen == Screen.Wallet) AddExpense(m)
            Destination(m, screen, icon, Modifier.weight(1f), onReselect)
        }
    }
}

@Composable
private fun AddExpense(m: JournalModel) {
    Box(
        Modifier.size(56.dp).clip(MaterialTheme.shapes.large).background(colors.accent)
            .clickable(role = Role.Button) { m.start(date = if (m.screen == Screen.Today) m.homeDate else m.today) },
        contentAlignment = Alignment.Center
    ) { Glyph(R.drawable.ic_plus, 30, colors.on, "Add expense") }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Destination(m: JournalModel, screen: Screen, icon: Int, modifier: Modifier, onReselect: (Screen) -> Unit) {
    val on = screen == m.screen
    val tint by animateColorAsState(if (on) colors.accent else colors.faint, tween(colors.duration(150)), label = "Tab")
    fun activate() {
        if (m.busy) return
        if (on) onReselect(screen)
        if (screen == Screen.Wallet) m.openWallet() else m.go(screen)
    }
    val tab = modifier.heightIn(min = 64.dp)
    val control = if (screen == Screen.Wallet) {
        tab.semantics { selected = on }.combinedClickable(
            role = Role.Tab, onLongClickLabel = "Add account",
            onLongClick = { m.editAccount(section = m.walletSection) }, onClick = ::activate
        )
    } else tab.selectable(on, role = Role.Tab, onClick = ::activate)
    Column(
        control,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Box(
            Modifier.size(54.dp, 32.dp).background(if (on) colors.soft else Color.Transparent, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) { Glyph(icon, 22, tint) }
        FittedLabel(screen.name, 12, tint, if (on) 700 else 500, 4.25f)
    }
}

@Composable
private fun Feedback(m: JournalModel) {
    Row(
        Modifier.widthIn(max = 660.dp).padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp)
            .fillMaxWidth().heightIn(min = 52.dp).clip(MaterialTheme.shapes.medium).background(colors.text)
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Glyph(R.drawable.ic_circle_check, 20, colors.paper)
        Label(m.feedback, 15, colors.paper, 600, Modifier.weight(1f).padding(vertical = 8.dp), lines = 3)
        if (m.canUndo()) Box(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { m.revert() }.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) { Label("Undo", 15, colors.paper, 700) }
    }
}
