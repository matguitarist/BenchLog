package io.github.matguitarist.benchlog.sync

import java.net.URI
import java.net.URLDecoder

data class SyncSetupConfig(
    val serverUrl: String,
    val token: String,
    val recoveryCode: String
)

/**
 * Parses QR code / link payloads created by BenchLog Mac's Settings > Sync > Share QR Code:
 *   benchlog://sync?v=1&url=<encoded>&token=<encoded>&key=<encoded>
 */
object SyncSetupUri {
    fun parse(raw: String): SyncSetupConfig? {
        val text = raw.trim()
        if (!text.startsWith("benchlog://sync", ignoreCase = true)) return null
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        val query = uri.rawQuery ?: return null
        val params = query.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
            val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
            k to v
        }.toMap()
        val url = params["url"]?.trim().orEmpty()
        val token = params["token"]?.trim().orEmpty()
        val key = params["key"]?.trim().orEmpty()
        if (url.isEmpty() || token.isEmpty() || key.isEmpty()) return null
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        return SyncSetupConfig(serverUrl = url, token = token, recoveryCode = key)
    }
}
