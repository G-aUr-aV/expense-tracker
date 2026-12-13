package dev.gaurav.cointrack

import java.io.OutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object Workbook {
    private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PKG = "http://schemas.openxmlformats.org/package/2006/relationships"
    private fun escape(s: String) = s.filter { it >= ' ' || it == '\n' || it == '\t' }
        .replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")

    fun write(output: OutputStream, data: Ledger, month: String) = write(output, MonthlyBooks(data).render(month))

    internal fun write(output: OutputStream, book: MonthlyBook) {
        ZipOutputStream(output.buffered()).use { zip ->
            fun emit(xml: String) = zip.write(xml.toByteArray())
            fun part(path: String, xml: String) {
                zip.putNextEntry(ZipEntry(path))
                emit(xml)
            }
            val ids = 1..book.tabs.size
            val kind = "application/vnd.openxmlformats-officedocument.spreadsheetml"
            part("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                <Default Extension="xml" ContentType="application/xml"/>
                <Override PartName="/xl/workbook.xml" ContentType="$kind.sheet.main+xml"/>
                <Override PartName="/xl/styles.xml" ContentType="$kind.styles+xml"/>""" +
                ids.joinToString("") { """<Override PartName="/xl/worksheets/sheet$it.xml" ContentType="$kind.worksheet+xml"/>""" } + "</Types>")
            part("_rels/.rels", """<Relationships xmlns="$PKG"><Relationship Id="rId1" Type="$REL/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            part("xl/workbook.xml", """<workbook xmlns="$MAIN" xmlns:r="$REL"><sheets>""" +
                ids.joinToString("") { """<sheet name="${book.tabs[it-1].title}" sheetId="$it" r:id="rId$it"/>""" } + "</sheets></workbook>")
            part("xl/_rels/workbook.xml.rels", """<Relationships xmlns="$PKG"><Relationship Id="style" Type="$REL/styles" Target="styles.xml"/>""" +
                ids.joinToString("") { """<Relationship Id="rId$it" Type="$REL/worksheet" Target="worksheets/sheet$it.xml"/>""" } + "</Relationships>")
            part("xl/styles.xml", styles())
            ids.forEach { id ->
                val tab = book.tabs[id - 1]
                part("xl/worksheets/sheet$id.xml", """<worksheet xmlns="$MAIN"><sheetViews><sheetView workbookViewId="0" showGridLines="0"><pane ySplit="1" topLeftCell="A2" state="frozen"/></sheetView></sheetViews><cols>""")
                tab.widths.forEachIndexed { i,w ->
                    emit("""<col min="${i+1}" max="${i+1}" width="$w" customWidth="1"/>""")
                }
                emit("</cols><sheetData>")
                for (index in 0..tab.rows.size) {
                    val values = if (index == 0) tab.header else tab.rows[index-1]
                    val style = tab.style(index)
                    emit("""<row r="${index+1}" ht="${if (index == 0) 30 else 22}" customHeight="1">""" +
                        values.joinToString("") { cell ->
                            when (cell) {
                                is LocalDate -> """<c s="${style+8}"><v>${cell.toEpochDay()+25569}</v></c>"""
                                is BigDecimal -> """<c s="${style+4}"><v>${cell.toPlainString()}</v></c>"""
                                is Number -> """<c s="$style"><v>$cell</v></c>"""
                                else -> """<c s="$style" t="inlineStr"><is><t xml:space="preserve">${escape(cell.toString())}</t></is></c>"""
                            }
                        } + "</row>")
                }
                emit("</sheetData>")
                if (id == 2) emit("""<autoFilter ref="A1:Q${tab.rows.size+1}"/>""")
                emit("</worksheet>")
            }
        }
    }

    private fun styles() = """<styleSheet xmlns="$MAIN">
        <fonts count="3"><font><sz val="11"/><color rgb="FF123B30"/><name val="Calibri"/></font>
        <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
        <font><b/><sz val="12"/><color rgb="FF123B30"/><name val="Calibri"/></font></fonts>
        <fills count="5"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>
        <fill><patternFill patternType="solid"><fgColor rgb="FF164937"/></patternFill></fill>
        <fill><patternFill patternType="solid"><fgColor rgb="FFD6F1B5"/></patternFill></fill>
        <fill><patternFill patternType="solid"><fgColor rgb="FFF1F6EB"/></patternFill></fill></fills>
        <borders count="1"><border/></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
        <cellXfs count="12">""" + (0..11).joinToString("") {
            val style = it % 4
            """<xf numFmtId="${listOf(0,4,14)[it / 4]}" fontId="${if (style == 3) 0 else style}" fillId="${if (style == 0) 0 else style+1}" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1" applyFont="1"/>"""
        } + """</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
}
