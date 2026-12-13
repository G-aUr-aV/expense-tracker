package dev.gaurav.cointrack

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Base64
import java.util.concurrent.CancellationException

internal data class CloudPlan(val owner: String, val space: String, val secret: String?, val sheets: Boolean) {
    val enabled get() = owner.isNotEmpty() && (secret != null || sheets)
}

internal interface Checkpoints {
    fun read(key: String): String?
    fun save(key: String, value: String)
}

private fun hash(value: String) = Base64.getEncoder().encodeToString(
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))

// The durable queue is the Room snapshot minus successful per-file checkpoints.
// Replaying a job always projects the latest state, including deletes, undo and cross-month moves.
internal class CloudSync(private val api: GoogleRequest, private val plan: CloudPlan,
                         private val checkpoints: Checkpoints, private val unlock: (String) -> CharArray) {
    private val files = GoogleFiles(api,plan.space)

    fun run(ledger: Ledger, today: LocalDate) {
        if (!plan.enabled || ledger.prefs.currency.isBlank()) return
        val folder = files.list().firstOrNull { it.mime == FOLDER && it.slot == "root" }
            ?: files.create("Cointrack","root",FOLDER)
        checkpoints.save("folder",folder.id)
        val remote = files.list(folder.id).associateBy { it.slot }
        var failure: Exception? = null
        fun attempt(action: () -> Unit) {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (e is GoogleFailure && (e.status == 401 || e.status == 429 || e.status >= 500)) throw e
                if (e is IOException && e !is GoogleFailure) throw e
                if (failure == null) failure = e
            }
        }

        if (plan.secret != null) attempt {
            val slot = "backup-" + today.dayOfWeek.value
            val previous = remote[slot]
            val sum = hash(Json.encodeToString(ledger) + plan.secret)
            if (previous == null || checkpoints.read(slot) != stamp(previous,sum)) {
                val password = unlock(plan.secret)
                val encrypted = try { Archive.encrypt(ledger,password) } finally { password.fill(' ') }
                val uploaded = files.upload(previous,folder.id,"Cointrack-$today.cointrack",slot,BACKUP,encrypted)
                checkpoints.save(slot,stamp(uploaded,sum))
                checkpoints.save("backupAt",System.currentTimeMillis().toString())
            }
        }
        if (plan.sheets) {
            val books = MonthlyBooks(ledger)
            val past = remote.keys.mapNotNull { key ->
                Regex("(?:sheet|excel)-(\\d{4}-\\d{2})").matchEntire(key)?.groupValues?.get(1)
            }
            for (month in (books.months + past).sortedDescending()) {
                val book = books.render(month)
                val sum = hash(buildString {
                    append("template-1")
                    for (tab in book.tabs) {
                        append(tab.header)
                        for (row in tab.rows) for (cell in row) {
                            val text = cell.toString()
                            append(text.length).append(':').append(text)
                        }
                    }
                })
                val key = "sheet-$month"
                val excel = "excel-$month"
                attempt {
                    val sheet = remote[key] ?: files.create("Cointrack · $month",key,SHEET,folder.id)
                    require(sheet.mime == SHEET)
                    if (checkpoints.read(key) != stamp(sheet,sum)) {
                        GoogleSheet(api,sheet).mirror(book)
                        val version = api.get("https://www.googleapis.com/drive/v3/files/${sheet.id}?fields=version")
                        checkpoints.save(key,stamp(sheet.copy(version = version.getString("version")),sum))
                    }
                }
                attempt {
                    val old = remote[excel]
                    if (old == null || checkpoints.read(excel) != stamp(old,sum)) {
                        val bytes = ByteArrayOutputStream().also { Workbook.write(it,book) }.toByteArray()
                        val result = files.upload(old,folder.id,"Cointrack-$month.xlsx",excel,EXCEL,bytes)
                        checkpoints.save(excel,stamp(result,sum))
                    }
                }
            }
        }
        failure?.let { throw it }
    }

    private fun stamp(file: Remote, digest: String) = "${file.id}/${file.version}/$digest"
}
