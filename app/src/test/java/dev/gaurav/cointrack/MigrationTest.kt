package dev.gaurav.cointrack

import android.content.Context
import androidx.room.Room
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class MigrationTest {
    @Test fun previousGroveKeepsLedgerAndDefaultsThroughUpgradeAndReopen() {
        val context = RuntimeEnvironment.getApplication()
        val name = "grove-v1-fixture.db"
        val schema = JSONObject(File("schemas/dev.gaurav.cointrack.Accounts/1.json").readText()).getJSONObject("database")
        context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val table = entities.getJSONObject(i)
                fun create(obj: JSONObject) {
                    db.execSQL(obj.getString("createSql").replace("${'$'}{TABLE_NAME}",table.getString("tableName")))
                }
                create(table)
                table.optJSONArray("indices")?.let { indices ->
                    for (j in 0 until indices.length()) create(indices.getJSONObject(j))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO preferences VALUES (1,'INR','Night',1,1,0,0,'')")
            db.execSQL("INSERT INTO limits VALUES ('Dining out','2026-12',60000)")
            db.execSQL("INSERT INTO entries VALUES ('lunch',123,'2026-12-13',24000,'Dining out','UPI','Expense','Udupi Café','',NULL,1,'')")
            db.version = 1
        }
        fun open() = Room.databaseBuilder(context, Accounts::class.java, name).allowMainThreadQueries().build()
        val bank = Source(name="Salary", type=SourceType.Bank)
        fun verify(block: (Accounts) -> Unit) {
            val db = open()
            try { block(db) } finally { db.close() }
        }
        verify { database ->
            val dao = database.dao()
            val ledger = dao.snapshot()
            ledger.validate()
            assertTrue(ledger.prefs.quick && ledger.prefs.learn && !ledger.prefs.reminders)
            assertEquals(60000L,ledger.limits.single().amount)
            val purchase = ledger.entries.single()
            assertNull(purchase.sourceId)
            assertEquals("UPI",purchase.payment)
            assertTrue(purchase.pinned)
            dao.save(bank)
            dao.save(purchase.withPayment(bank.choice()))
        }
        verify { database ->
            val ledger = database.dao().snapshot()
            assertEquals(24000L,ledger.entries.single().amount)
            assertEquals(bank,ledger.source(ledger.entries.single().sourceId))
        }
    }
}
