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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role

@Composable fun Label(value: String, size: Int = 16, color: Color = colors.text, weight: Int = 500,
                      modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE, center: Boolean = false) {
    Text(value, modifier, color = color, style = typeStyle(size, weight),
        maxLines = lines, overflow = TextOverflow.Ellipsis,
        textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

/** Keep short control names intact inside a fixed cell, even with 200% system type. */
@Composable internal fun FittedLabel(value: String, size: Int, tint: Color, weight: Int, widthInEm: Float) {
    BoxWithConstraints {
        val limit = with(LocalDensity.current) { (maxWidth / widthInEm).toSp().value.toInt() }
        Label(value, minOf(size, limit.coerceAtLeast(8)), tint, weight, lines = 1, center = true)
    }
}

@Composable fun Heading(value: String, size: Int = 30, modifier: Modifier = Modifier) {
    Text(value, modifier, color = colors.text, style = typeStyle(size, 700))
}

@Composable
internal fun AmountTitle(value: String, preferred: Int, modifier: Modifier = Modifier, color: Color = colors.text) {
    BoxWithConstraints(modifier) {
        val scale = LocalDensity.current.fontScale
        val safe = maxWidth.value / (value.length.coerceAtLeast(1) * .64f * scale)
        val size = minOf(preferred, safe.toInt()).coerceAtLeast(14)
        Label(value, size, color, weight = 700)
    }
}

@Composable fun Glyph(id: Int, size: Int = 22, tint: Color = colors.text, description: String? = null) {
    Icon(painterResource(id), description, Modifier.size(size.dp), tint)
}
@Composable fun RoundIcon(id: Int, name: String, modifier: Modifier = Modifier, action: () -> Unit) {
    IconButton(onClick = action, modifier = modifier.size(48.dp)) { Glyph(id, description = name) }
}

@Composable fun Action(text: String, icon: Int = R.drawable.ic_check, primary: Boolean = true,
                       enabled: Boolean = true, action: () -> Unit) {
    val bg = if (primary) colors.accent else colors.soft
    val fg = if (primary) colors.on else colors.accent
    val shape = RoundedCornerShape(20.dp)
    Row(Modifier.fillMaxWidth().heightIn(min = if (primary) 58.dp else 52.dp)
        .clip(shape).background(if (enabled) bg else colors.soft)
        .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = action)
        .padding(10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        val color = if (enabled) fg else colors.faint
        Glyph(icon, if (primary) 24 else 20, color)
        Label(text, if (primary) 18 else 16, color, if (primary) 700 else 600)
    }
}

@Composable fun CardGroup(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(21.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface)
        .padding(horizontal = 16.dp, vertical = 8.dp), content = content)
}

@Composable fun Option(id: Int, text: String, sub: String = "", checked: Boolean? = null,
                       tint: Color = if (id == R.drawable.ic_trash2) colors.alert else colors.accent,
                       action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp)
        .semantics { if (checked != null) toggleableState = ToggleableState(checked) }
        .clickable(role = if (checked == null) Role.Button else Role.Switch,onClick = action).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Symbol(id, tint, 38)
        Column(Modifier.weight(1f)) {
            Label(text, weight = 600)
            if (sub.isNotEmpty()) Label(sub, 14, colors.faint)
        }
        if (checked != null) Switch(checked, onCheckedChange = null, colors=SwitchDefaults.colors(
            uncheckedThumbColor=colors.faint,uncheckedTrackColor=colors.rule,uncheckedBorderColor=colors.faint,
            checkedTrackColor=colors.accent,checkedThumbColor=colors.on))
        else Glyph(R.drawable.ic_chevron_right, 18, colors.faint)
    }
}
@Composable fun Top(text: String, icon: Int = R.drawable.ic_x, name: String = "Close", action: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Heading(text, 30, Modifier.weight(1f))
        RoundIcon(icon, name, action = action)
    }
}

@Composable fun Segments(items: List<String>, selected: Int, select: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.rule.copy(alpha=.54f)).padding(4.dp)) {
        items.forEachIndexed { i, value ->
            val active = i == selected
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                .background(if (active) colors.accent else Color.Transparent)
                .semantics { this.selected = active; role = Role.Tab }.clickable { select(i) }.padding(4.dp), contentAlignment = Alignment.Center) {
                Label(value, 14, if (active) colors.on else colors.faint, 600, center = true)
            }
        }
    }
}

@Composable
fun Symbol(id: Int, tint: Color, size: Int = 44) {
    Box(Modifier.size(size.dp).background(colors.tint(tint), RoundedCornerShape((size * .35f).dp)),
        contentAlignment = Alignment.Center) {
        Glyph(id, if (size < 40) 20 else 22, tint)
    }
}

fun Palette.categoryArt(category: String) = when (category) {
    "Dining out" -> R.drawable.ic_utensils to warm
    "Transport" -> R.drawable.ic_train_front to secondary
    "Groceries" -> R.drawable.ic_shopping_basket to positive
    "Coffee" -> R.drawable.ic_coffee to rose
    "Shopping" -> R.drawable.ic_shopping_bag to secondary
    "Bills" -> R.drawable.ic_lightbulb to accent
    "Health" -> R.drawable.ic_heart_pulse to rose
    "Leisure" -> R.drawable.ic_clapperboard to accent
    "Other" -> R.drawable.ic_circle_ellipsis to faint
    in incomes -> R.drawable.ic_briefcase_business to positive
    else -> R.drawable.ic_tags to secondary
}

@Composable fun Badge(category: String, size: Int = 44) {
    val (icon, tint) = colors.categoryArt(category)
    Symbol(icon, tint, size)
}

@Composable fun RecordRow(category: String, title: String, detail: String, amount: String, credit: Boolean, action: () -> Unit) {
    val enlarged = LocalDensity.current.fontScale > 1.35f
    val color = if (credit) colors.positive else colors.text
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(role = Role.Button, onClick = action).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
        MerchantIcon(title, category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Label(title, 17, weight = 600, lines = 2)
            Label(detail, 13, colors.faint)
            if (enlarged || amount.length > 14) Label(amount, 17, color, 600)
        }
        if (!enlarged && amount.length <= 14) Label(amount, if (amount.length > 10) 15 else 18, color, 600,
            modifier = Modifier.widthIn(max = 156.dp))
    }
}
@Composable fun Purchase(m: JournalModel, e: Entry, detail: String = m.book!!.receiptLabel(e)) {
    val credit = e.kind != Kind.Expense
    RecordRow(e.category, e.label(), detail, (if (e.kind == Kind.Transfer) "↔ " else if (credit) "+" else "−") + m.label(e.amount), credit) { m.view(e) }
}

@Composable fun EmptyState(icon: Int, title: String, description: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(64.dp).background(colors.soft, RoundedCornerShape(25.dp)), contentAlignment = Alignment.Center) {
            Glyph(icon, 32, colors.accent)
        }
        Heading(title, 27)
        Label(description, 16, colors.faint, center = true)
    }
}

@Composable fun Pill(text: String, active: Boolean, action: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.heightIn(min=48.dp).clip(shape).background(if (active) colors.accent else colors.soft)
        .semantics { selected = active; role = Role.Button }.clickable(onClick=action)
        .padding(horizontal=15.dp,vertical=8.dp),contentAlignment=Alignment.Center) {
        Label(text,14,if (active) colors.on else colors.accent,600,lines=2)
    }
}
