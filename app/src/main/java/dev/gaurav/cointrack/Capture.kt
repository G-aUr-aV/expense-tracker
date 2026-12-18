package dev.gaurav.cointrack

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun Capture(m: JournalModel, draft: Draft) {
    val row = draft.row
    val ledger = m.book!!
    val base = remember(m.entries, row.parent) { m.entries.find { it.id == row.parent } }
    val maximum = remember(base, ledger, draft.editing) {
        base?.let { ledger.available(it) + if (draft.editing) row.amount else 0L }
    }
    val amount = parseAmount(draft.raw, m.code)
    val invalid = maximum != null && amount != null && amount > maximum
    val entry = remember { Animatable(if (m.appearance.reduced) 1f else 0f) }
    LaunchedEffect(Unit) { entry.animateTo(1f, tween(200)) }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer {
        translationY = (1f - entry.value) * 28.dp.toPx()
        alpha = .7f + entry.value * .3f
    }) {
        val wide = maxWidth >= 720.dp || (maxWidth >= 540.dp && maxWidth > maxHeight)
        val large = LocalDensity.current.fontScale > 1.25f
        val compact = maxHeight < 760.dp || large
        val tight = maxHeight < 630.dp || (large && maxHeight < 720.dp)
        val margin = if (maxWidth < 360.dp || wide) 12.dp else 20.dp
        val fields: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.verticalScroll(rememberScrollState())) {
                DraftHeader(m, draft, base, compact, tight)
                Column(Modifier.padding(horizontal = margin).padding(top = if (compact) 6.dp else 14.dp)) {
                    if (draft.shared) Label("Shared receipt · Check details before saving", 13, colors.accent, 600)
                    DraftChoices(m, draft, tight)
                    BudgetPreview(m, row, amount, compact)
                    if (maximum != null) Label("Up to " + m.label(maximum) + " refundable", 14,
                        if (invalid) colors.alert else colors.faint)
                    if (m.error.isNotBlank()) Label(m.error, 14, colors.alert)
                }
            }
        }
        val keys: @Composable (Modifier) -> Unit = { modifier ->
            Column(
                modifier.padding(horizontal = margin).padding(bottom = if (compact) 8.dp else 20.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Keypad(m, when {
                    tight -> 204.dp
                    compact -> 216.dp
                    else -> 248.dp
                })
                Spacer(Modifier.height(if (compact) 9.dp else 16.dp))
                Action(
                    if (amount == null) "Save " + row.kind.name.lowercase() else "Save " + money(amount, m.code),
                    enabled = !invalid && amount != null && !m.busy
                ) { m.commit() }
            }
        }
        if (wide) {
            Row(Modifier.align(Alignment.Center).widthIn(max = 1100.dp).fillMaxSize()) {
                fields(Modifier.weight(1f))
                keys(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
            }
        } else if (maxHeight < 426.dp) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                fields(Modifier.fillMaxWidth().heightIn(max = 320.dp))
                keys(Modifier.fillMaxWidth())
            }
        } else Column(Modifier.widthIn(max = 590.dp).fillMaxSize().align(Alignment.TopCenter)) {
            fields(Modifier.weight(1f))
            keys(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DraftHeader(m: JournalModel, draft: Draft, base: Entry?, compact: Boolean, tight: Boolean) {
    val row = draft.row
    var calendar by rememberSaveable { mutableStateOf(false) }
    val day = LocalDate.parse(row.day)
    if (calendar) ChooseDate(
        day, first = LocalDate.parse(base?.day ?: row.statement ?: "1900-01-01").coerceAtMost(m.today),
        last = m.today, dismiss = { calendar = false }
    ) {
        m.draft = draft.copy(row = row.copy(day = it.toString()))
        m.error = ""
    }
    val canSwitch = row.kind != Kind.Refund && !draft.editing && row.statement == null && row.occurrence == null
    val narrow = LocalDensity.current.fontScale > 1.4f
    val raw = symbol(m.code) + draft.raw.ifBlank { "0" }
    Box(Modifier.fillMaxWidth().heightIn(min = if (tight) 106.dp else if (compact) 148.dp else 193.dp)) {
        Scene(Modifier.matchParentSize(), wideText = raw.length > 5 || tight)
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = if (compact) 52.dp else 62.dp),
                verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(R.drawable.ic_x, "Close", action = m::back)
                Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(
                    enabled = canSwitch, role = Role.Button, onClickLabel = "Change entry type"
                ) { m.panel = Panel.Type }, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Label((if (draft.editing) "Edit " else "") + row.kind.name, if (narrow) 15 else 18, weight = 700, modifier = Modifier.weight(1f, false))
                    if (canSwitch) Glyph(R.drawable.ic_chevron_down, 17)
                }
                val dateText = if (day == m.today) "Today" else day.print(if (day.year == m.today.year) "d MMM" else "d MMM yy")
                Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Choose date") { calendar = true }
                    .semantics { if (narrow) contentDescription = dateText }, contentAlignment = Alignment.Center) {
                    Row(Modifier.background(colors.surface, CircleShape).padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(R.drawable.ic_calendar_days, 17, colors.accent)
                        Label(if (narrow) day.print("d/M") else dateText, if (narrow) 12 else 15, weight = 600)
                    }
                }
            }
            DraftAmount(m, raw, if (tight) 38 else if (compact) 50 else 66)
        }
    }
}

@Composable
private fun DraftAmount(m: JournalModel, raw: String, preferred: Int) {
    val scale = LocalDensity.current.fontScale
    val ink = if (m.draft?.raw.isNullOrEmpty()) colors.faint else colors.text
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 10.dp, top = if (preferred > 40) 6.dp else 0.dp)) {
        val fitted = minOf(preferred.toFloat(), (maxWidth.value - 62) / (raw.length * .64f))
        Row(Modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClickLabel = "Calculate amount") { m.panel = Panel.Calculator },
            verticalAlignment = Alignment.CenterVertically) {
            Label(raw, (fitted / scale.coerceAtLeast(1f)).toInt().coerceAtLeast(10), ink, 700, lines = 1)
            Box(Modifier.padding(start = 4.dp).width(2.dp).height((fitted * .8f).dp).background(colors.accent))
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(34.dp).background(colors.surface, CircleShape), contentAlignment = Alignment.Center) {
                    Glyph(R.drawable.ic_calculator, 19, colors.accent, "Calculator")
                }
            }
        }
    }
}

@Composable
private fun DraftChoices(m: JournalModel, draft: Draft, tight: Boolean) {
    val row = draft.row
    val transfer = row.kind == Kind.Transfer
    val refund = row.kind == Kind.Refund
    val enabled = if (transfer) row.statement == null else !refund
    val height = if (tight) 50.dp else 66.dp
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surface)
        .padding(horizontal = 13.dp, vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = height).clickable(enabled = enabled, role = Role.Button) {
            m.panel = if (transfer) Panel.Destination else Panel.Category
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (transfer) Symbol(R.drawable.ic_arrow_right, colors.secondary) else Badge(row.category)
            Label(if (transfer) "To " + (m.book!!.source(row.destination)?.displayName() ?: "another account") else row.category,
                16, weight = 600, modifier = Modifier.weight(1f))
            if (enabled) Glyph(R.drawable.ic_chevron_down, 18, colors.faint)
        }
        HorizontalDivider(color = colors.rule)
        if (!transfer && !refund) {
            Row(Modifier.heightIn(min = height), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min = height).clickable(role = Role.Button, onClickLabel = "Change merchant") {
                    m.panel = Panel.Details
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (row.merchant.isBlank()) Symbol(R.drawable.ic_shopping_bag, colors.secondary)
                    else MerchantIcon(row.merchant, row.category)
                    Column(Modifier.weight(1f)) {
                        Label(row.merchant.ifBlank { if (row.kind == Kind.Income) "Source" else "Merchant" },
                            16, weight = 600, lines = 2)
                        if (row.note.isNotBlank()) Label(row.note, 13, colors.faint, lines = 1)
                    }
                    Glyph(R.drawable.ic_chevron_down, 18, colors.faint)
                }
                RoundIcon(if (row.pinned) R.drawable.ic_pin else R.drawable.ic_pencil, "Note and pin") { m.panel = Panel.Extras }
            }
            HorizontalDivider(color = colors.rule)
        }
        QuickPick(m, draft, tight)
    }
}
