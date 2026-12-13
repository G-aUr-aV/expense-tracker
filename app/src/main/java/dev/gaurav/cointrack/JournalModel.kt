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

private val draftJson = Json { ignoreUnknownKeys = true }

@Serializable
data class Draft(val row: Entry, val raw: String = "", val editing: Boolean = false,
    val manualPayment: Boolean = false, val manualCategory: Boolean = false,
    val reason: String = "", val shared: Boolean = false)

enum class Screen { Today, Review, Budgets, Settings, Appearance, Categories, Expense, Data, Cloud, Wallet, Plans, Statement }
enum class Panel { Calculator, Filters, Category, Payment, Details, Extras, Currency, NewCategory, Limit, Delete, Backup, Restore, Export, Replace, Account, Routine, Duplicate, Type, Destination, Day, CloudPassword, CloudSheets, Disconnect }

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

    fun refreshDate(date: LocalDate) {
        if (date == today) return
        if (month == YearMonth.from(today) && filter.isEmpty() && !searching && panel == null) {
            month = YearMonth.from(date)
        }
        today = date
    }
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
    var filters by mutableStateOf(ReportFilters())
    private var searchOpen by mutableStateOf(false)
    var searching: Boolean
        get() = searchOpen
        set(open) {
            if (!open) { filters=ReportFilters(); search="" }
            searchOpen=open
        }
    var budgetCategory by mutableStateOf("")
    var newName by mutableStateOf("")
    var addingDestination = false
    var walletSection by mutableIntStateOf(0)
    var addingSection by mutableIntStateOf(0)
    var accountId by mutableStateOf<String?>(null)
    var routineSeed by mutableStateOf<Routine?>(null)
    var statementMonth by mutableStateOf(YearMonth.now())
    var statementFrom = Screen.Wallet
    var statementId by mutableStateOf("")
    var chartDay by mutableIntStateOf(1)
    var walletFrom = Screen.Today
    private var plansFrom = Screen.Today
    private var previous = Screen.Today
    private var shortcut = false
    var pending by mutableStateOf<(JournalModel.() -> Unit)?>(null)
        private set
    var reading by mutableStateOf(false)
        private set
    private var undo: (Accounting.() -> Unit)? = null
    private var current by mutableStateOf(state.get<String>("draft")?.let { draftJson.decodeFromString<Draft>(it) })
    var draft: Draft?
        get() = current
        set(value) {
            current = value
            state["draft"] = value?.let { draftJson.encodeToString(it) }
        }

    init {
        load()
    }

    fun load() {
        change({
            hidden = prefs.hide
            if (prefs.currency.isNotEmpty() && draft == null && pending == null && (shortcut || prefs.quick)) start()
            shortcut = false
        }) { }
    }

    fun queue(action: JournalModel.() -> Unit) {
        if (reading) return
        if (!busy && draft?.let { !it.editing && !it.shared && it.raw.isEmpty() && it.row.amount == 0L &&
            it.row.kind == Kind.Expense && it.row.note.isBlank() && it.row.merchant.isBlank() &&
            !it.manualPayment && !it.manualCategory && it.row.routineId == null } == true && panel == null) draft = null
        pending = action
        if (draft != null) error = "Finish or close this draft to open the next one."
    }

    fun deliverPending() {
        if (busy || reading || draft != null || panel != null || prefs.currency.isEmpty()) return
        val action = pending ?: return
        pending = null
        action()
    }

    fun receive(shared: String?, uri: android.net.Uri?) {
        reading = true
        viewModelScope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    val raw = if (uri == null) shared.orEmpty() else readScreenshot(getApplication(),uri)
                    parseReceipt(raw,code,today)
                }
                start()
                merchant(data.merchant)
                val d = draft ?: return@launch
                draft = d.copy(row=d.row.copy(day=data.date?.toString() ?: today.toString(),receiptHash=data.reference),
                    raw=data.amount?.let { number(it,code) }.orEmpty(),shared=true)
                if (data.amount == null) error = "Check the receipt and enter the amount."
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { tell("Couldn’t read the receipt. Try sharing the payment text.") }
            catch (_: LinkageError) { tell("Image reader unavailable. Try sharing text.") }
            finally { reading = false }
        }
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
                            snapshot().also { next -> book?.let { next.checkGrowthFrom(it) } }
                        }
                    })
                }
                val changed = book != latest
                book = latest
                if (changed) runCatching { CloudStore(getApplication()).request() }
                busy = false
                after()
            } catch (e: CancellationException) {
                throw e
            } catch (e: LedgerLimit) {
                error = e.message.orEmpty()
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
            screen == Screen.Expense -> { screen = previous }
            screen == Screen.Statement -> go(statementFrom)
            screen == Screen.Plans -> go(plansFrom)
            screen == Screen.Wallet -> go(walletFrom)
            screen == Screen.Cloud -> go(Screen.Data)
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
        val choice = book!!.quickChoices().first()
        val initial = Entry(amount = 0, category = last?.category ?: expenses.first(),
            payment = choice.method, sourceId = choice.sourceId, day = today.toString())
        draft = when {
            source == null -> Draft(initial)
            edit -> Draft(source, number(source.amount, code), true, true, true)
            refund -> Draft(initial.copy(kind = Kind.Refund, category = source.category, payment = source.payment,
                parent = source.id, merchant = source.merchant, sourceId = source.sourceId))
            else -> Draft(initial.copy(category = source.category, payment = source.payment, kind = source.kind,
                merchant = source.merchant, note = source.note, sourceId = source.sourceId).let {
                    if (book!!.usable(it.choice())) it.withPayment(book!!.normalize(it.choice())) else it.copy(sourceId = null)
                }, number(source.amount, code))
        }
    }
    fun choose(payment: Payment) {
        val d = draft ?: return
        val old = d.row.choice()
        if (payment == old) {
            draft = d.copy(manualPayment = true, reason = "Your choice")
            return
        }
        draft = d.copy(row = d.row.withPayment(payment), manualPayment = true, reason = "Your choice")
        error = ""
    }

    fun merchant(name: String) {
        val d = draft ?: return
        val text = name.trim().take(80)
        val suggestion = book!!.suggest(text)
        val row = d.row.copy(merchant = text)
        if (row.kind != Kind.Expense || d.row.merchant.equals(text,true)) {
            draft = d.copy(row = row)
            return
        }
        val value = if (d.manualPayment) row.choice() else suggestion.payment ?: book!!.quickChoices().first()
        val category = if (d.manualCategory) row.category else
            suggestion.category ?: merchantBrand(text)?.category ?: entries.firstOrNull { it.kind == Kind.Expense }?.category ?: expenses.first()
        draft = d.copy(row = row.withPayment(value).copy(category = category),
            reason = if (d.manualPayment) d.reason else suggestion.reason)
    }

    fun useRoutine(r: Routine) {
        if (busy) return
        panel = null
        if (draft == null) start()
        val d = draft ?: return
        val payment = book!!.normalize(Payment(r.sourceId, r.method))
        val active = book!!.usable(payment)
        val occurrence = r.nextDue(entries)?.toString()
        val pick = if (d.manualPayment || !active) d.row.choice() else payment
        draft = d.copy(row = d.row.withPayment(pick).copy(merchant = r.merchant,
            category = if (d.manualCategory) d.row.category else r.category,
            routineId = r.id, occurrence = occurrence),
            raw = d.raw.ifBlank { r.amount?.let { number(it,code) }.orEmpty() },
            reason = if (!active) "Check account" else if (d.manualPayment) "Your choice" else "Routine")
    }

    fun openWallet(page: Screen = Screen.Wallet) {
        if (page == Screen.Plans) {
            if (screen != Screen.Plans && screen != Screen.Statement) plansFrom = screen
        } else if (screen !in listOf(Screen.Wallet, Screen.Plans, Screen.Statement)) {
            walletFrom = screen
            val active = book?.paymentSources().orEmpty()
            if (active.none { it.type.section == walletSection }) walletSection = active.firstOrNull()?.type?.section ?: 0
        }
        go(page)
    }

    fun editAccount(account: Source? = null, section: Int = 0, destination: Boolean = false) {
        addingDestination = destination
        addingSection = section
        accountId = account?.id
        panel = Panel.Account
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
    fun commit(confirmed: Boolean = false) {
        val d = draft ?: return
        val amount = parseAmount(d.raw, code) ?: return
        val row = d.row.copy(amount = amount, merchant = d.row.merchant.trim(), note = d.row.note.trim())
        if (row.statement != null && row.day < row.statement) {
            error = "Choose a date on or after the statement."
            return
        }
        if (!confirmed && d.shared && entries.any { it.matchesReceipt(row) }) {
            panel = Panel.Duplicate
            return
        }
        val old = entries.find { it.id == row.id }
        val candidate = entries.filter { it.id != row.id } + row
        try {
            book!!.checkEntry(row, candidate.associateBy { it.id }, candidate.groupBy { it.parent })
        } catch (_: IllegalArgumentException) {
            error = "Check the amount, category and dates against linked refunds."
            return
        }
        val prior = entries.filter { it.day == today.toString() }.sumOf { it.spent() }
        val confirmation = if (hidden) "Saved" else money(amount, code) + " saved · " + book!!.paidWith(row)
        change({
            draft = null
            panel = null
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
