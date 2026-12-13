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
import android.app.DatePickerDialog
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import java.time.LocalDate
import java.time.ZoneId

@Composable fun Welcome(m: JournalModel) {
    var currency by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("INR") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(304.dp)) {
            Image(painterResource(colors.art), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Heading("Cointrack", 35, Modifier.padding(22.dp))
        }
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Heading("What did you\nspend today?", 42)
            Label("Keep a private record on this device. Start by choosing your currency.", 16, colors.faint)
            CardGroup { Option(R.drawable.ic_coins, currencies.getValue(currency), currency + " · " + symbol(currency)) { m.panel = Panel.Currency } }
            Label("Your currency stays the same once you start recording.", 14, colors.faint)
            if (m.error.isNotEmpty()) Label(m.error, 15, colors.alert)
            Action("Get started", R.drawable.ic_arrow_right, enabled = !m.busy) { m.settings(m.prefs.copy(currency = currency)) }
            Action("Restore a backup", R.drawable.ic_folder_open, false) { m.panel = Panel.Restore }
        }
    }
    if (m.panel == Panel.Currency) Sheet(m,"Currency") {
        currencies.forEach { (code, name) ->
            Option(R.drawable.ic_coins, name, code, code == currency) { currency = code; m.back() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Sheet(m: JournalModel, title: String, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = { m.back() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.paper, contentColor = colors.text, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = { Box(Modifier.padding(top = 14.dp).size(42.dp,4.dp).background(colors.faint, RoundedCornerShape(2.dp))) }) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading(title, 27, Modifier.weight(1f))
                RoundIcon(R.drawable.ic_x, "Close") { m.back() }
            }
            content()
            if (m.error.isNotEmpty()) Label(m.error, 15, colors.alert)
        }
    }
}

@Composable fun Input(label: String, value: String, limit: Int = 80, numeric: Boolean = false,
                      secret: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= limit) onChange(it) }, Modifier.fillMaxWidth(),
        singleLine = true, label = { Label(label, 14, colors.faint) }, shape = RoundedCornerShape(17.dp),
        keyboardOptions = KeyboardOptions(keyboardType = when {
            secret -> KeyboardType.Password
            numeric -> KeyboardType.Decimal
            else -> KeyboardType.Text
        }), visualTransformation = if (secret) androidx.compose.ui.text.input.PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None)
}

@Composable fun Capture(m: JournalModel, draft: Draft, spent: Long) {
    val row = draft.row
    val refund = row.kind == Kind.Refund
    val base = m.entries.find { it.id == row.parent }
    val maximum = base?.let { m.book!!.available(it) + if (draft.editing) row.amount else 0L }
    val amount = parseAmount(draft.raw, m.code)
    val invalid = maximum != null && amount != null && amount > maximum
    val context = LocalContext.current
    fun set(e: Entry) { m.draft = draft.copy(row = e); m.error = "" }
    val motion = remember { Animatable(if (m.prefs.reduced) 1f else 0f) }
    LaunchedEffect(Unit) { motion.animateTo(1f, tween(210, easing = FastOutSlowInEasing)) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val large = LocalDensity.current.fontScale > 1.25f
        val compact = maxHeight < 760.dp || large
        val small = maxWidth < 360.dp
        val padHeight = if (compact) 202.dp else 234.dp
        val art = (maxHeight - if (compact) 498.dp else 581.dp).coerceIn(0.dp, 263.dp)
        if (art >= 124.dp && !large) Landscape(m, spent, art, true)
        Column(Modifier.fillMaxSize().padding(top = if (art >= 124.dp && !large) art - 32.dp else 0.dp)
            .graphicsLayer { translationY = (1f - motion.value) * 80.dp.toPx(); alpha = .65f + motion.value * .35f }
            .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)).background(colors.paper)
            .padding(horizontal = if (small) 12.dp else 20.dp).padding(bottom = if (compact) 8.dp else 24.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp, bottom = 8.dp)
                .size(42.dp,4.dp).background(colors.faint.copy(alpha = .75f), RoundedCornerShape(2.dp)))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val canSwitch = !refund && !draft.editing
                    Row(Modifier.weight(1f).heightIn(min = 48.dp).clickable(enabled = canSwitch, role = Role.Button, onClickLabel = if (row.kind == Kind.Expense) "Switch to income" else "Switch to expense") {
                        set(if (row.kind == Kind.Expense) row.copy(kind = Kind.Income, category = incomes.first(), pinned = false)
                        else row.copy(kind = Kind.Expense, category = expenses.first()))
                    }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Heading((if (draft.editing) "Edit " else "Add ") + row.kind.name.lowercase(), if (large) 23 else 30)
                        if (canSwitch) Glyph(R.drawable.ic_chevron_down, 17)
                    }
                    RoundIcon(R.drawable.ic_x, "Close") { m.back() }
                }
                val raw = symbol(m.code) + draft.raw.ifBlank { "0" }
                val size = when { raw.length > 12 -> 27; raw.length > 8 -> 34; raw.length > 6 || compact -> 44; else -> 60 }
                Row(Modifier.heightIn(min = if (compact) 62.dp else 97.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label(raw, if (large) (size / LocalDensity.current.fontScale).toInt() else size, weight = 600, lines = 1)
                    Box(Modifier.padding(start = 5.dp).width(2.dp).height((size * .88).dp).background(colors.accent))
                }
                val day = LocalDate.parse(row.day)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Choice(row.category, 1.55f, true, !refund) { m.panel = Panel.Category }
                    Choice(row.payment, .92f) { m.panel = Panel.Payment }
                    Choice(if (day == m.today) "Today" else day.print("d MMM"), 1.08f) {
                        DatePickerDialog(context, { _, y, month, d -> set(row.copy(day = LocalDate.of(y,month + 1,d).toString())) },
                            day.year, day.monthValue - 1,day.dayOfMonth).apply {
                            datePicker.maxDate = System.currentTimeMillis()
                            if (base != null) datePicker.minDate = LocalDate.parse(base.day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }.show()
                    }
                }
                if (maximum != null) Label("Up to " + money(maximum,m.code) + " refundable", 15,
                    if (invalid) colors.alert else colors.faint, modifier = Modifier.padding(vertical = 12.dp))
                else Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { m.panel = Panel.Details },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Glyph(if (row.pinned) R.drawable.ic_pin else R.drawable.ic_plus,17,colors.accent)
                    Label(row.merchant.ifEmpty { row.note.ifEmpty { "Add details" } }, 15, colors.accent, lines = 1)
                }
                if (m.error.isNotBlank()) Label(m.error, 14, colors.alert)
            }
            Keypad(m, padHeight)
            Spacer(Modifier.height(if (compact) 9.dp else 18.dp))
            Action(if (amount == null) "Save " + row.kind.name.lowercase() else "Save " + money(amount, m.code),
                enabled = !invalid && amount != null && !m.busy) { m.commit() }
        }
    }
}

@Composable private fun RowScope.Choice(t: String, width: Float, active: Boolean = false, allow: Boolean = true, action: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val tint = if (active) colors.on else colors.text
    Row(Modifier.weight(width).fillMaxHeight().heightIn(min = 48.dp).clip(shape).background(if (active) colors.accent else colors.soft)
        .border(1.dp, if (active) colors.accent else colors.rule, shape).clickable(enabled = allow, onClick = action)
        .padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
        if (active && LocalConfiguration.current.screenWidthDp >= 380 && LocalDensity.current.fontScale <= 1.1f) {
            Glyph(when (t) {
                "Dining out" -> R.drawable.ic_utensils
                "Transport" -> R.drawable.ic_train_front
                "Groceries" -> R.drawable.ic_shopping_basket
                "Coffee" -> R.drawable.ic_coffee
                else -> R.drawable.ic_tags
            }, 16, tint)
        }
        Label(t, if (LocalConfiguration.current.screenWidthDp >= 360) 15 else 13, tint, 600,
            Modifier.weight(1f, fill = false), 2)
        if (allow && LocalDensity.current.fontScale <= 1.25f) Glyph(R.drawable.ic_chevron_down, 15, tint)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun Keypad(m: JournalModel, height: Dp) {
    val view = LocalView.current
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().height(height).clip(shape).background(colors.surface).border(1.dp, colors.rule, shape)) {
        listOf("123","456","789",".0D").forEachIndexed { i, line ->
            if (i > 0) HorizontalDivider(color = colors.rule)
            Row(Modifier.weight(1f)) {
                line.forEachIndexed { j, c ->
                    if (j > 0) VerticalDivider(color = colors.rule)
                    val del = c == 'D'
                    val press = remember { MutableInteractionSource() }
                    val pressed by press.collectIsPressedAsState()
                    val scaleFactor by animateFloatAsState(
                        if (pressed && !m.prefs.reduced) .90f else 1f, tween(if (pressed) 60 else 140), label = "Key press")
                    Box(Modifier.weight(1f).fillMaxHeight().graphicsLayer {
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                    }.combinedClickable(
                        interactionSource = press, indication = LocalIndication.current,
                        role = Role.Button, onLongClickLabel = if (del) "Clear amount" else null,
                        onLongClick = if (del) ({ m.input("CLEAR") }) else null,
                        enabled = c != '.' || scale(m.code) > 0,
                        onClick = {
                            if (m.prefs.vibration) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            m.input(if (del) "DEL" else c.toString())
                        }), contentAlignment = Alignment.Center) {
                        if (del) Glyph(R.drawable.ic_delete,27,colors.accent,"Backspace")
                        else if (c != '.' || scale(m.code) > 0) Label(c.toString(),
                            if (LocalDensity.current.fontScale > 1.4f) 19 else 27, weight = 600)
                    }
                }
            }
        }
    }
}
