package dev.gaurav.cointrack

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale

data class Receipt(val amount: Long?, val merchant: String, val date: LocalDate?, val reference: String?)

private val total = Regex("""(?i)(?:grand total|total paid|amount paid|amount debited|amount|\btotal\b|paid|sent|debited)\s*[:=-]?\s*(?:(?:₹|INR|Rs\.?|USD|[$£€])\s*)?([0-9][0-9,]*(?:\.\d{1,2})?)(?![\d.])""")
private val currencyAmount = Regex("""(?i)(?:₹|INR|Rs\.?|USD|[$£€])\s*([0-9][0-9,]*(?:\.\d{1,2})?)(?![\d.])""")
// Match whole labels so "Total" and "Today" do not consume the real payee.
private val payee = Regex("""(?i)\b(?:to|(?:merchant|payee)(?:[ \t]+name)?)\b\s*(?:[:=-]\s*)?([\p{L}][^\r\n@]{0,78})""")
private val identifier = Regex("""(?i)^(?:id|vpa|upi id|account number)\b\s*(?:[:#=-]|\d|$)""")
private val payeeSuffix = Regex("""(?i)\s+(?:via|using|from|for|on|at|UPI|INR|Rs\.?|ref|UTR|₹)(?:\s|\d|:|$)""")
private val reference = Regex("""(?i)\b(?:UPI transaction ID|UPI ref(?:erence)?|UTR|transaction ID|ref(?:erence)?)(?:\s*(?:no\.?|number))?\s*[:#-]?\s*([\da-z-]{6,64})\b""")
private val datePart = Regex("""(?i)\b(?:\d{1,2}[-/ ](?:\d{1,2}|[a-z]{3,9})[-/ ]\d{4}|\d{4}-\d{2}-\d{2})\b""")

fun parseReceipt(text: String, code: String, today: LocalDate): Receipt {
    val input = text.take(16000).replace('\u00a0',' ')
    fun readAmount(match: MatchResult) = parseAmount(match.groupValues[1].replace(",",""),code)
    val amount = total.findAll(input).mapNotNull(::readAmount).firstOrNull()
        ?: currencyAmount.findAll(input).mapNotNull(::readAmount).firstOrNull()
        ?: input.lineSequence().map { it.trim().replace(",", "") }
            .mapNotNull { parseAmount(it,code) }.toList().singleOrNull()
    val merchant = payee.findAll(input).mapNotNull { match ->
        val name = match.groupValues[1].split(payeeSuffix, limit = 2).first().trim(' ', '.', ',', ':', '-')
        name.takeIf { it.length >= 2 && !identifier.containsMatchIn(it) && it.count(Char::isDigit) < 6 }
    }.firstOrNull().orEmpty()
    val date = datePart.find(input)?.value?.let { value ->
        val normalized = value.replace('/','-').replace(' ','-')
        listOf("d-M-uuuu","d-MMM-uuuu","d-MMMM-uuuu","uuuu-MM-dd").firstNotNullOfOrNull {
            val formatter = java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(it)
                .toFormatter(Locale.ENGLISH).withResolverStyle(java.time.format.ResolverStyle.STRICT)
            runCatching { LocalDate.parse(normalized,formatter) }.getOrNull()
        }?.takeIf { it <= today && it.year >= 1900 }
    }
    // Only a digest is stored for duplicate checks. Never persist the full share.
    val hash = reference.find(input)?.groupValues?.get(1)?.uppercase()?.let { ref ->
        MessageDigest.getInstance("SHA-256").digest(ref.toByteArray()).joinToString("") { "%02x".format(it) }
    }
    return Receipt(amount,merchant,date,hash)
}

fun readScreenshot(context: Context, uri: Uri): String {
    require(uri.scheme == "content")
    val data = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val size = input.read(buffer)
            if (size < 0) break
            require(output.size() + size <= 12 * 1024 * 1024)
            output.write(buffer,0,size)
        }
        output.toByteArray()
    }
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data,0,data.size,opts)
    require(opts.outWidth in 1..16000 && opts.outHeight in 1..16000)
    while (maxOf(opts.outWidth,opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > 2400)
        opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
    opts.inJustDecodeBounds = false
    opts.inPreferredConfig = Bitmap.Config.ARGB_8888
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts))
    val root = File(context.noBackupFilesDir,"receipt-ocr")
    val model = File(root,"tessdata/eng.traineddata")
    if (!model.exists()) {
        model.parentFile?.mkdirs()
        val temp = File(root,"model.tmp")
        context.assets.open("eng.traineddata").use { from -> temp.outputStream().use { from.copyTo(it) } }
        check(temp.renameTo(model))
    }
    val engine = TessBaseAPI()
    return try {
        check(engine.init(root.absolutePath,"eng",TessBaseAPI.OEM_LSTM_ONLY))
        engine.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK
        engine.setImage(bitmap)
        engine.getUTF8Text().orEmpty()
    } finally {
        engine.recycle()
        bitmap.recycle()
    }
}
