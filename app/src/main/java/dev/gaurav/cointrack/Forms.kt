package dev.gaurav.cointrack

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetFrame(
    m: JournalModel,
    container: Color = colors.paper,
    handle: @Composable (() -> Unit)? = {
        Box(Modifier.padding(top = 14.dp).size(42.dp, 4.dp).background(colors.faint, RoundedCornerShape(2.dp)))
    },
    content: @Composable ColumnScope.() -> Unit
) {
    val buttons = navigationButtonBar()
    ModalBottomSheet(
        onDismissRequest = { m.back() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = container, contentColor = colors.text,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), dragHandle = handle
    ) {
        // Material sheets live in their own Android window.
        (LocalView.current.parent as? DialogWindowProvider)?.window?.let { SystemBarIcons(it, buttons) }
        content()
    }
}

@Composable
internal fun SheetHeading(title: String, close: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Heading(title, 27, Modifier.weight(1f))
        RoundIcon(R.drawable.ic_x, "Close", action = close)
    }
}

@Composable
fun Sheet(m: JournalModel, title: String, content: @Composable ColumnScope.() -> Unit) {
    SheetFrame(m) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHeading(title, m::back)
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
