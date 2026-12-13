package dev.gaurav.cointrack

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate

internal class SheetLayoutChanged : Exception()

// Write exact row ranges. A lost response can be retried without appending a second copy.
internal class GoogleSheet(private val api: GoogleRequest, file: Remote) {
    private val url = "https://sheets.googleapis.com/v4/spreadsheets/" + file.id
    private fun color(hex: Int) = obj("red" to ((hex shr 16) / 255.0),
        "green" to ((hex shr 8 and 255) / 255.0), "blue" to ((hex and 255) / 255.0))

    private fun value(cell: Any): Any = when (cell) {
        is LocalDate -> cell.toEpochDay() + 25569
        is BigDecimal -> cell.toDouble()
        else -> cell
    }

    private fun row(values: Cells, style: Int): JSONObject {
        val dark = style == 1
        val format = obj("backgroundColor" to color(listOf(0xffffff,0x164937,0xd6f1b5,0xf1f6eb)[style]),
            "textFormat" to obj("foregroundColor" to color(if (dark) 0xffffff else 0x123b30),
                "bold" to (style == 1 || style == 2), "fontSize" to if (style == 2) 12 else 10),
            "verticalAlignment" to "MIDDLE", "wrapStrategy" to "CLIP")
        return obj("values" to JSONArray(values.map { cell ->
            val v = value(cell)
            val data = obj("userEnteredValue" to obj((if (v is Number) "numberValue" else "stringValue") to v))
            val special = when (cell) {
                is LocalDate -> obj("type" to "DATE", "pattern" to "dd mmm yyyy")
                is BigDecimal -> obj("type" to "NUMBER", "pattern" to "#,##0.00;[Red]-#,##0.00;0.00")
                else -> null
            }
            data.put("userEnteredFormat", if (special == null) format else
                JSONObject(format.toString()).put("numberFormat",special))
        }))
    }

    private fun matches(remote: JSONArray?, values: Cells) = remote != null && values.indices.all { i ->
        val expected = value(values[i])
        val actual = remote.opt(i) ?: ""
        if (expected is Number && actual is Number) expected.toDouble() == actual.toDouble() else expected == actual
    }

    fun mirror(book: MonthlyBook, previouslySynced: Boolean) {
        val tabs = api.get("$url?fields=sheets(properties(sheetId,title,gridProperties(rowCount,columnCount)))").getJSONArray("sheets")
        val props = (0 until tabs.length()).map { tabs.getJSONObject(it).getJSONObject("properties") }
        val fresh = props.size == 1 && props.single().getString("title") !in book.tabs.map { it.title }
        if (fresh) {
            // An unfinished creation may leave a blank tab. Never repurpose a user's remaining tab.
            if (previouslySynced) throw SheetLayoutChanged()
            val title=props.single().getString("title").replace("'","''")
            val range="'$title'".query().replace("+","%20")
            val cells=api.get("$url/values/$range?valueRenderOption=FORMULA").optJSONArray("values")
            if (cells!=null && cells.length()>0) throw SheetLayoutChanged()
        }
        if (!fresh && book.tabs.any { tab -> props.none { it.getString("title") == tab.title } }) throw SheetLayoutChanged()
        val previous = if (fresh) JSONArray() else
            api.get("$url/values/Transactions!A1:Q?valueRenderOption=UNFORMATTED_VALUE").optJSONArray("values") ?: JSONArray()
        if (previous.length() > 0 && previous.optJSONArray(0)?.optString(16) != "Entry ID") throw SheetLayoutChanged()
        var requests = JSONArray()
        fun send() {
            if (requests.length() > 0) api.post("$url:batchUpdate",obj("requests" to requests))
            requests = JSONArray()
        }
        fun request(key: String, body: JSONObject) { requests.put(obj(key to body)) }
        var cells = 0
        // Prepare all four tabs atomically so interruption never leaves a half-created schema.
        val ids = book.tabs.mapIndexed { i, tab ->
            val prop = if (fresh) props.getOrNull(i) else props.first { it.getString("title") == tab.title }
            val id = prop?.getInt("sheetId") ?: ((props.first().getLong("sheetId") + i) % Int.MAX_VALUE).toInt()
            val existing = prop?.getJSONObject("gridProperties")
            val grid = obj("frozenRowCount" to 1, "hideGridlines" to true,
                "rowCount" to maxOf(existing?.optInt("rowCount") ?: 0, tab.rows.size + 32, 100),
                "columnCount" to maxOf(existing?.optInt("columnCount") ?: 0, tab.widths.size))
            val properties = obj("sheetId" to id,"title" to tab.title,"gridProperties" to grid,
                "tabColorStyle" to obj("rgbColor" to color(listOf(0x164937,0x5da375,0xe6a65e,0x618caa)[i])))
            if (prop == null) request("addSheet",obj("properties" to properties))
            else request("updateSheetProperties",obj("properties" to properties,
                "fields" to "title,gridProperties.rowCount,gridProperties.columnCount,gridProperties.frozenRowCount,gridProperties.hideGridlines,tabColorStyle"))
            if (fresh) {
                fun size(dimension: String, start: Int, end: Int, pixels: Int) {
                    request("updateDimensionProperties",obj("range" to obj("sheetId" to id,"dimension" to dimension,
                        "startIndex" to start,"endIndex" to end),"properties" to obj("pixelSize" to pixels),"fields" to "pixelSize"))
                }
                tab.widths.forEachIndexed { col,w -> size("COLUMNS",col,col+1,w*8) }
                size("ROWS",0,1,40)
            }
            id
        }
        book.tabs.forEachIndexed { i,tab ->
            val id = ids[i]
            fun range(start: Int) = obj("sheetId" to id, "startRowIndex" to start,
                "startColumnIndex" to 0, "endColumnIndex" to tab.header.size)
            fun update(start: Int, rows: JSONArray) {
                request("updateCells", obj("start" to obj("sheetId" to id,"rowIndex" to start,"columnIndex" to 0),
                    "rows" to rows,"fields" to "userEnteredValue,userEnteredFormat"))
            }
            val journal = tab.title == "Transactions"
            if (!fresh && (!journal || previous.length() > tab.rows.size + 1)) {
                request("updateCells",obj("range" to range(if (journal) tab.rows.size + 1 else 0),
                    "fields" to "userEnteredValue,userEnteredFormat"))
            }
            if (!journal || !matches(previous.optJSONArray(0),tab.header)) update(0,JSONArray().put(row(tab.header,1)))
            var block = JSONArray()
            fun flush(end: Int) {
                if (block.length() > 0) update(end - block.length(),block)
                block = JSONArray()
                if (cells >= 1700) { send(); cells = 0 }
            }
            tab.rows.forEachIndexed { index,values ->
                val pos = index + 1
                if (journal && matches(previous.optJSONArray(pos),values)) flush(pos)
                else {
                    block.put(row(values,tab.style(pos)))
                    cells += values.size
                    if (cells >= 1700) flush(pos+1)
                }
            }
            flush(tab.rows.size+1)
            if (journal && fresh) request("setBasicFilter",obj("filter" to obj("range" to range(0))))
        }
        send()
    }
}
