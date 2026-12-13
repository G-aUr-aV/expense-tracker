package dev.gaurav.cointrack

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth

@Serializable
data class Draft(val row: Entry, val raw: String = "", val editing: Boolean = false)

enum class Screen { Today, Review, Budgets, Settings, Appearance, Categories, Expense, Data }
enum class Panel { Category, Payment, Details, Currency, NewCategory, Limit, Delete, Backup, Restore, Export, Replace }

class JournalModel(app: Application, private val state: SavedStateHandle) : AndroidViewModel(app) {
    private val database = Room.databaseBuilder(app, Accounts::class.java, "cointrack.db").build()
    var book by mutableStateOf<Ledger?>(null)
        private set
    val prefs get() = book?.prefs ?: Preferences()
    val code get() = prefs.currency.ifEmpty { "INR" }
    val files = Transfer()
    val entries get() = book?.entries.orEmpty()
    var today by mutableStateOf(LocalDate.now())
    var month by mutableStateOf(YearMonth.now())
    var screen by mutableStateOf(Screen.Today)
    var panel by mutableStateOf<Panel?>(null)
    var selected by mutableStateOf("")
    var fromBudget by mutableStateOf(false)
    var hidden by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    var message by mutableStateOf("")
    var savedId by mutableStateOf<String?>(null)
    var priorTotal by mutableStateOf<Long?>(null)
    var feedbackId by mutableIntStateOf(0)
    var filter by mutableStateOf("")
    var search by mutableStateOf("")
    var section by mutableIntStateOf(0)
    var searching by mutableStateOf(false)
    var budgetCategory by mutableStateOf("")
    var newName by mutableStateOf("")
    private var previous = Screen.Today
    private var shortcut = false
    private var undo: (Accounting.() -> Unit)? = null
    private var current by mutableStateOf(state.get<String>("draft")?.let { Json.decodeFromString<Draft>(it) })
    var draft: Draft?
        get() = current
        set(value) {
            current = value
            state["draft"] = value?.let { Json.encodeToString(it) }
        }

    init {
        load()
    }

    fun load() {
        change({
            hidden = prefs.hide
            if (prefs.currency.isNotEmpty() && draft == null && (shortcut || prefs.quick)) start()
            shortcut = false
        }) { }
    }

    fun launchAdd() {
        if (book == null) shortcut = true
        else if (prefs.currency.isNotEmpty() && draft == null && !busy && panel == null) start()
    }

    fun change(after: () -> Unit = {}, write: Accounting.() -> Unit) {
        if (busy) return
        error = ""
        busy = true
        viewModelScope.launch {
            try {
                val latest = withContext(Dispatchers.IO) {
                    database.runInTransaction(java.util.concurrent.Callable {
                        database.dao().run {
                            write()
                            snapshot()
                        }
                    })
                }
                book = latest
                busy = false
                after()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = if (book == null) "Couldn’t open your ledger." else "Couldn’t save changes. Try again."
            } finally {
                busy = false
            }
        }
    }

    fun settings(next: Preferences, after: () -> Unit = {}) = change(after) { save(next) }

    fun tell(text: String, revert: (Accounting.() -> Unit)? = null) {
        dismiss()
        undo = revert
        message = text
        feedbackId++
    }

    fun dismiss() {
        message = ""
        undo = null
        savedId = null
        priorTotal = null
    }
    fun canUndo() = undo != null
    fun revert() {
        val action = undo ?: return
        change({ tell("Undone") }, action)
    }

    fun go(to: Screen) {
        if (busy) return
        if (to == Screen.Expense) previous = screen
        if (to != Screen.Expense && to != Screen.Review) {
            if (fromBudget) filter = ""
            fromBudget = false
        }
        screen = to
        panel = null
        error = ""
    }
    fun back() {
        if (busy) return
        error = ""
        when {
            panel != null -> { files.clear(); panel = null }
            draft != null -> draft = null
            screen == Screen.Expense -> go(previous)
            screen in listOf(Screen.Appearance, Screen.Categories, Screen.Data) -> go(Screen.Settings)
            screen == Screen.Review && fromBudget -> go(Screen.Budgets)
            screen == Screen.Review && filter.isNotBlank() -> filter = ""
            screen == Screen.Review && searching -> { searching = false; search = "" }
            else -> go(Screen.Today)
        }
    }
    fun view(row: Entry) {
        if (busy) return
        dismiss()
        selected = row.id
        go(Screen.Expense)
    }

    fun start(source: Entry? = null, edit: Boolean = false, refund: Boolean = false) {
        if (busy || draft != null) return
        dismiss()
        error = ""
        val last = entries.firstOrNull { it.kind == Kind.Expense }
        val initial = Entry(amount = 0, category = last?.category ?: expenses.first(),
            payment = last?.payment ?: if (code == "INR") "UPI" else "Card", day = today.toString())
        draft = when {
            source == null -> Draft(initial)
            edit -> Draft(source, number(source.amount, code), true)
            refund -> Draft(initial.copy(kind = Kind.Refund, category = source.category, payment = source.payment,
                parent = source.id, merchant = source.merchant))
            else -> Draft(initial.copy(category = source.category, payment = source.payment, kind = source.kind,
                merchant = source.merchant, note = source.note), number(source.amount, code))
        }
    }
    fun input(key: String) {
        if (busy) return
        val d = draft ?: return
        val raw = when (key) {
            "DEL" -> d.raw.dropLast(1)
            "CLEAR" -> ""
            "." -> if ('.' in d.raw || scale(code) == 0) return else d.raw.ifEmpty { "0" } + "."
            else -> (if (d.raw == "0") "" else d.raw) + key
        }
        if (raw.substringBefore('.').length <= 9 && raw.substringAfter('.', "").length <= scale(code)) {
            draft = d.copy(raw = raw)
            error = ""
        }
    }
    fun commit() {
        val d = draft ?: return
        val amount = parseAmount(d.raw, code) ?: return
        val row = d.row.copy(amount = amount, merchant = d.row.merchant.trim(), note = d.row.note.trim())
        val old = entries.find { it.id == row.id }
        val candidate = entries.filter { it.id != row.id } + row
        try {
            book!!.checkEntry(row, candidate.associateBy { it.id }, candidate.groupBy { it.parent })
        } catch (_: IllegalArgumentException) {
            error = "Check the amount, category and dates against linked refunds."
            return
        }
        val prior = entries.filter { it.day == today.toString() }.sumOf { it.spent() }
        val confirmation = if (hidden) "Saved" else money(amount, code) + " saved · " + row.payment
        change({
            draft = null
            if (!d.editing && screen == Screen.Expense) go(previous)
            tell(confirmation) { if (old == null) remove(row) else save(old) }
            if (screen == Screen.Today && row.day == today.toString() && !prefs.reduced) {
                savedId = row.id
                priorTotal = prior
            }
        }) { save(row) }
    }
    fun update(row: Entry) = change({ dismiss() }) { save(row) }

    fun delete(row: Entry) {
        if (entries.any { it.parent == row.id }) {
            error = "Remove the linked refunds first."
            return
        }
        change({
            go(previous)
            tell("Entry deleted") { save(row) }
        }) { remove(row) }
    }
    fun label(amount: Long) = if (hidden) "••••" else money(amount, code)
    override fun onCleared() { files.clear(); database.close() }
}
