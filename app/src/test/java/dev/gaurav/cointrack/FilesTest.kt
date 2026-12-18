package dev.gaurav.cointrack

import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class FilesTest {
    private val entry = Entry(amount = 24010, category = "Coffee", payment = "Card", day = "2026-12-13",
        note = "=SUM(1,2) <test> & tea", merchant = "राम")
    private val data = Ledger(Preferences(currency = "INR"), listOf(entry, entry.copy(id="j",day="2027-01-12")), emptyList())
    @Test fun roundTripAndRejection() {
        val password = "example-test-password".toCharArray()
        val file = Archive.encrypt(data,password)
        assertFalse(file.decodeToString().contains("Coffee"))
        assertEquals(data,Archive.read(file.inputStream(),password))
        assertThrows(Exception::class.java) { Archive.read(file.inputStream(),"wrong".toCharArray()) }
        assertThrows(Exception::class.java) { Archive.read(file.copyOf(file.size - 1).inputStream(),password) }
        file[file.lastIndex] = (file.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { Archive.read(file.inputStream(),password) }
    }
    @Test fun encryptedRoundTripRetainsTheSceneAndToleratesRetiredThemes() {
        val password = "example-test-password".toCharArray()
        for (id in listOf("christmas", "newer-scene", null)) {
            val original = data.copy(prefs = data.prefs.copy(edition = id, theme = "Black", reduced = true))
            val file = Archive.encrypt(original, password)
            val restored = Archive.read(file.inputStream(), password)
            assertEquals(original, restored)
            assertEquals(if (id == "christmas") Edition.CHRISTMAS else Edition.COAST, restored.prefs.appearance().edition)
            assertTrue(restored.prefs.appearance().palette(false).black)
        }
    }

    @Test fun monthExport() {
        val bytes = ByteArrayOutputStream()
        Workbook.write(bytes,data,"2026-12")
        ZipInputStream(bytes.toByteArray().inputStream()).use { zip ->
            var count = 0
            while (true) {
                val item = zip.nextEntry ?: break
                val text = zip.readBytes().decodeToString()
                javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(text.byteInputStream())
                if (item.name.endsWith("sheet2.xml")) {
                    assertFalse(text.contains("2027-01"))
                    assertTrue(text.contains("<v>-240.1</v>"))
                    assertTrue(text.contains("&lt;test&gt; &amp; tea"))
                    assertFalse(text.contains("<f>"))
                }
                count++
            }
            assertEquals(9,count)
        }
    }
}
