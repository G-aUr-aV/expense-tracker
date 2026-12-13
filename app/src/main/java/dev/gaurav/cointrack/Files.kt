package dev.gaurav.cointrack

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object Archive {
    private val header = "GROVE01".toByteArray()
    private const val MAX_SIZE = 24 * 1024 * 1024
    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(password, salt, 600000, 256)
        val bytes = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        try {
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(bytes,"AES"), GCMParameterSpec(128, iv))
                updateAAD(header)
            }
        } finally { bytes.fill(0) }
    }
    fun encrypt(book: Ledger, password: CharArray): ByteArray {
        require(password.size >= 10)
        book.validate()
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val data = Json.encodeToString(book).toByteArray()
        require(data.size < MAX_SIZE - 64)
        return header + salt + iv + cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(data)
    }
    fun read(input: InputStream, password: CharArray): Ledger {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= MAX_SIZE)
            bytes.write(buffer, 0, count)
        }
        val raw = bytes.toByteArray()
        require(raw.size >= header.size + 44 && raw.copyOf(header.size).contentEquals(header))
        val pos = header.size
        val engine = cipher(Cipher.DECRYPT_MODE, password, raw.copyOfRange(pos,pos+16), raw.copyOfRange(pos+16,pos+28))
        val clear = engine.doFinal(raw, pos + 28, raw.size - pos - 28)
        return Json.decodeFromString<Ledger>(String(clear, Charsets.UTF_8)).also { it.validate() }
    }
}

object Workbook {
    private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PKG = "http://schemas.openxmlformats.org/package/2006/relationships"
    private fun escape(s: String) = s.filter { it >= ' ' || it == '\n' || it == '\t' }
        .replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
    fun write(output: OutputStream, data: Ledger, month: String) {
        val code = data.prefs.currency
        ZipOutputStream(output).use { zip ->
            fun part(name: String, xml: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray())
            }
            part("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
            <Default Extension="xml" ContentType="application/xml"/>
            <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
            <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""")
            part("_rels/.rels", """<Relationships xmlns="$PKG"><Relationship Id="rId1" Type="$REL/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            part("xl/workbook.xml", """<workbook xmlns="$MAIN" xmlns:r="$REL"><sheets><sheet name="$month" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            part("xl/_rels/workbook.xml.rels", """<Relationships xmlns="$PKG"><Relationship Id="rId1" Type="$REL/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""")
            part("xl/worksheets/sheet1.xml", """<worksheet xmlns="$MAIN"><cols><col min="1" max="6" width="19" customWidth="1"/><col min="7" max="8" width="36" customWidth="1"/></cols><sheetData>""")
            fun row(vararg cells: Any) {
                val xml = cells.joinToString("") { value ->
                    if (value is Long) "<c><v>" + number(value,code) + "</v></c>"
                    else """<c t="inlineStr"><is><t xml:space="preserve">${escape(value.toString())}</t></is></c>"""
                }
                zip.write("<row>$xml</row>".toByteArray())
            }
            row("Date","Type","Amount ($code)","Category","Method","Merchant","Note","Reflection")
            data.entries.filter { it.day.startsWith(month) }.forEach {
                row(it.day, it.kind, if (it.kind == Kind.Expense) -it.amount else it.amount,
                    it.category, it.payment, it.merchant, it.note, it.reflection)
            }
            zip.write("</sheetData></worksheet>".toByteArray())
        }
    }
}
