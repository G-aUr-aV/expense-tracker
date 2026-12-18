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
    private fun createFixture(name: String,version: Int,fill: (android.database.sqlite.SQLiteDatabase) -> Unit) {
        val context = RuntimeEnvironment.getApplication()
        val schema = JSONObject(File("schemas/dev.gaurav.cointrack.Accounts/$version.json").readText()).getJSONObject("database")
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
            fill(db)
            db.version=version
        }
    }

    @Test fun releaseFiveKeepsCardSuffixesAndPrefsAndCanSaveNewEdition() {
        val context = RuntimeEnvironment.getApplication()
        val name = "postcard-v3-fixture.db"
        createFixture(name, 3) { db ->
            db.execSQL("INSERT INTO preferences VALUES (1,'INR','Daylight',1,0,1,1,'Travel',0,1,'Shopping',1)")
            db.execSQL("INSERT INTO sources VALUES ('c1','ICICI Amazon Pay','Card','Card',1,0,7,24,'amazon','0042')")
            db.execSQL("INSERT INTO entries(id,created,day,amount,category,payment,kind,merchant,note,pinned,reflection,sourceId) " +
                "VALUES ('shop',123,'2026-12-13',12000,'Shopping','Card','Expense','Amazon','',0,'','c1')")
        }
        val old = Preferences(currency = "INR", theme = "Daylight", quick = true, vibration = false, reduced = true,
            hide = true, custom = "Travel", learn = false, reminders = true, savedReport = "Shopping", savedGroup = 1)
        repeat(2) { pass ->
            val db = Room.databaseBuilder(context, Accounts::class.java, name).allowMainThreadQueries().build()
            try {
                val ledger = db.dao().snapshot()
                ledger.validate()
                assertEquals(if (pass == 0) old else old.copy(edition = "koi"), ledger.prefs)
                assertEquals(if (pass == 0) Edition.COAST else Edition.KOI, ledger.prefs.appearance().edition)
                assertEquals("0042", ledger.sources.single().lastFour)
                assertEquals("c1", ledger.entries.single().sourceId)
                assertEquals(12000L, ledger.entries.single().amount)
                if (pass == 0) db.dao().save(old.copy(edition = "koi"))
            } finally { db.close() }
        }
    }

    @Test fun walletUpgradePreservesNamedBanksAndHistory() {
        val context=RuntimeEnvironment.getApplication()
        val name="wallet-v2-fixture.db"
        createFixture(name,2) { db ->
            db.execSQL("INSERT INTO preferences(id,currency,theme,quick,vibration,reduced,hide,custom) VALUES (1,'INR','Night',1,1,0,0,'')")
            db.execSQL("INSERT INTO sources VALUES ('salary','HDFC', 'Bank','Bank',1,0,0,0)")
            db.execSQL("INSERT INTO sources VALUES ('credit','ICICI Amazon Pay','Card','Card',1,0,7,24)")
            db.execSQL("INSERT INTO entries(id,created,day,amount,category,payment,kind,merchant,note,pinned,reflection,sourceId) "+
                "VALUES ('trip',123,'2026-12-13',12000,'Transport','Bank','Expense','Uber','',0,'','salary')")
        }
        val db=Room.databaseBuilder(context,Accounts::class.java,name).allowMainThreadQueries().build()
        try {
            val ledger=db.dao().snapshot()
            ledger.validate()
            assertEquals("Bank",ledger.entries.single().payment)
            assertEquals("salary",ledger.entries.single().sourceId)
            assertEquals("hdfc",ledger.source("salary")!!.productDetails()?.key)
            assertEquals("amazon",ledger.source("credit")!!.productDetails()?.key)
            assertEquals(7,ledger.source("credit")!!.closing)
            assertTrue(ledger.sources.all { it.product==null && it.lastFour==null })
            assertEquals(listOf(Payment("salary","UPI")),ledger.quickChoices().filter { it.sourceId=="salary" })
        } finally { db.close() }
    }

    @Test fun previousGroveKeepsLedgerAndDefaultsThroughUpgradeAndReopen() {
        val context = RuntimeEnvironment.getApplication()
        val name = "grove-v1-fixture.db"
        createFixture(name,1) { db ->
            db.execSQL("INSERT INTO preferences VALUES (1,'INR','Night',1,1,0,0,'')")
            db.execSQL("INSERT INTO limits VALUES ('Dining out','2026-12',60000)")
            db.execSQL("INSERT INTO entries VALUES ('lunch',123,'2026-12-13',24000,'Dining out','UPI','Expense','Udupi Café','',NULL,1,'')")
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
