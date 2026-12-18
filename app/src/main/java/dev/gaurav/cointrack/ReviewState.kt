package dev.gaurav.cointrack

import androidx.compose.runtime.*
import java.time.YearMonth

/** Persist ids instead of enum ordinals: old backups keep the same pinned groups. */
enum class ReportGroup(val id: Int) {
    Entries(0), Categories(1), Merchants(2), Accounts(3), Methods(4);

    companion object {
        fun pinned(id: Int?): ReportGroup? = entries.find { it.id == id && it != Entries }
    }
}

/** Search and navigation state only. Money always comes from the current Room snapshot. */
class ReviewState(
    month: YearMonth = YearMonth.now(),
    group: ReportGroup = ReportGroup.Entries,
    label: String = "",
    filters: ReportFilters = ReportFilters()
) {
    var month by mutableStateOf(month)
    var group by mutableStateOf(group)
    var label by mutableStateOf(label)
    private var criteria by mutableStateOf(filters)
    var filters: ReportFilters
        get() = criteria
        set(value) {
            criteria = value
            showChart = false
        }
    var search by mutableStateOf("")
    var searching by mutableStateOf(false)
        private set
    var showChart by mutableStateOf(false)
    var calendar by mutableStateOf(false)
    var day by mutableIntStateOf(1)
    var recapPage by mutableIntStateOf(0)

    fun toggleSearch() {
        searching = !searching
        filters = ReportFilters()
        search = ""
        group = ReportGroup.Entries
    }
}
