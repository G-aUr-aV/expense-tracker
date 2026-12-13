package dev.gaurav.cointrack

import android.app.job.JobScheduler
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.time.LocalDate
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudTest {
    private val day = LocalDate.of(2026,12,13)
    private val bank = Source(name="Everyday",type=SourceType.Bank)
    private val card = Source(name="Travel",type=SourceType.Card)
    private val row = Entry(day=day.toString(),amount=15550,category="Coffee",payment="UPI",
        merchant="=1+1",note="राम & tea",sourceId=bank.id,created=1)
    private val data = Ledger(Preferences(currency="INR"),listOf(row),listOf(Limit("Coffee","2026-12",20000)),listOf(bank,card))
    private val plan = CloudPlan("test@example.org",UUID.randomUUID().toString(),null,true)
    private val fake = FakeGoogle()
    private val sync = CloudSync(fake,plan,fake) { error("Sheets must not need a password") }

    @Test fun retryAppendEditMoveAndDelete() {
        fake.dropResponse = true
        assertThrows(IOException::class.java) { sync.run(data,day) }
        sync.run(data,day)
        assertEquals(3,fake.files.size)
        val december = fake.book("2026-12")
        assertEquals(2,december.size)
        assertEquals("=1+1",december[1][4])
        assertEquals(row.id,december[1].last())
        val writes = fake.writes
        sync.run(data,day)
        assertEquals(writes,fake.writes)
        val extra = row.copy(id="second",created=2,amount=1250)
        sync.run(data.copy(entries=listOf(extra,row)),day)
        assertEquals(3,december.size)
        assertEquals(listOf(2),fake.lastJournalWrites)
        assertEquals("second",december[2].last())
        sync.run(data.copy(entries=listOf(extra,row.copy(amount=3100))),day)
        assertEquals(listOf(1),fake.lastJournalWrites)
        assertEquals(31.0,(december[1][2] as Number).toDouble(),0.0)
        val january = data.copy(entries=listOf(row.copy(day="2027-01-02")))
        sync.run(january,day)
        assertEquals(5,fake.files.size)
        assertEquals(1,december.size)
        assertEquals(2,fake.book("2027-01").size)
        sync.run(january.copy(entries=emptyList()),day)
        assertEquals(1,fake.book("2027-01").size)
        assertTrue(fake.files.containsKey("excel-2027-01"))
        fake.files.remove("sheet-2026-12")
        fake.books.remove("2026-12")
        sync.run(data,day)
        assertEquals(2,fake.book("2026-12").size)
    }

    @Test fun protectRepurposedSheetsAndCopies() {
        sync.run(data,day)
        val before=fake.writes
        val managed=fake.files.getValue("sheet-2026-12")
        managed.put("version","999")
        fake.titles=listOf("Personal notes")
        assertThrows(SheetLayoutChanged::class.java) { sync.run(data,day) }
        assertEquals(before,fake.writes)
        val file=Remote("sheet-2026-12","sheet-2026-12",SHEET,"999")
        assertThrows(SheetLayoutChanged::class.java) {
            GoogleSheet(fake,file).mirror(MonthlyBooks(data).render("2026-12"),previouslySynced=false)
        }
        assertEquals(before,fake.writes)
        val copies=listOf(file,file.copy(id="other"))
        assertEquals(file,copies.selectSlot(file.slot,file.id))
        assertThrows(AmbiguousDriveFiles::class.java) { copies.selectSlot(file.slot,null) }
        assertThrows(AmbiguousDriveFiles::class.java) { copies.selectSlot(file.slot,"missing") }
        assertNull(copies.selectSlot("missing",null))
    }

    @Test fun largeBackupsUseAcknowledgedChunkOffsets() {
        val data = ByteArray(5_550_257) { (it % 127).toByte() }
        var sent = 0
        val remote = object : GoogleRequest {
            override fun send(method: String,url: String,type: String,body: ByteArray?,headers: Map<String,String>): JSONObject {
                if (method == "POST") {
                    assertTrue(url.contains("uploadType=resumable"))
                    assertEquals(data.size.toString(),headers["X-Upload-Content-Length"])
                    return obj("location" to "https://www.googleapis.com/upload/test")
                }
                assertEquals("PUT",method)
                val end = sent + body!!.size
                assertEquals("bytes $sent-${end-1}/${data.size}",headers["Content-Range"])
                assertArrayEquals(data.copyOfRange(sent,end),body)
                sent = if (sent == 0) 262144 else end
                return if (sent < data.size) obj("next" to sent) else
                    obj("id" to "large","appProperties" to obj("slot" to "backup"),"mimeType" to BACKUP,"version" to "2")
            }
        }
        val result = GoogleFiles(remote,plan.space).upload(null,"folder","test.cointrack","backup",BACKUP,data)
        assertEquals("large",result.id)
        assertEquals(data.size,sent)
    }

    @Test fun encryptedOnlyAndRotating() {
        val password = "test-only-password"
        val only = plan.copy(sheets=false,secret="wrapped")
        val cloud = CloudSync(fake,only,fake) { password.toCharArray() }
        cloud.run(data,day)
        assertEquals(setOf("root","backup-7"),fake.files.keys)
        val bytes = fake.bytes.getValue("backup-7")
        assertFalse(bytes.decodeToString().contains("Coffee"))
        assertEquals(data,Archive.read(bytes.inputStream(),password.toCharArray()))
        cloud.run(data,day)
        assertArrayEquals(bytes,fake.bytes.getValue("backup-7"))
        cloud.run(data,day.plusDays(7))
        assertFalse(bytes.contentEquals(fake.bytes.getValue("backup-7")))
        cloud.run(data.copy(entries=emptyList()),day.plusDays(7))
        assertEquals(2,fake.files.size)
        assertTrue(Archive.read(fake.bytes.getValue("backup-7").inputStream(),password.toCharArray()).entries.isEmpty())
    }

    @Test fun noConnectionNoUploadAndDurableOfflineQueue() {
        val context = RuntimeEnvironment.getApplication() as Context
        val jobs = context.getSystemService(JobScheduler::class.java)!!
        val store = CloudStore(context)
        store.connect(plan.owner)
        store.request()
        assertNull(jobs.getPendingJob(SYNC_JOB))
        store.configure(null,true)
        val job = jobs.getPendingJob(SYNC_JOB)!!
        assertNotNull(job.requiredNetwork)
        assertTrue(job.isPersisted)
        assertTrue(jobs.getPendingJob(CHECK_JOB)!!.isPeriodic)
        val revision = store.revision
        store.request()
        assertTrue(store.finish(store.plan(),revision,null))
        assertTrue(CloudStore(context).status().pending)
        assertFalse(store.finish(store.plan(),store.revision,null))
        assertFalse(store.status().pending)
        store.disconnect()
        assertFalse(store.plan().enabled)
        assertNull(jobs.getPendingJob(SYNC_JOB))
        assertNull(jobs.getPendingJob(CHECK_JOB))
        CloudSync(fake,store.plan().copy(space=plan.space),fake) { error("disabled") }.run(data,day)
        assertTrue(fake.files.isEmpty())
    }

    @Test fun monthlyExample() {
        val journal = listOf(
            row.copy(id="income",day="2026-12-01",created=1,merchant="Studio",category="Salary",amount=8500000,
                kind=Kind.Income,payment="Bank",note=""),
            row.copy(id="rent",day="2026-12-02",created=2,merchant="Rent",category="Bills",amount=2100000,note="December"),
            row.copy(id="food",day="2026-12-04",created=3,merchant="Fresh Market",category="Groceries",amount=178450,note=""),
            row.copy(id="metro",day="2026-12-06",created=4,merchant="Metro",category="Transport",amount=50000,note="Travel pass"),
            row.copy(id="coat",day="2026-12-07",created=5,merchant="Threads",category="Shopping",amount=320000,
                payment="Card",sourceId=card.id,note="Jacket"),
            row.copy(id="latte",day="2026-12-08",created=6,merchant="Café",note=""),
            row.copy(id="return",day="2026-12-09",created=7,merchant="Threads",category="Shopping",amount=80000,
                kind=Kind.Refund,parent="coat",payment="Card",sourceId=card.id,note="Partial refund"),
            row.copy(id="lunch",day="2026-12-10",created=8,merchant="Lunch",category="Dining out",amount=70500,
                payment="Cash",sourceId=null,note=""),
            row.copy(id="payment",day="2026-12-12",created=9,merchant="Travel card",category="Card payment",amount=240000,
                kind=Kind.Transfer,destination=card.id,note=""))
        val example = data.copy(entries=journal,limits=listOf(Limit("Bills","2026-12",2300000),
            Limit("Groceries","2026-12",500000),Limit("Transport","2026-12",300000),
            Limit("Coffee","2026-12",200000),Limit("Shopping","2026-12",220000),Limit("Dining out","2026-12",250000)))
        example.validate()
        val path = File("build/reports/cloud/Cointrack-example.xlsx")
        path.parentFile!!.mkdirs()
        path.outputStream().use { Workbook.write(it,example,"2026-12") }
        assertTrue(path.length() > 0)
    }

    @Test fun templateBalancesAndSafeExcel() {
        val refund = row.copy(id="refund",kind=Kind.Refund,parent=row.id,amount=5500,created=2)
        val pay = row.copy(id="transfer",kind=Kind.Transfer,category="Card payment",destination=card.id,created=3)
        val income = row.copy(id="income",kind=Kind.Income,category="Salary",amount=50000,created=4)
        val sample = data.copy(entries=listOf(row.copy(waiting=true),refund,pay,income))
        sample.validate()
        val book = MonthlyBooks(sample).render("2026-12")
        assertEquals(listOf("Overview","Transactions","Budget","Accounts"),book.tabs.map { it.title })
        fun value(tab: Int, index: Int, col: Int) = (book.tabs[tab].rows[index][col] as java.math.BigDecimal).toPlainString()
        assertEquals("100.5",value(0,0,1))
        assertEquals("399.5",value(0,2,1))
        assertEquals("100.5",value(1,0,10))
        assertEquals("0",value(1,2,8))
        assertEquals("99.5",value(2,0,5))
        assertEquals("155.5",value(3,1,7))
        val path = File("build/reports/cloud/template.xlsx")
        path.parentFile!!.mkdirs()
        path.outputStream().use { Workbook.write(it,book) }
    }

    private class FakeGoogle : GoogleRequest, Checkpoints {
        val files = mutableMapOf<String,JSONObject>()
        val books = mutableMapOf<String,MutableList<List<Any>>>()
        val bytes = mutableMapOf<String,ByteArray>()
        val lastJournalWrites = mutableListOf<Int>()
        var titles: List<String>? = null
        var dropResponse = false
        var writes = 0
        private val saved = mutableMapOf<String,String>()
        override fun read(key: String) = saved[key]
        override fun save(key: String,value: String) { saved[key] = value }
        fun book(month: String) = books.getValue(month)
        override fun send(method: String,url: String,type: String,body: ByteArray?,headers: Map<String,String>): JSONObject {
            assertTrue(url.startsWith("https://"))
            if (method == "GET" && "spaces=drive" in url) {
                val query = URLDecoder.decode(url,"UTF-8")
                return obj("files" to JSONArray(files.filterKeys { (it == "root") == ("in parents" !in query) }.values))
            }
            if (method != "GET") writes++
            if (method != "GET" && "/drive/v3/" in url) {
                val raw = requireNotNull(body)
                val multipart = type.startsWith("multipart/related")
                val data = if (multipart) JSONObject(raw.decodeToString().substringAfter("\r\n\r\n").substringBefore("\r\n"))
                    else JSONObject(raw.decodeToString())
                val slot = data.getJSONObject("appProperties").getString("slot")
                if (slot in files) {
                    assertEquals("PATCH",method)
                    assertTrue(url.contains("/$slot?"))
                    assertFalse(data.has("parents"))
                } else assertEquals("POST",method)
                if (multipart) {
                    val encoded = String(raw,Charsets.ISO_8859_1).substringAfter("\r\n\r\n").substringAfter("\r\n\r\n")
                        .substringBeforeLast("\r\n--")
                    bytes[slot] = encoded.toByteArray(Charsets.ISO_8859_1)
                }
                files[slot] = data.put("id",slot).put("version",writes.toString())
                return data
            }
            val month = url.substringAfter("sheet-").take(7)
            val sheet = files.getValue("sheet-$month")
            if ("fields=version" in url) return sheet
            val rows = books.getOrPut(month) { mutableListOf() }
            if ("values/" in url) return obj("values" to JSONArray(rows.map { JSONArray(it) }))
            if (method == "GET") {
                val names = titles ?: if (rows.isEmpty()) listOf("Sheet1") else listOf("Overview","Transactions","Budget","Accounts")
                return obj("sheets" to JSONArray(names.mapIndexed { i,title ->
                    obj("properties" to obj("title" to title,"sheetId" to i,
                        "gridProperties" to obj("rowCount" to 1000,"columnCount" to 26)))
                }))
            }
            assertTrue(url.endsWith(":batchUpdate"))
            val requests = JSONObject(body!!.decodeToString()).getJSONArray("requests")
            lastJournalWrites.clear()
            for (i in 0 until requests.length()) {
                val update = requests.getJSONObject(i).optJSONObject("updateCells") ?: continue
                val position = update.optJSONObject("start") ?: update.getJSONObject("range")
                if (position.getInt("sheetId") != 1) continue
                if (update.has("range")) {
                    while (rows.size > position.getInt("startRowIndex")) rows.removeAt(rows.lastIndex)
                    continue
                }
                val block = update.getJSONArray("rows")
                for (j in 0 until block.length()) {
                    val index = position.getInt("rowIndex")+j
                    val values = block.getJSONObject(j).getJSONArray("values")
                    val record = (0 until values.length()).map { k ->
                        val value = values.getJSONObject(k).getJSONObject("userEnteredValue")
                        assertFalse(value.has("formulaValue"))
                        value.opt("numberValue") ?: value.getString("stringValue")
                    }
                    if (index == rows.size) rows.add(record) else rows[index] = record
                    lastJournalWrites.add(index)
                }
            }
            sheet.put("version",writes.toString())
            if (dropResponse) { dropResponse=false; throw IOException() }
            return JSONObject()
        }
    }
}
