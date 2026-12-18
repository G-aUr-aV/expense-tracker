package dev.gaurav.cointrack

import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.time.LocalDate

// The Material calendar uses midnight UTC even if the purchase was made in another time zone.
private const val DAY_MILLIS = 86_400_000L
internal fun LocalDate.calendarMillis() = toEpochDay() * DAY_MILLIS
internal fun calendarDate(millis: Long) = LocalDate.ofEpochDay(Math.floorDiv(millis, DAY_MILLIS))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChooseDate(
    date: LocalDate,
    first: LocalDate = LocalDate.of(1900, 1, 1),
    last: LocalDate = LocalDate.of(9999, 12, 31),
    dismiss: () -> Unit,
    select: (LocalDate) -> Unit
) {
    val range = remember(first, last) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = calendarDate(utcTimeMillis) in first..last
            override fun isSelectableYear(year: Int) = year in first.year..last.year
        }
    }
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date.coerceIn(first, last).calendarMillis(),
        yearRange = first.year..last.year,
        selectableDates = range
    )
    val chosen = picker.selectedDateMillis?.let(::calendarDate)
    DatePickerDialog(
        onDismissRequest = dismiss,
        confirmButton = {
            TextButton(enabled = chosen != null && chosen in first..last, onClick = {
                chosen?.let(select)
                dismiss()
            }) { Text("Use date") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } }
    ) { DatePicker(state = picker) }
}
