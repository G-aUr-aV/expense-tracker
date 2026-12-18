package dev.gaurav.cointrack

import androidx.room.*
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.UUID

val expenses = listOf("Dining out", "Transport", "Groceries", "Coffee", "Shopping", "Bills", "Health", "Leisure", "Other")
val incomes = listOf("Salary", "Freelance", "Gift", "Interest", "Other income")
val payments = listOf("UPI", "Card", "Cash", "Bank", "Debit card")
val currencies = linkedMapOf("INR" to "Indian rupee", "USD" to "US dollar", "EUR" to "Euro", "GBP" to "British pound", "AED" to "UAE dirham", "CAD" to "Canadian dollar", "AUD" to "Australian dollar", "SGD" to "Singapore dollar", "JPY" to "Japanese yen")
private val signs = listOf("₹", "$", "€", "£", "AED ", "CA$", "A$", "S$", "¥")
fun symbol(code: String) = signs[currencies.keys.indexOf(code).coerceAtLeast(0)]
fun scale(code: String) = if (code == "JPY") 0 else 2
const val MAX_AMOUNT = 99999999999L
fun parseAmount(value: String, code: String): Long? {
    if (!value.matches(Regex("[0-9]{1,9}([.][0-9]{0,2})?"))) return null
    if (value.substringAfter('.', "").length > scale(code)) return null
    return value.toBigDecimalOrNull()?.movePointRight(scale(code))?.longValueExact()?.takeIf { it in 1..MAX_AMOUNT }
}
fun number(value: Long, code: String) = BigDecimal.valueOf(value, scale(code)).stripTrailingZeros().toPlainString()
fun money(value: Long, code: String): String {
    val n = BigDecimal.valueOf(kotlin.math.abs(value), scale(code))
    val formatted = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = if (n.stripTrailingZeros().scale() > 0) scale(code) else 0
    }.format(n)
    val local = if (code == "INR") {
        val whole = formatted.substringBefore('.').replace(",", "")
        val lead = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        (if (lead.isEmpty()) "" else lead + ",") + whole.takeLast(3) +
            if (formatted.contains('.')) "." + formatted.substringAfter('.') else ""
    } else formatted
    return (if (value < 0) "−" else "") + symbol(code) + local
}

@Serializable enum class Kind { Expense, Income, Refund, Transfer }

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@Serializable
@Entity(tableName = "entries", indices = [Index("day"), Index("parent")])
data class Entry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @kotlinx.serialization.EncodeDefault val created: Long = System.currentTimeMillis(),
    @kotlinx.serialization.EncodeDefault val day: String = LocalDate.now().toString(),
    val amount: Long,
    val category: String,
    val payment: String,
    val kind: Kind = Kind.Expense,
    val merchant: String = "",
    val note: String = "",
    val parent: String? = null,
    val pinned: Boolean = false,
    val reflection: String = "",
    val sourceId: String? = null,
    val destination: String? = null,
    val statement: String? = null,
    val routineId: String? = null,
    val occurrence: String? = null,
    val receiptHash: String? = null,
    @ColumnInfo(defaultValue = "0") val waiting: Boolean = false
) {
    fun spent() = when (kind) {
        Kind.Income, Kind.Transfer -> 0L
        Kind.Expense -> amount
        Kind.Refund -> -amount
    }
    fun isSpending() = kind == Kind.Expense || kind == Kind.Refund
    fun label() = if (kind == Kind.Refund) "Refund · $category" else merchant.ifBlank { category }
}

@Serializable
@Entity(tableName = "limits", primaryKeys = ["category", "month"])
data class Limit(val category: String, val month: String, val amount: Long)

@Serializable
@Entity(tableName = "preferences")
data class Preferences(
    @PrimaryKey val id: Int = 1,
    val currency: String = "",
    val theme: String = "System",
    val quick: Boolean = false,
    val vibration: Boolean = true,
    val reduced: Boolean = false,
    val hide: Boolean = false,
    val custom: String = "",
    @ColumnInfo(defaultValue = "1") val learn: Boolean = true,
    @ColumnInfo(defaultValue = "0") val reminders: Boolean = false,
    val savedReport: String? = null,
    val savedGroup: Int? = null,
    val edition: String? = null
) {
    fun categories() = expenses + custom.split('|').filter { it.isNotBlank() }
}

private const val MAX_ENTRIES = 100000
private const val MAX_LIMITS = 10000
internal const val MAX_SOURCES = 250
internal const val MAX_ROUTINES = 1000

internal class LedgerLimit(name: String, maximum: Int) :
    IllegalStateException("This ledger supports up to $maximum $name. Your existing data is unchanged.")

@Serializable
data class Ledger(val prefs: Preferences, val entries: List<Entry>, val limits: List<Limit>,
    val sources: List<Source> = emptyList(), val routines: List<Routine> = emptyList()) {
    // Roll back writes that would exceed a restore limit. Older ledgers can still
    // open and reduce a count even if it already exceeds the limit.
    internal fun checkGrowthFrom(before: Ledger) {
        if (entries.size > maxOf(before.entries.size, MAX_ENTRIES)) throw LedgerLimit("entries", MAX_ENTRIES)
        if (limits.size > maxOf(before.limits.size, MAX_LIMITS)) throw LedgerLimit("budget revisions", MAX_LIMITS)
        if (sources.size > maxOf(before.sources.size, MAX_SOURCES)) throw LedgerLimit("accounts", MAX_SOURCES)
        if (routines.size > maxOf(before.routines.size, MAX_ROUTINES)) throw LedgerLimit("routines", MAX_ROUTINES)
    }

    fun available(e: Entry) = e.amount - entries.filter { it.parent == e.id }.sumOf { it.amount }
    fun limitsAt(month: String) = limits.filter { it.month <= month }.groupBy { it.category }
        .mapValues { (_, revisions) -> revisions.maxBy { it.month }.amount }.filterValues { it > 0 }.toSortedMap()

    /** Use the same validation as a full restore, with just the affected purchase and its refunds. */
    internal fun checkChange(row: Entry) {
        val related = entries.filter {
            it.id != row.id && (it.parent == row.id || (row.parent != null &&
                (it.id == row.parent || it.parent == row.parent)))
        } + row
        checkEntry(row, related.associateBy(Entry::id), related.groupBy(Entry::parent))
    }

    private fun checkEntry(e: Entry, all: Map<String, Entry>, children: Map<String?, List<Entry>>) {
        require(e.amount in 1..MAX_AMOUNT && e.id.length in 1..80)
        require(e.category in when (e.kind) {
            Kind.Income -> incomes
            Kind.Transfer -> listOf("Transfer", "Card payment")
            else -> prefs.categories()
        })
        if (e.sourceId != null) require(e.payment in requireNotNull(source(e.sourceId)).type.methods)
        if (e.destination != null) require(e.kind == Kind.Transfer && source(e.destination) != null && e.destination != e.sourceId)
        if (e.statement != null) {
            require(e.category == "Card payment" && e.kind == Kind.Transfer && e.destination != null)
            require(LocalDate.parse(e.statement).year in 1900..9999 && e.statement <= e.day)
        }
        if (e.occurrence != null) require(e.kind == Kind.Expense && e.routineId != null && LocalDate.parse(e.occurrence).year in 1900..9999)
        require(e.receiptHash == null || e.receiptHash.matches(Regex("[0-9a-f]{64}")))
        require(e.payment in payments && e.merchant.length <= 80 && e.note.length <= 300)
        require(e.reflection in listOf("", "Worth it", "Unsure", "Skip next time"))
        require(LocalDate.parse(e.day).year in 1900..9999)
        if (e.kind == Kind.Refund) {
            val original = requireNotNull(all[e.parent])
            require(original.kind == Kind.Expense && original.category == e.category && original.day <= e.day)
            require(children[e.parent].orEmpty().sumOf { it.amount } <= original.amount)
        } else require(e.parent == null)
        val refunds = children[e.id].orEmpty()
        require(refunds.isEmpty() || (e.kind == Kind.Expense && refunds.all { it.category == e.category && it.day >= e.day } && refunds.sumOf { it.amount } <= e.amount))
    }

    fun validate() {
        require(prefs.currency in currencies && prefs.id == 1 && prefs.theme in DisplayMode.entries.map { it.key })
        require((prefs.edition?.length ?: 0) <= 48)
        require(prefs.custom.length <= 4096 && prefs.categories().all { it.length <= 24 && it !in incomes })
        require(prefs.categories().distinct().size == prefs.categories().size)
        require(entries.size <= MAX_ENTRIES && limits.size <= MAX_LIMITS)
        validateWallet()
        val all = entries.associateBy { it.id }
        require(all.size == entries.size)
        val children = entries.groupBy { it.parent }
        entries.forEach { checkEntry(it, all, children) }
        require(limits.distinctBy { it.month to it.category }.size == limits.size)
        limits.forEach {
            require(it.amount in 0..MAX_AMOUNT && it.category in prefs.categories() && YearMonth.parse(it.month).year in 1900..9999)
        }
    }
}

@Dao
interface Accounting {
    @Query("SELECT * FROM entries ORDER BY day DESC, created DESC") fun entries(): List<Entry>
    @Query("SELECT * FROM limits") fun limits(): List<Limit>
    @Query("SELECT * FROM preferences WHERE id=1") fun prefs(): Preferences?
    @Query("SELECT * FROM sources ORDER BY pinned DESC, name COLLATE NOCASE") fun sources(): List<Source>
    @Query("SELECT * FROM routines ORDER BY merchant COLLATE NOCASE") fun routines(): List<Routine>
    @Query("DELETE FROM sources") fun clearSources()
    @Query("DELETE FROM routines") fun clearRoutines()
    @Upsert fun save(source: Source)
    @Upsert fun save(routine: Routine)
    @Query("UPDATE entries SET routineId=NULL, occurrence=NULL WHERE routineId=:id") fun detachRoutine(id: String)
    @Delete fun remove(routine: Routine)
    @Upsert fun save(entry: Entry)
    @Upsert fun save(limit: Limit)
    @Upsert fun save(prefs: Preferences)
    @Insert fun insert(entries: List<Entry>)
    @Insert fun insertLimits(values: List<Limit>)
    @Delete fun remove(entry: Entry)
    @Delete fun remove(limit: Limit)
    @Query("DELETE FROM entries") fun clearEntries()
    @Query("DELETE FROM limits") fun clearLimits()
}

@Database(entities = [Entry::class, Limit::class, Preferences::class, Source::class, Routine::class], version = 4,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)])
abstract class Accounts : RoomDatabase() {
    abstract fun dao(): Accounting
}
fun Accounting.snapshot() = Ledger(prefs() ?: Preferences(), entries(), limits(), sources(), routines())
fun Accounting.replaceWith(data: Ledger) {
    data.validate()
    clearEntries()
    clearLimits()
    clearSources()
    clearRoutines()
    data.sources.forEach { save(it) }
    data.routines.forEach { save(it) }
    save(data.prefs)
    insert(data.entries)
    insertLimits(data.limits)
}
