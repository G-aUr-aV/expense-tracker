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
        Box(Modifier.padding(horizontal=18.dp,vertical=12.dp).fillMaxWidth().height(214.dp).clip(RoundedCornerShape(28.dp))) {
            Horizon(colors.night,Modifier.matchParentSize())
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

@Composable fun Capture(m: JournalModel, draft: Draft) {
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
        val tight = maxHeight < 630.dp
        val padHeight = if (tight) 192.dp else if (compact) 202.dp else 234.dp
        Column(Modifier.fillMaxSize()
            .graphicsLayer { translationY = (1f - motion.value) * 40.dp.toPx(); alpha = .65f + motion.value * .35f }
            .background(colors.paper).padding(horizontal = if(small) 12.dp else 20.dp)
            .padding(bottom=if(compact) 8.dp else 22.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth().heightIn(min=if(compact) 52.dp else 70.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    RoundIcon(R.drawable.ic_x,"Close") { m.back() }
                    val canSwitch = !refund && !draft.editing && row.statement==null && row.occurrence==null
                    Row(Modifier.weight(1f).heightIn(min=48.dp).clickable(enabled=canSwitch,role=Role.Button,
                        onClickLabel="Change entry type") { m.panel=Panel.Type },
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        Label((if(draft.editing) "Edit " else "") + row.kind.name,18,weight=700)
                        if(canSwitch) Glyph(R.drawable.ic_chevron_down,17,colors.faint)
                    }
                    val day=LocalDate.parse(row.day)
                    Row(Modifier.heightIn(min=48.dp).clickable(role=Role.Button) {
                        DatePickerDialog(context,{ _,y,month,d -> set(row.copy(day=LocalDate.of(y,month+1,d).toString())) },
                            day.year,day.monthValue-1,day.dayOfMonth).apply {
                            datePicker.maxDate=System.currentTimeMillis()
                            if(base!=null) datePicker.minDate=LocalDate.parse(base.day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }.show()
                    },horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Glyph(R.drawable.ic_calendar_days,17,colors.faint)
                        Label(if(day==m.today) "Today" else day.print("d MMM"),15,colors.faint,600)
                    }
                }
                if(draft.shared) Label("Shared receipt · Check details before saving",13,colors.accent,600)
                val raw=symbol(m.code)+draft.raw.ifBlank { "0" }
                val size=when { raw.length>12 -> 26; raw.length>8 -> 35; raw.length>6 || compact -> 46; else -> 66 }
                BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min=if(tight) 52.dp else if(compact) 64.dp else 110.dp)) {
                    val fontScale=LocalDensity.current.fontScale
                    val limit=(maxWidth.value-66f)/(raw.length*.62f)
                    val fitted=minOf(size.toFloat(),limit)
                    Row(Modifier.align(Alignment.Center).padding(end=if(raw.length>6) 38.dp else 0.dp)
                        .heightIn(min=48.dp).clickable(role=Role.Button,onClickLabel="Calculate amount") {
                            m.panel=Panel.Calculator
                        },verticalAlignment=Alignment.CenterVertically) {
                        Label(raw,(fitted/fontScale.coerceAtLeast(1f)).toInt(),
                            if(draft.raw.isEmpty()) colors.faint else colors.text,600,lines=1)
                        Box(Modifier.padding(start=4.dp).width(2.dp).height((fitted*.78).dp).background(colors.accent))
                    }
                    RoundIcon(R.drawable.ic_calculator,"Calculator",Modifier.align(Alignment.CenterEnd)) {
                        m.panel=Panel.Calculator
                    }
                }
                val transfer=row.kind==Kind.Transfer
                val enabled=if(transfer) row.statement==null else !refund
                Row(Modifier.align(Alignment.CenterHorizontally).heightIn(min=48.dp)
                    .clip(RoundedCornerShape(25.dp)).background(colors.soft).clickable(enabled=enabled) {
                        m.panel=if(transfer) Panel.Destination else Panel.Category
                    }.padding(horizontal=17.dp,vertical=7.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Glyph(if(transfer) R.drawable.ic_arrow_right else categoryArt(row.category).first,18,colors.accent)
                    Label(if(transfer) "To "+(m.book!!.source(row.destination)?.displayName() ?: "another account") else row.category,
                        16,colors.accent,600,Modifier.weight(1f,false))
                    if(enabled) Glyph(R.drawable.ic_chevron_down,16,colors.accent)
                }
                BudgetPreview(m,row,amount,compact)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surface)
                    .padding(horizontal=13.dp,vertical=3.dp)) {
                    if(!transfer && !refund) {
                        Row(Modifier.heightIn(min=if(tight) 50.dp else 66.dp),verticalAlignment=Alignment.CenterVertically) {
                            Row(Modifier.weight(1f).heightIn(min=if(tight) 48.dp else 56.dp).clickable(onClickLabel="Change merchant") {
                                m.panel=Panel.Details
                            },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                if(row.merchant.isBlank()) Box(Modifier.size(44.dp),contentAlignment=Alignment.Center) {
                                    Glyph(R.drawable.ic_shopping_bag,21,colors.faint)
                                } else Box(Modifier.width(48.dp),contentAlignment=Alignment.Center) {
                                    MerchantIcon(row.merchant,row.category,37)
                                }
                                Column(Modifier.weight(1f)) {
                                    Label(row.merchant.ifBlank { if(row.kind==Kind.Income) "Source" else "Merchant" },
                                        16,weight=600,lines=2)
                                    if(row.note.isNotBlank()) Label(row.note,13,colors.faint,lines=1)
                                }
                                Glyph(R.drawable.ic_chevron_down,18,colors.faint)
                            }
                            Spacer(Modifier.width(14.dp))
                            RoundIcon(if(row.pinned) R.drawable.ic_pin else R.drawable.ic_pencil,"Note and pin") {m.panel=Panel.Extras}
                        }
                        HorizontalDivider(color=colors.rule)
                    }
                    QuickPick(m,draft,tight)
                }
                if(maximum!=null) Label("Up to " + money(maximum,m.code) + " refundable",14,
                    if(invalid) colors.alert else colors.faint,modifier=Modifier.padding(top=6.dp))
                if(m.error.isNotBlank()) Label(m.error,14,colors.alert)
            }
            Keypad(m,padHeight)
            Spacer(Modifier.height(if(compact) 9.dp else 18.dp))
            Action(if(amount==null) "Save " + row.kind.name.lowercase() else "Save " + money(amount,m.code),
                enabled=!invalid && amount!=null && !m.busy) { m.commit() }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun Keypad(m: JournalModel, height: Dp) {
    val view = LocalView.current
    Column(Modifier.fillMaxWidth().height(height)) {
        listOf("123","456","789",".0D").forEach { line ->
            Row(Modifier.weight(1f)) {
                line.forEach { c ->
                    val del = c == 'D'
                    val press = remember { MutableInteractionSource() }
                    val pressed by press.collectIsPressedAsState()
                    val scaleFactor by animateFloatAsState(
                        if (pressed && !m.prefs.reduced) .90f else 1f, tween(if (pressed) 60 else 140), label = "Key press")
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).graphicsLayer {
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
