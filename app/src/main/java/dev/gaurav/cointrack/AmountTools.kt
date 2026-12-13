package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable internal fun BudgetPreview(m: JournalModel, row: Entry, amount: Long?, tight: Boolean) {
    val remaining = remember(m.book, row.id, row.day, row.category, row.kind) { m.book!!.budgetBefore(row) }
    if (m.hidden || amount == null || remaining == null) {
        Spacer(Modifier.height(if(tight) 7.dp else 20.dp))
        return
    }
    val after = remaining - row.copy(amount=amount).spent()
    val message = if (after < 0) "over budget" else "left in budget"
    Label(m.label(abs(after)) + " " + message + " after saving",13,
        if(after<0) colors.alert else colors.faint,600,
        Modifier.fillMaxWidth().padding(vertical=if(tight) 4.dp else 8.dp),center=true)
}

@Composable internal fun CalculatorSheet(m: JournalModel, draft: Draft) {
    var expr by rememberSaveable { mutableStateOf(draft.raw) }
    val result = remember(expr,m.code) { calculateAmount(expr,m.code) }
    val position = rememberScrollState()
    LaunchedEffect(expr) { position.scrollTo(position.maxValue) }
    Sheet(m,"Calculator") {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface).padding(16.dp),
            horizontalAlignment=Alignment.End) {
            Label(expr.ifBlank { "0" },20,colors.faint,modifier=Modifier.horizontalScroll(position),lines=1)
            val message = when {
                result!=null -> money(result,m.code)
                expr.isBlank() || expr.last() in "+−×÷" -> "…"
                expr.substringAfterLast('÷').toBigDecimalOrNull()?.signum()==0 && '÷' in expr -> "Can’t divide by zero"
                else -> "Enter a positive amount within the limit"
            }
            Label(message,if(result==null || message.length>14) 18 else 30,weight=700,modifier=Modifier.padding(top=6.dp))
        }
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("789÷","456×","123−",".0D+").forEach { line ->
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    line.forEach { key ->
                        val op = key in "+−×÷"
                        val available = key!='.' || scale(m.code)>0
                        Box(Modifier.weight(1f).heightIn(min=56.dp).clip(RoundedCornerShape(16.dp))
                            .background(if(op) colors.soft else colors.surface)
                            .clickable(enabled=available,role=Role.Button) {
                                expr=mathKey(expr,if(key=='D') "Delete" else key.toString(),m.code)
                            },contentAlignment=Alignment.Center) {
                            if(key=='D') Glyph(R.drawable.ic_delete,23,colors.accent,"Delete digit")
                            else if(available) Label(key.toString(),23,if(op) colors.accent else colors.text,600)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.heightIn(min=52.dp).clickable(role=Role.Button) { expr="" }.padding(8.dp),
                contentAlignment=Alignment.Center) { Label("Clear",16,colors.accent,600) }
            Box(Modifier.weight(1f)) {
                Action(if (result==null) "Use amount" else "Use "+money(result,m.code),enabled=result!=null) {
                    result?.let {
                        m.draft=draft.copy(raw=number(it,m.code))
                        m.back()
                    }
                }
            }
        }
    }
}
