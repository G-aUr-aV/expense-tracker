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

@Composable fun Settings(m: JournalModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Top("Settings") { m.back() }
        val p = m.prefs
        Segments(listOf("System","Daylight","Night"), listOf("System","Daylight","Night").indexOf(p.theme)) {
            m.settings(p.copy(theme = listOf("System","Daylight","Night")[it]))
        }
        CardGroup {
            Option(R.drawable.ic_zap,"Open on keypad","Skip Today on launch",p.quick) { m.settings(p.copy(quick = !p.quick)) }
            Option(R.drawable.ic_vibrate,"Keypad feedback", checked = p.vibration) { m.settings(p.copy(vibration = !p.vibration)) }
            Option(R.drawable.ic_feather,"Reduce motion", checked = p.reduced) { m.settings(p.copy(reduced = !p.reduced)) }
        }
    }
}
@Composable fun Review(m: JournalModel, scroll: androidx.compose.foundation.lazy.LazyListState) {
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().padding(22.dp),state = scroll) {
        item { Top("Review") { m.back() } }
        items(m.entries.size) { Purchase(m,m.entries[it]) }
    }
}
@Composable fun Budgets(m: JournalModel) {
    EmptyState(R.drawable.ic_piggy_bank, "Set your first limit", "Choose a category and a monthly amount.")
}
