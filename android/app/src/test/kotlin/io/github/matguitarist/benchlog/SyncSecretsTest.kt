package io.github.matguitarist.benchlog

import android.content.SharedPreferences
import io.github.matguitarist.androidlib.store.InMemorySecrets
import io.github.matguitarist.androidlib.store.SecretException
import io.github.matguitarist.androidlib.store.Secrets
import io.github.matguitarist.benchlog.data.SyncSecrets
import io.github.matguitarist.benchlog.data.SyncSecrets.Companion.LIBRARY_KEY
import io.github.matguitarist.benchlog.data.SyncSecrets.Companion.TOKEN
import io.github.matguitarist.benchlog.data.SyncSecrets.Saved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SyncSecretsTest {
    private val plain = FakePreferences()

    @Test
    fun theTokenAndLibraryKeyOfAnEarlierVersionMoveOutOfThePlainFile() {
        plain.values += mapOf("accent" to "teal", TOKEN to "tok-1", LIBRARY_KEY to "ABCD-EFGH")
        val secrets = InMemorySecrets()
        assertEquals(Saved("tok-1", "ABCD-EFGH"), SyncSecrets(plain, secrets).load())
        assertEquals(mapOf<String, Any?>("accent" to "teal"), plain.values)
        assertEquals(Saved("tok-1", "ABCD-EFGH"), SyncSecrets(plain, secrets).load())
    }

    @Test
    fun savingLeavesNothingInThePlainFile() {
        val secrets = InMemorySecrets()
        SyncSecrets(plain, secrets).save("tok-2", "WXYZ-2345")
        assertEquals(emptyMap<String, Any?>(), plain.values)
        assertEquals(Saved("tok-2", "WXYZ-2345"), SyncSecrets(plain, secrets).load())
    }

    @Test
    fun nothingSavedIsEmptyAndNotUnreadable() {
        assertEquals(Saved("", ""), SyncSecrets(plain, InMemorySecrets()).load())
    }

    /** A phone whose Keystore fails, on writing, reading, or giving back what was written. */
    private class BrokenSecrets(private val failsToWrite: Boolean) : Secrets {
        override fun read(name: String): ByteArray = throw SecretException("unreadable")
        override fun write(name: String, value: ByteArray?) { if (failsToWrite) throw SecretException("unsaved") }
        override fun contains(name: String) = true
    }

    @Test
    fun theLibraryKeyIsNeverRemovedBeforeItsEncryptedCopyOpens() {
        for (failsToWrite in listOf(true, false)) {
            plain.values[LIBRARY_KEY] = "ABCD-EFGH"
            assertEquals("ABCD-EFGH", SyncSecrets(plain, BrokenSecrets(failsToWrite)).load().recoveryCode)
            assertEquals("ABCD-EFGH", plain.values[LIBRARY_KEY])
        }
    }

    @Test
    fun whatCannotBeOpenedIsToldApartFromNothing() {
        assertEquals(Saved(null, null), SyncSecrets(plain, BrokenSecrets(failsToWrite = false)).load())
        assertThrows(SecretException::class.java) { SyncSecrets(plain, BrokenSecrets(failsToWrite = true)).save("t", "k") }
    }

    /** Preferences in memory, with what SyncSecrets uses. */
    private class FakePreferences : SharedPreferences {
        val values = HashMap<String, Any?>()
        override fun getString(key: String, defValue: String?): String? = values[key] as String? ?: defValue
        override fun contains(key: String) = key in values
        override fun getAll(): Map<String, *> = values
        override fun edit() = object : SharedPreferences.Editor {
            override fun remove(key: String) = apply { values.remove(key) }
            override fun commit() = true
            override fun apply() = Unit
            override fun putString(key: String, value: String?) = apply { values[key] = value }
            override fun putStringSet(key: String, value: Set<String>?) = TODO()
            override fun putInt(key: String, value: Int) = TODO()
            override fun putLong(key: String, value: Long) = TODO()
            override fun putFloat(key: String, value: Float) = TODO()
            override fun putBoolean(key: String, value: Boolean) = TODO()
            override fun clear() = TODO()
        }
        override fun getStringSet(key: String, defValues: Set<String>?) = TODO()
        override fun getInt(key: String, defValue: Int) = TODO()
        override fun getLong(key: String, defValue: Long) = TODO()
        override fun getFloat(key: String, defValue: Float) = TODO()
        override fun getBoolean(key: String, defValue: Boolean) = TODO()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }
}
