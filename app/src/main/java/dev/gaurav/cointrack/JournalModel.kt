package dev.gaurav.cointrack

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth

private val draftJson = Json { ignoreUnknownKeys = true }

enum class Screen { Today, Review, Recap, Budgets, Settings, Appearance, Categories, Expense, Data, Cloud, Wallet, Plans, Statement }
enum class Panel { Calculator, Filters, Month, Category, Payment, Details, Extras, Currency, NewCategory, Limit, Delete, Backup, Restore, Export, Replace, Account, Routine, Duplicate, Type, Destination, Day, CloudPassword, CloudSheets, Disconnect }

class JournalModel(app: Application, private val state: SavedStateHandle) : AndroidViewModel(app) {
    private val store = LedgerStore(app)
    var book by mutableStateOf<Ledger?>(null, referentialEqualityPolicy())
        private set
    val prefs get() = book?.prefs ?: Preferences()
    private var pendingAppearance by mutableStateOf<Appearance?>(null)
    private var welcomeChoice by mutableStateOf(state.get<String>("scene"))
    val appearance: Appearance
        get() {
            val current = pendingAppearance ?: prefs.appearance()
            if (prefs.currency.isNotEmpty()) return current
            val choice = Edition.entries.find { it.id == welcomeChoice } ?: return current
            return current.copy(edition = choice)
        }

    fun previewScene(scene: Edition) {
        if (prefs.currency.isNotEmpty() || busy) return
        welcomeChoice = scene.id
        state["scene"] = scene.id
    }

    val code get() = prefs.currency.ifEmpty { "INR" }
    val files = Transfer()
    val entries get() = book?.entries.orEmpty()
    var today by mutableStateOf(LocalDate.now())
    // Wallet, Budgets and Recap can open a scoped review without replacing a saved search.
    private data class ReportFocus(val origin: Screen, val report: ReviewState)
    private var focus by mutableStateOf<ReportFocus?>(null)
    var mainReport by mutableStateOf(ReviewState())
        private set
    val report get() = focus?.report ?: mainReport
    private var browsing by mutableStateOf(state.get<String>("homeDate")?.let(LocalDate::parse))
    val homeDate: LocalDate get() = browsing?.coerceAtMost(today) ?: today

    fun browse(date: LocalDate) {
        if (date > today) return
        browsing = date.takeUnless { it == today }
        state["homeDate"] = browsing?.toString()
    }

    fun reviewMonth() {
        if (busy) return
        focus = null
        mainReport = ReviewState(YearMonth.from(homeDate))
        go(Screen.Review)
    }

    fun refreshDate(date: LocalDate) {
        if (date == today) return
        if (report.month == YearMonth.from(today) && report.label.isEmpty() && !report.searching && panel == null) {
            report.month = YearMonth.from(date)
        }
        today = date
    }
    var screen by mutableStateOf(Screen.Today)
    var panel by mutableStateOf<Panel?>(null)
    var selected by mutableStateOf("")
        private set
    private var linkedFrom: String? = null

    fun reviewPurchases(group: ReportGroup, name: String, account: Source? = null) {
        if (busy || name.isBlank()) return
        val month = if (account != null) YearMonth.from(today) else report.month
        focus = ReportFocus(screen, ReviewState(month, group, name, ReportFilters(accountId = account?.id)))
        go(Screen.Review)
    }

    fun resetReport() {
        mainReport = ReviewState(report.month)
        focus = null
    }

    var hidden by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    var message by mutableStateOf("")
    val feedback get() = if (hidden && purchaseMessage) "Saved" else message
    private var purchaseMessage = false
    var savedId by mutableStateOf<String?>(null)
    var priorTotal by mutableStateOf<Long?>(null)
    var feedbackId by mutableIntStateOf(0)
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
    private var returnToDay = false

    fun openDay(day: Int) {
        if (busy) return
        report.day = day.coerceIn(1, report.month.lengthOfMonth())
        panel = Panel.Day
    }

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
        if (!busy && draft?.isEmpty() == true && panel == null) draft = null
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

    fun change(after: () -> Unit = {}, write: Accounting.() -> Unit) =
        transact(after) { store.change(book, write) }

    fun settings(next: Preferences, after: () -> Unit = {}) =
        transact(after) { store.preferences(requireNotNull(book), next) }

    private fun transact(after: () -> Unit, operation: suspend () -> Ledger) {
        if (busy) return
        error = ""
        busy = true
        viewModelScope.launch {
            try {
                val latest = operation()
                val changed = book !== latest
                book = latest
                if (changed) runCatching { CloudStore(getApplication()).request() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LedgerLimit) {
                error = e.message.orEmpty()
                return@launch
            } catch (_: Exception) {
                error = if (book == null) "Couldn’t open your ledger." else "Couldn’t save changes. Try again."
                return@launch
            } finally {
                busy = false
            }
            after()
        }
    }

    // Gallery changes are immediate. While Room writes, keep the latest complete selection and
    // never reload up to 100,000 entries to change a color. Other mutations use the same busy gate.
    fun style(transform: (Appearance) -> Appearance) {
        if (book == null || (busy && pendingAppearance == null)) return
        val next = transform(appearance)
        if (next == appearance) return
        pendingAppearance = next
        if (busy) return
        busy = true
        error = ""
        viewModelScope.launch {
            try {
                while (true) {
                    val value = pendingAppearance ?: break
                    val data = prefs.copy(theme = value.mode.key, edition = value.edition.id, reduced = value.reduced)
                    book = store.preferences(requireNotNull(book), data)
                    if (value == pendingAppearance) break
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                error = "Couldn’t save appearance. Choose the theme again."
            } finally {
                pendingAppearance = null
                busy = false
                runCatching { CloudStore(getApplication()).request() }
            }
        }
    }

    fun tell(text: String, revert: (Accounting.() -> Unit)? = null) {
        dismiss()
        undo = revert
        message = text
        feedbackId++
    }

    fun dismiss() {
        message = ""
        purchaseMessage = false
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
        if (busy && pendingAppearance == null) return
        if (to == Screen.Expense) {
            previous = screen
            returnToDay = panel == Panel.Day
        }
        if (to != Screen.Expense && to != Screen.Review) focus = null
        screen = to
        panel = null
        error = ""
    }
    fun back() {
        if (busy && pendingAppearance == null) return
        error = ""
        when {
            panel != null -> { files.clear(); panel = null }
            draft != null -> draft = null
            screen == Screen.Today && homeDate != today -> browse(today)
            screen == Screen.Expense && linkedFrom != null -> {
                selected = requireNotNull(linkedFrom)
                linkedFrom = null
            }
            screen == Screen.Expense -> {
                screen = previous
                if (returnToDay) panel = Panel.Day
            }
            screen == Screen.Statement -> go(statementFrom)
            screen == Screen.Plans -> go(plansFrom)
            screen == Screen.Wallet -> go(walletFrom)
            screen == Screen.Cloud -> go(Screen.Data)
            screen in listOf(Screen.Appearance, Screen.Categories, Screen.Data) -> go(Screen.Settings)
            screen == Screen.Recap -> go(Screen.Review)
            screen == Screen.Review && focus != null -> go(requireNotNull(focus).origin)
            screen == Screen.Review && report.label.isNotBlank() -> report.label = ""
            screen == Screen.Review && report.searching -> resetReport()
            else -> go(Screen.Today)
        }
    }
    fun view(row: Entry) {
        if (busy) return
        dismiss()
        linkedFrom = null
        selected = row.id
        go(Screen.Expense)
    }

    fun follow(row: Entry) {
        if (busy) return
        linkedFrom = if (linkedFrom == row.id) null else linkedFrom ?: selected
        selected = row.id
    }

    fun start(source: Entry? = null, edit: Boolean = false, refund: Boolean = false, date: LocalDate = today) {
        if (busy || draft != null) return
        dismiss()
        error = ""
        draft = requireNotNull(book).createDraft(source, edit, refund, date)
    }

    fun choose(payment: Payment) {
        draft = draft?.payingWith(payment) ?: return
        error = ""
    }

    fun merchant(name: String) {
        draft = draft?.withMerchant(name, requireNotNull(book)) ?: return
    }

    fun useRoutine(r: Routine) {
        if (busy) return
        panel = null
        if (draft == null) start()
        draft = draft?.withRoutine(r, requireNotNull(book)) ?: return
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
        val previous = draft ?: return
        val next = previous.withKey(key, code)
        if (next != previous) {
            draft = next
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
        try {
            requireNotNull(book).checkChange(row)
        } catch (_: IllegalArgumentException) {
            error = "Check the amount, category and dates against linked refunds."
            return
        }
        val prior = entries.sumOf { if (it.day == row.day) it.spent() else 0L }
        val confirmation = if (hidden) "Saved" else money(amount, code) + " saved · " + book!!.paidWith(row)
        change({
            draft = null
            panel = null
            if (!d.editing && screen == Screen.Expense) go(previous)
            tell(confirmation) { if (old == null) remove(row) else save(old) }
            purchaseMessage = true
            if (screen == Screen.Today) {
                browse(LocalDate.parse(row.day))
                savedId = row.id
                priorTotal = prior.takeUnless { prefs.reduced }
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
    override fun onCleared() { files.clear(); store.close() }
}
