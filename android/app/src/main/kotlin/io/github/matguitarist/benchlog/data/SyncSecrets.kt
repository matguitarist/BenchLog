package io.github.matguitarist.benchlog.data

import android.content.SharedPreferences
import io.github.matguitarist.androidlib.store.SecretException
import io.github.matguitarist.androidlib.store.Secrets

/**
 * The server's token and the Library Key, encrypted by [secrets]. Early versions kept both readable in [plain]:
 * [load] moves them, and removes the readable copy only once the encrypted one opens, because a lost Library Key
 * can't be made again.
 *
 * Off the main thread: the Android Keystore takes its time.
 */
class SyncSecrets(private val plain: SharedPreferences, private val secrets: Secrets) {
    /** Empty when nothing is saved, null when something is that this phone can't open. */
    data class Saved(val token: String?, val recoveryCode: String?)

    fun load(): Saved = Saved(token = open(TOKEN), recoveryCode = open(LIBRARY_KEY))

    /** Throws [SecretException] when the phone couldn't keep them. */
    fun save(token: String, recoveryCode: String) {
        secrets.set(LIBRARY_KEY, recoveryCode)
        secrets.set(TOKEN, token)
        forgetPlain(TOKEN, LIBRARY_KEY)
    }

    private fun open(name: String): String? {
        val readable = plain.getString(name, null)
        if (!readable.isNullOrEmpty()) {
            try {
                secrets.set(name, readable)
                if (secrets.string(name) == readable) forgetPlain(name)
            } catch (_: SecretException) {
                // It stays where it is, and moves the next time the app opens.
            }
            return readable
        }
        return try {
            secrets.read(name)?.toString(Charsets.UTF_8).orEmpty()
        } catch (_: SecretException) {
            null
        }
    }

    private fun forgetPlain(vararg names: String) {
        val edit = plain.edit()
        names.forEach { edit.remove(it) }
        edit.commit()
    }

    companion object {
        const val TOKEN = "server_token"
        const val LIBRARY_KEY = "library_key"
    }
}
