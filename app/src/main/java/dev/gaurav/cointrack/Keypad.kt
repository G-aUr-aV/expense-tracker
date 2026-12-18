package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun Keypad(m: JournalModel, height: Dp) {
    val view = LocalView.current
    val gap = if (height >= 240.dp) 8.dp else if (height >= 204.dp) 4.dp else 0.dp
    Column(Modifier.fillMaxWidth().height(height), verticalArrangement = Arrangement.spacedBy(gap)) {
        listOf("123","456","789",".0D").forEach { line ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.forEach { c ->
                    val del = c == 'D'
                    val press = remember { MutableInteractionSource() }
                    val pressed by press.collectIsPressedAsState()
                    val scaleFactor by animateFloatAsState(
                        if (pressed && !m.prefs.reduced) .90f else 1f, tween(colors.duration(if (pressed) 60 else 140)), label = "Key press")
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).graphicsLayer {
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                    }.background(if (del) colors.soft else colors.surface).combinedClickable(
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
