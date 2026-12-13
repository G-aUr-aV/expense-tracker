package dev.gaurav.cointrack

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

internal const val SHEET = "application/vnd.google-apps.spreadsheet"
internal const val EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
internal const val FOLDER = "application/vnd.google-apps.folder"
internal const val BACKUP = "application/octet-stream"
internal fun obj(vararg pairs: Pair<String, Any>) = JSONObject().apply { pairs.forEach { (k,v) -> put(k,v) } }
internal fun String.query() = URLEncoder.encode(this,"UTF-8")
internal class GoogleFailure(val status: Int) : IOException("Google service response $status")
internal data class Remote(val id: String, val slot: String, val mime: String, val version: String) {
    init { require(id.matches(Regex("[A-Za-z0-9_-]+"))) }
}
internal interface GoogleRequest {
    fun send(method: String, url: String, type: String, body: ByteArray?,
             headers: Map<String,String> = emptyMap()): JSONObject
}

internal class GoogleHttps(private val token: String, private val checkActive: () -> Unit) : GoogleRequest {
    override fun send(method: String, url: String, type: String, body: ByteArray?,
                      headers: Map<String,String>): JSONObject {
        checkActive()
        val target = URL(url)
        require(target.protocol == "https" && target.host in setOf("www.googleapis.com","sheets.googleapis.com"))
        val http = target.openConnection() as HttpsURLConnection
        try {
            http.connectTimeout = 15000
            http.readTimeout = 45000
            http.instanceFollowRedirects = false
            http.useCaches = false
            http.requestMethod = method
            http.setRequestProperty("Authorization","Bearer $token")
            headers.forEach { (name, value) -> http.setRequestProperty(name,value) }
            if (body != null) {
                http.doOutput = true
                http.setRequestProperty("Content-Type",type)
                http.setFixedLengthStreamingMode(body.size)
                http.outputStream.use { it.write(body) }
            }
            val status = http.responseCode
            if (method == "PUT" && status == 308) {
                val last = http.getHeaderField("Range")?.substringAfterLast('-')?.toIntOrNull() ?: throw IOException()
                return obj("next" to last+1)
            }
            if (status !in 200..299) throw GoogleFailure(status)
            if (headers.containsKey("X-Upload-Content-Length")) {
                val session = http.getHeaderField("Location") ?: throw IOException()
                require(URL(session).host == "www.googleapis.com")
                return obj("location" to session)
            }
            return http.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally { http.disconnect() }
    }
}

internal fun GoogleRequest.get(url: String) = send("GET",url,"",null)
internal fun GoogleRequest.post(url: String, data: JSONObject) =
    send("POST",url,"application/json; charset=UTF-8",data.toString().toByteArray())

// One installation owns its own folder. No name-based writes to user-created files.
internal class GoogleFiles(val api: GoogleRequest, private val space: String) {
    init { UUID.fromString(space) }
    private val root = "https://www.googleapis.com/drive/v3/files"
    private val fields = "id,mimeType,appProperties,version,parents"
    private fun remote(row: JSONObject) = Remote(row.getString("id"),
        row.getJSONObject("appProperties").getString("slot"), row.getString("mimeType"), row.optString("version"))

    fun list(parent: String? = null): List<Remote> {
        val location = if (parent == null) "appProperties has { key='slot' and value='root' }"
            else "'$parent' in parents"
        val q = "trashed = false and appProperties has { key='cointrack' and value='$space' } and $location"
        val url = "$root?spaces=drive&pageSize=1000&q=${q.query()}&fields=nextPageToken,incompleteSearch,files($fields)"
        return buildList {
            var page = ""
            do {
                val response = api.get(url + page)
                if (response.optBoolean("incompleteSearch")) throw IOException()
                val rows = response.getJSONArray("files")
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    if (row.getJSONObject("appProperties").optString("cointrack") == space) add(remote(row))
                }
                page = response.optString("nextPageToken").let { if (it.isBlank()) "" else "&pageToken=" + it.query() }
            } while (page.isNotEmpty())
        }
    }

    private fun meta(name: String, slot: String, mime: String, folder: String?) =
        obj("name" to name, "mimeType" to mime,"appProperties" to obj("cointrack" to space,"slot" to slot)).apply {
            if (folder != null) put("parents", JSONArray(listOf(folder)))
        }

    fun create(name: String, slot: String, mime: String, folder: String? = null) =
        remote(api.post("$root?fields=$fields",meta(name,slot,mime,folder)))

    fun upload(old: Remote?, folder: String, name: String, slot: String, mime: String, data: ByteArray): Remote {
        require(old == null || (old.mime == mime && old.slot == slot))
        val metadata = meta(name,slot,mime,if (old == null) folder else null)
        val path = if (old == null) "" else "/" + old.id
        val endpoint = "https://www.googleapis.com/upload/drive/v3/files$path"
        val method = if (old == null) "POST" else "PATCH"
        if (data.size > 5_000_000) {
            // The short-lived session URL stays in memory. An interrupted job rediscovers
            // the file by slot before initiating a new upload of the latest Room snapshot.
            val session = api.send(method,"$endpoint?uploadType=resumable&fields=$fields",
                "application/json; charset=UTF-8",metadata.toString().toByteArray(),
                mapOf("X-Upload-Content-Type" to mime,"X-Upload-Content-Length" to data.size.toString()))
                .getString("location")
            var offset = 0
            while (offset < data.size) {
                val end = minOf(data.size,offset+1024*1024)
                val reply = api.send("PUT",session,mime,data.copyOfRange(offset,end),
                    mapOf("Content-Range" to "bytes $offset-${end-1}/${data.size}"))
                if (!reply.has("next")) return remote(reply)
                val next = reply.getInt("next")
                if (next <= offset || next > end) throw IOException()
                offset = next
            }
            throw IOException()
        }
        val boundary = UUID.randomUUID().toString()
        val start = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n" +
            "--$boundary\r\nContent-Type: $mime\r\n\r\n"
        val end = "\r\n--$boundary--\r\n"
        return remote(api.send(method,"$endpoint?uploadType=multipart&fields=$fields",
            "multipart/related; boundary=$boundary", start.toByteArray() + data + end.toByteArray()))
    }
}
