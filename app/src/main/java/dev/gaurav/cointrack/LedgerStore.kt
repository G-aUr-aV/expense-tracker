package dev.gaurav.cointrack

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.Callable

internal fun Context.openLedger() = Room.databaseBuilder(applicationContext, Accounts::class.java, "cointrack.db").build()

/** Single writer for the foreground ledger. Jobs open independent, read-only snapshots. */
internal class LedgerStore(context: Context) : AutoCloseable {
    private val database = context.openLedger()

    suspend fun change(previous: Ledger?, write: Accounting.() -> Unit): Ledger = withContext(Dispatchers.IO) {
        val updated = database.runInTransaction(Callable {
            val dao = database.dao()
            dao.write()
            dao.snapshot().also { next -> previous?.let { next.checkGrowthFrom(it) } }
        })
        // Compare large lists off the main thread. Preserve identity if a write was a no-op.
        if (previous != null && previous == updated) previous else updated
    }

    /** A preference update touches a single row. Keep the existing entries, sources and limits. */
    suspend fun preferences(previous: Ledger, prefs: Preferences): Ledger = withContext(Dispatchers.IO) {
        if (previous.prefs == prefs) return@withContext previous
        database.dao().save(prefs)
        previous.copy(prefs = prefs)
    }

    override fun close() = database.close()
}
