package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable fun MerchantPicker(m: JournalModel,d: Draft) {
    val expense=d.row.kind==Kind.Expense
    var text by rememberSaveable { mutableStateOf("") }
    val query=text.trim()
    val recent=remember(m.entries,m.book?.routines,d.row.kind) {
        val history=m.entries.asSequence().filter { it.kind==d.row.kind }.map { it.merchant }
        val rules=if(expense) m.book!!.routines.asSequence().filter { it.rule }.map { it.merchant } else emptySequence()
        (history+rules).filter(String::isNotBlank).distinctBy { it.lowercase() }.toList()
    }
    fun use(name: String) { m.merchant(name); m.back() }
    Sheet(m,if(expense) "Merchant" else "Income source") {
        Input("Search or enter a name",text) { text=it }
        val matches=recent.filter { it.contains(query,true) && merchantBrand(it)==null }.take(5)
        if(query.isNotEmpty()) Action("Use “$query”") { use(query) }
        if(query.isEmpty() && d.row.merchant.isNotEmpty()) {
            Option(R.drawable.ic_x,"Remove "+d.row.merchant) { use("") }
        }
        if(matches.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                matches.forEach { name -> Pill(name,false) {use(name)} }
            }
        }
        if(expense) {
            val all=merchants.filter { it.name.contains(query,true) }.sortedBy { brand ->
                recent.indexOfFirst { it.equals(brand.name,true) }.takeIf { it>=0 } ?: Int.MAX_VALUE
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns=when {
                    LocalDensity.current.fontScale>1.35f -> 2
                    maxWidth<330.dp || LocalDensity.current.fontScale>1.1f -> 3
                    else -> 4
                }
                Column {
                    all.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { brand ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                    .clickable { use(brand.name) }.padding(vertical=10.dp,horizontal=2.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally,
                                    verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                    MerchantIcon(brand.name,brand.category,43)
                                    Label(brand.name,13,weight=600,center=true)
                                }
                            }
                            repeat(columns-row.size) {Spacer(Modifier.weight(1f))}
                        }
                    }
                }
            }
        }
        if(expense && !d.editing && !d.shared && d.row.occurrence==null && query.isEmpty()) {
            val presets=m.book!!.routines.filter {
                it.frequency==Frequency.Once && (!it.rule || it.amount!=null)
            }
            if(presets.isNotEmpty()) {
                Label("Routines",14,colors.faint)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    presets.forEach { r ->
                        val price=r.amount?.let { m.label(it) } ?: r.category
                        Pill(r.title()+" · "+price,false) { m.useRoutine(r) }
                    }
                }
            }
        }
    }
}
