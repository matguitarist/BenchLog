package io.github.matguitarist.benchlog.sync

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Exact wire-compatible port of BenchLogKit/LibraryKey.swift.
 * Seals device passcodes with AES-256-GCM before they leave the device:
 *   "sealed:v1:" + Base64(12-byte nonce || ciphertext || 16-byte tag)
 */
class LibraryKey private constructor(val bytes: ByteArray) {

    init {
        require(bytes.size == 32) { "LibraryKey must be 32 bytes" }
    }

    val recoveryCode: String
        get() {
            var bits = 0
            var value = 0
            val chars = StringBuilder()
            for (b in bytes) {
                value = (value shl 8) or (b.toInt() and 0xFF)
                bits += 8
                while (bits >= 5) {
                    chars.append(ALPHABET[(value ushr (bits - 5)) and 31])
                    bits -= 5
                }
            }
            if (bits > 0) {
                chars.append(ALPHABET[(value shl (5 - bits)) and 31])
            }
            return chars.chunked(4).joinToString("-")
        }

    fun seal(text: String, random: SecureRandom = SecureRandom()): String {
        val nonce = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(bytes, "AES"), GCMParameterSpec(128, nonce))
        val cipherAndTag = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(nonce.size + cipherAndTag.size)
        System.arraycopy(nonce, 0, combined, 0, nonce.size)
        System.arraycopy(cipherAndTag, 0, combined, nonce.size, cipherAndTag.size)
        return PREFIX + Base64.getEncoder().encodeToString(combined)
    }

    fun open(sealed: String): String {
        if (!sealed.startsWith(PREFIX)) return sealed
        val combined = try {
            Base64.getDecoder().decode(sealed.removePrefix(PREFIX))
        } catch (_: IllegalArgumentException) {
            return sealed
        }
        if (combined.size < 28) throw SyncException.WrongKey()
        val nonce = combined.copyOfRange(0, 12)
        val cipherAndTag = combined.copyOfRange(12, combined.size)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(bytes, "AES"), GCMParameterSpec(128, nonce))
            String(cipher.doFinal(cipherAndTag), Charsets.UTF_8)
        } catch (_: Exception) {
            throw SyncException.WrongKey()
        }
    }

    fun sealedRows(rows: List<SyncRow>): List<SyncRow> = rows.map { row ->
        if (row.table != "device") return@map row
        val passcode = row.data["passcode"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
        if (passcode.isNullOrEmpty()) return@map row
        val mutable = row.data.toMutableMap()
        mutable["passcode"] = JsonPrimitive(seal(passcode))
        row.copy(data = JsonObject(mutable))
    }

    fun openedRows(rows: List<SyncRow>): List<SyncRow> = rows.map { row ->
        if (row.table != "device") return@map row
        val passcode = row.data["passcode"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
        if (passcode.isNullOrEmpty()) return@map row
        val mutable = row.data.toMutableMap()
        mutable["passcode"] = JsonPrimitive(open(passcode))
        row.copy(data = JsonObject(mutable))
    }

    override fun equals(other: Any?): Boolean = other is LibraryKey && bytes.contentEquals(other.bytes)
    override fun hashCode(): Int = bytes.contentHashCode()

    companion object {
        const val PREFIX = "sealed:v1:"
        const val CHECK_TEXT = "BenchLog library key"
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generate(random: SecureRandom = SecureRandom()): LibraryKey {
            val raw = ByteArray(32).also { random.nextBytes(it) }
            return LibraryKey(raw)
        }

        fun fromBytes(bytes: ByteArray): LibraryKey? =
            if (bytes.size == 32) LibraryKey(bytes.copyOf()) else null

        fun fromRecoveryCode(code: String): LibraryKey? {
            var bits = 0
            var value = 0
            val out = ArrayList<Byte>(33)
            for (ch in code.uppercase()) {
                if (ch == '-' || ch.isWhitespace()) continue
                val index = ALPHABET.indexOf(ch)
                if (index < 0) return null
                value = (value shl 5) or index
                bits += 5
                if (bits >= 8) {
                    out.add(((value ushr (bits - 8)) and 0xFF).toByte())
                    bits -= 8
                }
            }
            if (out.size != 32) return null
            return LibraryKey(out.toByteArray())
        }
    }
}
