package io.github.matguitarist.benchlog.sync

import io.github.matguitarist.benchlog.data.BenchDatabase
import io.github.matguitarist.benchlog.model.SyncReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class SyncRow(
    val table: String,
    val id: String,
    val updatedAt: String,
    val deletedAt: String?,
    val data: JsonObject
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("table", table)
        put("id", id)
        put("updatedAt", updatedAt)
        if (deletedAt != null) put("deletedAt", deletedAt) else put("deletedAt", JsonNull)
        put("data", data)
    }

    companion object {
        fun fromJson(obj: JsonObject): SyncRow = SyncRow(
            table = obj.getValue("table").jsonPrimitive.content,
            id = obj.getValue("id").jsonPrimitive.content,
            updatedAt = obj.getValue("updatedAt").jsonPrimitive.content,
            deletedAt = obj["deletedAt"]?.let { if (it is JsonNull) null else it.jsonPrimitive.contentOrNull },
            data = obj.getValue("data").jsonObject
        )
    }
}

data class QueuedChange(
    val table: String,
    val id: String,
    val version: Int
)

data class ServerLibrary(
    val libraryId: String?,
    val rows: Int,
    val files: Int,
    val cursor: Int,
    val numbers: Map<String, Int>
)

data class PushResult(val applied: Int, val cursor: Int)

data class PullPage(val rows: List<SyncRow>, val cursor: Int, val more: Boolean)

sealed class SyncException(message: String) : Exception(message) {
    class Unreachable(val detail: String) : SyncException("Unable to reach server: $detail")
    class Unauthorized : SyncException("The server refused the token.")
    class Server(val status: Int, val detail: String) : SyncException("Server answered $status: $detail")
    class OtherLibrary(val rows: Int) : SyncException("Server already holds another library ($rows rows).")
    class FileMismatch(val fileId: String) : SyncException("File SHA-256 mismatch for $fileId")
    class WrongKey : SyncException("Library key does not match this server's library.")
}

interface SyncTransport {
    suspend fun library(): ServerLibrary
    suspend fun claim(libraryId: String)
    suspend fun push(rows: List<SyncRow>): PushResult
    suspend fun pull(after: Int, limit: Int): PullPage
    suspend fun take(sequence: String, count: Int): Int
    suspend fun start(sequence: String, atLeast: Int)
    suspend fun hasFile(id: String): Boolean
    suspend fun upload(id: String, data: ByteArray)
    suspend fun download(id: String): ByteArray
}

class HttpSyncTransport(
    private val baseUrl: String,
    private val token: String
) : SyncTransport {

    private val json = Json { ignoreUnknownKeys = true }
    private val normalizedBase = baseUrl.trimEnd('/')

    private suspend fun request(
        method: String,
        path: String,
        body: ByteArray? = null,
        headers: Map<String, String> = emptyMap()
    ): Pair<Int, Pair<ByteArray, Map<String, String>>> = withContext(Dispatchers.IO) {
        val url = URL("$normalizedBase/$path")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $token")
            if (body != null && !headers.containsKey("Content-Type")) {
                setRequestProperty("Content-Type", "application/json")
            }
            for ((k, v) in headers) setRequestProperty(k, v)
            if (body != null) {
                doOutput = true
                outputStream.use { it.write(body) }
            }
        }
        val code = try {
            conn.responseCode
        } catch (e: Exception) {
            throw SyncException.Unreachable(e.message ?: e.javaClass.simpleName)
        }
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val bytes = if (method == "HEAD" || stream == null) ByteArray(0) else stream.use {
            val out = ByteArrayOutputStream()
            it.copyTo(out)
            out.toByteArray()
        }
        val respHeaders = conn.headerFields
            .filterKeys { it != null }
            .mapKeys { it.key.lowercase() }
            .mapValues { it.value.firstOrNull().orEmpty() }
        conn.disconnect()

        if (code == 401) throw SyncException.Unauthorized()
        if (code >= 300 && !(method == "HEAD" && code == 404)) {
            val msg = runCatching {
                json.parseToJsonElement(bytes.decodeToString()).jsonObject["error"]?.jsonPrimitive?.contentOrNull
            }.getOrNull() ?: "HTTP $code"
            throw SyncException.Server(code, msg)
        }
        code to (bytes to respHeaders)
    }

    private suspend fun jsonRequest(method: String, path: String, payload: JsonElement? = null): JsonObject {
        val body = payload?.toString()?.toByteArray(Charsets.UTF_8)
        val (_, pair) = request(method, path, body)
        return json.parseToJsonElement(pair.first.decodeToString()).jsonObject
    }

    override suspend fun library(): ServerLibrary {
        val obj = jsonRequest("GET", "v1/library")
        val nums = obj["numbers"]?.jsonObject?.mapValues { it.value.jsonPrimitive.int } ?: emptyMap()
        return ServerLibrary(
            libraryId = obj["libraryId"]?.let { if (it is JsonNull) null else it.jsonPrimitive.contentOrNull },
            rows = obj["rows"]?.jsonPrimitive?.int ?: 0,
            files = obj["files"]?.jsonPrimitive?.int ?: 0,
            cursor = obj["cursor"]?.jsonPrimitive?.int ?: 0,
            numbers = nums
        )
    }

    override suspend fun claim(libraryId: String) {
        jsonRequest("POST", "v1/library", buildJsonObject { put("libraryId", libraryId) })
    }

    override suspend fun push(rows: List<SyncRow>): PushResult {
        val payload = buildJsonObject {
            put("rows", buildJsonArray { rows.forEach { add(it.toJson()) } })
        }
        val obj = jsonRequest("POST", "v1/push", payload)
        return PushResult(
            applied = obj["applied"]?.jsonPrimitive?.int ?: 0,
            cursor = obj["cursor"]?.jsonPrimitive?.int ?: 0
        )
    }

    override suspend fun pull(after: Int, limit: Int): PullPage {
        val obj = jsonRequest("GET", "v1/pull?after=$after&limit=$limit")
        val rows = obj["rows"]?.jsonArray?.map { SyncRow.fromJson(it.jsonObject) } ?: emptyList()
        return PullPage(
            rows = rows,
            cursor = obj["cursor"]?.jsonPrimitive?.int ?: after,
            more = obj["more"]?.jsonPrimitive?.boolean ?: false
        )
    }

    override suspend fun take(sequence: String, count: Int): Int {
        val obj = jsonRequest("POST", "v1/numbers/$sequence", buildJsonObject { put("count", count) })
        return obj["first"]?.jsonPrimitive?.int ?: throw SyncException.Server(500, "no number")
    }

    override suspend fun start(sequence: String, atLeast: Int) {
        jsonRequest("POST", "v1/numbers/$sequence/start", buildJsonObject { put("atLeast", atLeast) })
    }

    override suspend fun hasFile(id: String): Boolean {
        val (code, _) = request("HEAD", "v1/files/$id")
        return code == 200
    }

    override suspend fun upload(id: String, data: ByteArray) {
        val sha = sha256Hex(data)
        request(
            "PUT",
            "v1/files/$id",
            body = data,
            headers = mapOf("X-Sha256" to sha, "Content-Type" to "application/octet-stream")
        )
    }

    override suspend fun download(id: String): ByteArray {
        val (_, pair) = request("GET", "v1/files/$id")
        val (bytes, headers) = pair
        val expected = headers["x-sha256"]?.lowercase()
        if (!expected.isNullOrEmpty() && expected != sha256Hex(bytes)) {
            throw SyncException.FileMismatch(id)
        }
        return bytes
    }

    companion object {
        fun sha256Hex(data: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    }
}

/**
 * Exact Android twin of BenchLogKit/SyncEngine.swift:
 * uploads attachment files first, pushes sealed rows, pulls pages, applies opened rows,
 * tops up reserved ticket blocks, and downloads missing attachment files.
 */
class SyncEngine(
    private val db: BenchDatabase,
    private val transport: SyncTransport,
    private val key: LibraryKey,
    private val pageSize: Int = 500
) {
    private fun keyCheckRow(): SyncRow = SyncRow(
        table = "meta",
        id = "keyCheck",
        updatedAt = "1970-01-01 00:00:00.000",
        deletedAt = null,
        data = buildJsonObject { put("value", key.seal(LibraryKey.CHECK_TEXT)) }
    )

    suspend fun connect(join: Boolean = false): SyncReport {
        val server = transport.library()
        val mine = db.libraryId()
        if (server.libraryId == null && server.rows == 0) {
            transport.claim(mine)
            transport.push(listOf(keyCheckRow()))
            for ((seq, next) in db.localNextNumbers()) {
                transport.start(seq, next)
            }
            db.queueEverything()
            db.setLocalMeta("syncCursor", "0")
        } else if (server.libraryId != mine) {
            val theirs = server.libraryId ?: throw SyncException.OtherLibrary(server.rows)
            if (!join) throw SyncException.OtherLibrary(server.rows)
            val first = transport.pull(after = 0, limit = 5)
            val check = first.rows
                .firstOrNull { it.table == "meta" && it.id == "keyCheck" }
                ?.data?.get("value")?.jsonPrimitive?.contentOrNull
            val opened = check?.let { runCatching { key.open(it) }.getOrNull() }
            if (opened != LibraryKey.CHECK_TEXT) throw SyncException.WrongKey()
            db.clearForJoin(theirs)
        }
        return sync()
    }

    suspend fun sync(): SyncReport {
        var pushed = 0
        var pulled = 0
        var uploaded = 0
        var downloaded = 0

        // 1. Push queued local changes (attachment files before their rows)
        while (true) {
            val batch = db.queuedChanges(pageSize)
            if (batch.isEmpty()) break
            for ((change, row) in batch) {
                if (change.table == "attachment" && row != null && row.deletedAt == null) {
                    val file = db.fileForAttachmentId(change.id)
                    if (file != null && file.exists() && !transport.hasFile(change.id)) {
                        transport.upload(change.id, file.readBytes())
                        uploaded++
                    }
                }
            }
            val rows = key.sealedRows(batch.mapNotNull { it.second })
            if (rows.isNotEmpty()) {
                pushed += transport.push(rows).applied
            }
            db.dequeue(batch.map { it.first })
            if (batch.size < pageSize) break
        }

        // 2. Pull all pages and apply in one transaction
        var cursor = db.syncCursor()
        val incoming = mutableListOf<SyncRow>()
        while (true) {
            val page = transport.pull(after = cursor, limit = pageSize)
            incoming += page.rows
            cursor = page.cursor
            if (!page.more) break
        }
        if (incoming.isNotEmpty()) {
            pulled = db.apply(key.openedRows(incoming))
        }
        db.setLocalMeta("syncCursor", cursor.toString())

        // 3. Top up offline ticket blocks
        if (db.reservedTickets() < BenchDatabase.TICKET_RESERVE) {
            val first = transport.take("ticket", BenchDatabase.TICKET_BLOCK_SIZE)
            db.addTicketBlock(first, BenchDatabase.TICKET_BLOCK_SIZE)
        }

        // 4. Download missing attachment files
        for (att in db.attachmentsMissingFiles()) {
            if (transport.hasFile(att.id)) {
                db.storeFile(transport.download(att.id), att)
                downloaded++
            }
        }

        db.setLocalMeta("syncedAt", (System.currentTimeMillis() / 1000.0).toString())
        return SyncReport(pushed = pushed, pulled = pulled, uploaded = uploaded, downloaded = downloaded)
    }
}
