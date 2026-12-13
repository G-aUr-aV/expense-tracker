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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role

private val sans = FontFamily(Font(R.font.dm_regular), Font(R.font.dm_medium, FontWeight.Medium),
    Font(R.font.dm_semibold, FontWeight.SemiBold), Font(R.font.dm_bold, FontWeight.Bold))

class Palette(val night: Boolean) {
    val paper = Color(if (night) 0xff101117 else 0xfff7f7f4)
    val text = Color(if (night) 0xfff7f7fb else 0xff181b23)
    val accent = Color(if (night) 0xff8de5cd else 0xff09614f)
    val on = Color(if (night) 0xff072921 else 0xffffffff)
    val faint = Color(if (night) 0xffacafbf else 0xff555e69)
    val rule = Color(if (night) 0xff30323d else 0xffe2e4e6)
    val surface = Color(if (night) 0xff1c1f29 else 0xffffffff)
    val soft = Color(if (night) 0xff233838 else 0xffd9f2e9)
    val alert = Color(if (night) 0xffffb79f else 0xff9d3221)
}
private val LocalPalette = staticCompositionLocalOf { Palette(true) }
val colors: Palette @Composable get() = LocalPalette.current

@Composable fun GroveTheme(night: Boolean, content: @Composable () -> Unit) {
    val p = remember(night) { Palette(night) }
    val base = if (night) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.text) {
        MaterialTheme(colorScheme = base.copy(primary = p.accent, onPrimary = p.on, background = p.paper,
            onBackground = p.text, surface = p.paper, onSurface = p.text, surfaceVariant = p.surface,
            onSurfaceVariant = p.faint, outline = p.rule, error = p.alert), content = content)
    }
}

@Composable fun Label(value: String, size: Int = 16, color: Color = colors.text, weight: Int = 500,
                      modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE, center: Boolean = false) {
    Text(value, modifier, color = color, fontFamily = sans, fontWeight = FontWeight(weight), fontSize = size.sp,
        letterSpacing = (if (size >= 42) -1.9 else if (size >= 18) -.45 else -.15).sp,
        lineHeight = (size * 1.24).sp, maxLines = lines, overflow = TextOverflow.Ellipsis,
        textAlign = if (center) TextAlign.Center else TextAlign.Start)
}
@Composable fun Heading(value: String, size: Int = 30, modifier: Modifier = Modifier) {
    Text(value, modifier, color = colors.text, fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = size.sp,
        lineHeight = (size * 1.18).sp, letterSpacing = (if (size >= 30) -1.15 else -.5).sp)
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
    val shape = RoundedCornerShape(18.dp)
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
        .border(1.dp, colors.rule, shape).padding(horizontal = 16.dp, vertical = 8.dp), content = content)
}

@Composable fun Option(id: Int, text: String, sub: String = "", checked: Boolean? = null,
                       action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = if (checked == null) Role.Button else Role.Switch,onClick = action).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(id, 21, colors.accent)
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

fun categoryArt(category: String) = when (category) {
        "Dining out" -> R.drawable.ic_utensils to 0xffffd2a3
        "Transport" -> R.drawable.ic_train_front to 0xffc7deff
        "Groceries" -> R.drawable.ic_shopping_basket to 0xffc6eacf
        "Coffee" -> R.drawable.ic_coffee to 0xffedcbea
        "Shopping" -> R.drawable.ic_shopping_bag to 0xffeed1f7
        "Bills" -> R.drawable.ic_lightbulb to 0xffffdfa2
        "Health" -> R.drawable.ic_heart_pulse to 0xffffcdc5
        "Leisure" -> R.drawable.ic_clapperboard to 0xffd2ccff
        "Other" -> R.drawable.ic_circle_ellipsis to 0xffdbdfcf
        in incomes -> R.drawable.ic_briefcase_business to 0xffc6eacf
        else -> R.drawable.ic_tags to 0xfffae2ab
    }
@Composable fun Badge(category: String) {
    val (id,color)=categoryArt(category)
    Box(Modifier.size(42.dp).background(Color(color), RoundedCornerShape(21.dp)), contentAlignment = Alignment.Center) {
        Glyph(id, 22, Color(0xff19342a))
    }
}
@Composable fun RecordRow(category: String, title: String, detail: String, amount: String, credit: Boolean, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(onClick = action).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
        MerchantIcon(title,category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Label(title, 17, weight = 600, lines = 2)
            Label(detail, 13, colors.faint)
        }
        Label(amount, if (amount.length > 10) 15 else 18, if (credit) colors.accent else colors.text, 600,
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
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.heightIn(min=48.dp).clip(shape).background(if (active) colors.accent else colors.soft)
        .semantics { selected = active; role = Role.Button }.clickable(onClick=action)
        .padding(horizontal=15.dp,vertical=8.dp),contentAlignment=Alignment.Center) {
        Label(text,14,if (active) colors.on else colors.accent,600,lines=2)
    }
}
