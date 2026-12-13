package dev.gaurav.cointrack

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

@Serializable enum class SourceType(val title: String, val methods: List<String>) {
    Bank("Bank account", listOf("UPI", "Bank")),
    Card("Credit card", listOf("Card")),
    RuPay("Credit card", listOf("UPI", "Card")),
    Debit("Debit card",listOf("Debit card"))
}

@Serializable
@Entity(tableName = "sources")
data class Source(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: SourceType,
    val preferred: String = type.methods.first(),
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val closing: Int = 0,
    val due: Int = 0,
    val product: String? = null,
    val lastFour: String? = null
) {
    fun choice(method: String = if (type == SourceType.Bank) "UPI" else preferred) = Payment(id, method)
    fun validate() {
        require(id.length in 1..80 && name.isNotBlank() && name.length <= 32 && name == name.trim())
        require(preferred in type.methods)
        require(product == null || productDetails() != null)
        require(lastFour == null || (type != SourceType.Bank && lastFour.matches(Regex("[0-9]{4}"))))
        require((closing == 0 && due == 0) ||
            (type.isCredit && closing in 1..31 && due in 1..31 && due != closing))
    }
}

@Serializable enum class Frequency { Once, Weekly, Monthly, Yearly }

@Serializable
@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val merchant: String,
    val category: String,
    val sourceId: String?,
    val method: String,
    val amount: Long? = null,
    val rule: Boolean = false,
    val frequency: Frequency = Frequency.Once,
    val firstDue: String? = null
) {
    fun title() = merchant.ifBlank { category }
    fun nextDue(rows: List<Entry>): LocalDate? {
        val start = firstDue?.let(LocalDate::parse) ?: return null
        val last = rows.asSequence().filter { it.routineId == id }.mapNotNull { it.occurrence }.maxOrNull()
            ?.let(LocalDate::parse) ?: return start
        // Always count from the original day, so a February renewal won't shift March's.
        val months = java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(last))
        return when (frequency) {
            Frequency.Weekly -> start.plusWeeks(java.time.temporal.ChronoUnit.WEEKS.between(start, last) + 1)
            Frequency.Monthly -> start.plusMonths(months + 1)
            Frequency.Yearly -> start.plusYears((last.year - start.year + 1).toLong())
            Frequency.Once -> null
        }
    }
}

data class Payment(val sourceId: String?, val method: String)
fun Entry.choice() = Payment(sourceId, payment)
fun Entry.withPayment(value: Payment) = copy(sourceId = value.sourceId, payment = value.method)
fun Ledger.source(id: String?) = if (id == null) null else sources.find { it.id == id }
fun Ledger.account(value: Payment) = source(value.sourceId)?.name ?: value.method
fun Ledger.paidWith(value: Payment) = source(value.sourceId)?.let { it.displayName() + " · " + value.method } ?: value.method
fun Ledger.paidWith(e: Entry) = paidWith(e.choice()) + (source(e.destination)?.let { " → " + it.name } ?: "")
// Keep the exact payment route in Details and exports. The feed only needs a short identifier.
fun Ledger.receiptLabel(e: Entry): String {
    val source=source(e.sourceId) ?: return paidWith(e)
    if(e.kind==Kind.Transfer || source.type==SourceType.RuPay) return paidWith(e)
    return if(source.type==SourceType.Bank && e.payment=="UPI") source.name+" · UPI" else source.displayName()
}

fun Ledger.usable(value: Payment) = if (value.sourceId == null) value.method in payments else
    source(value.sourceId)?.let { !it.archived && value.method in it.type.methods } == true

fun Ledger.quickChoices(): List<Payment> {
    val active = sources.filterNot { it.archived }
    val recent = entries.asSequence().filter { it.kind == Kind.Expense }.map { normalize(it.choice()) }
        .filter { usable(it) }.distinct().take(8).toList()
    val saved = active.map { it.choice() }
    val fallback = if (prefs.currency == "INR") "UPI" else "Card"
    return (active.filter { it.pinned }.map { it.choice() } + recent.take(1) +
        recent.filter { it.sourceId != null } + saved + recent + listOf(Payment(null, fallback), Payment(null, "Cash"))).distinct()
}

fun Ledger.normalize(payment: Payment): Payment =
    if (source(payment.sourceId)?.type == SourceType.Bank) payment.copy(method="UPI") else payment

data class Suggestion(val category: String?, val payment: Payment?, val reason: String)
fun Ledger.suggest(merchant: String): Suggestion {
    val name = merchant.trim()
    if (name.isEmpty()) return Suggestion(null, null, "")
    routines.find { it.rule && it.merchant.equals(name, true) }?.let {
        return Suggestion(it.category, normalize(Payment(it.sourceId,it.method)).takeIf(::usable), "Your rule")
    }
    if (!prefs.learn) return Suggestion(null, null, "")
    val history = entries.asSequence().filter { it.kind == Kind.Expense && it.merchant.equals(name, true) }.take(5).toList()
    val winner = history.groupingBy { normalize(it.choice()) }.eachCount().maxByOrNull { it.value }
    val confident = winner?.takeIf { history.size == 5 && it.value >= 4 && usable(it.key) }
    return Suggestion(history.firstOrNull()?.category, confident?.key,
        if (confident == null) "" else "${confident.value} of last 5 visits")
}

data class Cycle(val start: LocalDate, val end: LocalDate, val due: LocalDate)
private fun YearMonth.clamp(day: Int) = atDay(minOf(day, lengthOfMonth()))
fun Source.cycle(month: YearMonth): Cycle {
    val end = month.clamp(closing)
    val pay = if (month.clamp(due) > end) month.clamp(due) else month.plusMonths(1).clamp(due)
    return Cycle(month.minusMonths(1).clamp(closing).plusDays(1), end, pay)
}
fun Source.closedCycle(today: LocalDate): Cycle {
    val month = YearMonth.from(today)
    return cycle(month).takeIf { it.end <= today } ?: cycle(month.minusMonths(1))
}
fun Ledger.cycleRows(source: Source, cycle: Cycle) = entries.filter {
    it.sourceId == source.id && it.isSpending() && it.day in cycle.start.toString()..cycle.end.toString()
}
fun Ledger.settled(source: Source, cycle: Cycle) =
    entries.any { it.destination == source.id && it.statement == cycle.end.toString() && it.kind == Kind.Transfer }
fun Ledger.pendingRefunds(): List<Entry> {
    val refunded = entries.filter { it.parent != null }.groupBy { it.parent }.mapValues { (_,rows) -> rows.sumOf { it.amount } }
    return entries.filter { it.waiting && it.kind == Kind.Expense && it.amount > (refunded[it.id] ?: 0) }
}

fun Ledger.validateWallet() {
    require(sources.size <= MAX_SOURCES && routines.size <= MAX_ROUTINES)
    require(prefs.savedGroup == null || prefs.savedGroup in 1..4)
    require(prefs.savedReport == null || prefs.savedReport.length <= 80)
    require(sources.distinctBy { it.id }.size == sources.size && sources.distinctBy { it.name.lowercase() }.size == sources.size)
    sources.forEach { it.validate() }
    require(routines.distinctBy { it.id }.size == routines.size)
    val rules = routines.filter { it.rule }
    require(rules.distinctBy { it.merchant.lowercase() }.size == rules.size)
    routines.forEach {
        require(it.id.length in 1..80 && it.merchant.length <= 80 && it.category in prefs.categories())
        require(!it.rule || it.merchant.isNotBlank())
        require(it.amount == null || it.amount in 1..MAX_AMOUNT)
        require(it.method in payments && (it.sourceId == null || it.method in requireNotNull(source(it.sourceId)).type.methods))
        require((it.frequency == Frequency.Once) == (it.firstDue == null))
        it.firstDue?.let { day -> require(LocalDate.parse(day).year in 1900..9999 && it.amount != null) }
    }
}

fun Entry.matchesReceipt(other: Entry): Boolean {
    if (other.receiptHash != null && receiptHash == other.receiptHash) return true
    return kind == Kind.Expense && day == other.day && amount == other.amount &&
        (merchant.isBlank() || other.merchant.isBlank() || merchant.equals(other.merchant, true))
}
