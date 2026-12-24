package io.github.matguitarist.benchlog

import io.github.matguitarist.benchlog.model.*
import io.github.matguitarist.benchlog.sync.LibraryKey
import io.github.matguitarist.benchlog.sync.SyncException
import io.github.matguitarist.benchlog.sync.SyncRow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class LibraryKeyTest {

    @Test
    fun recoveryCodeRoundTrip() {
        val key = LibraryKey.generate()
        val code = key.recoveryCode
        assertTrue(code.contains("-"))
        val parsed = LibraryKey.fromRecoveryCode(code)
        assertEquals(key, parsed)
        // Lowercase and spaces/no dashes should also parse
        val messy = code.lowercase().replace("-", " ")
        assertEquals(key, LibraryKey.fromRecoveryCode(messy))
    }

    @Test
    fun invalidRecoveryCodeReturnsNull() {
        assertNull(LibraryKey.fromRecoveryCode("NOT-A-VALID-KEY"))
        assertNull(LibraryKey.fromRecoveryCode("0000-1111-IIII-OOOO"))
    }

    @Test
    fun sealAndOpenRoundTrip() {
        val key = LibraryKey.generate()
        val sealed = key.seal("2580")
        assertTrue(sealed.startsWith(LibraryKey.PREFIX))
        assertNotEquals("2580", sealed)
        assertEquals("2580", key.open(sealed))
    }

    @Test
    fun openPlaintextLegacyPasscodeReturnsUnchanged() {
        val key = LibraryKey.generate()
        assertEquals("1234", key.open("1234"))
    }

    @Test(expected = SyncException.WrongKey::class)
    fun openWithWrongKeyThrows() {
        val keyA = LibraryKey.generate()
        val keyB = LibraryKey.generate()
        val sealed = keyA.seal(LibraryKey.CHECK_TEXT)
        keyB.open(sealed)
    }

    @Test
    fun sealedRowsOnlySealsDevicePasscode() {
        val key = LibraryKey.generate()
        val deviceRow = SyncRow(
            table = "device",
            id = "d1",
            updatedAt = "2026-11-27 12:00:00.000",
            deletedAt = null,
            data = buildJsonObject {
                put("id", "d1")
                put("passcode", "491208")
                put("brand", "Apple")
            }
        )
        val noteRow = SyncRow(
            table = "note",
            id = "n1",
            updatedAt = "2026-11-27 12:00:00.000",
            deletedAt = null,
            data = buildJsonObject {
                put("id", "n1")
                put("text", "Replaced port")
            }
        )
        val sealed = key.sealedRows(listOf(deviceRow, noteRow))
        val sealedPass = sealed[0].data["passcode"]!!.jsonPrimitive.content
        assertTrue(sealedPass.startsWith(LibraryKey.PREFIX))
        assertEquals("Replaced port", sealed[1].data["text"]!!.jsonPrimitive.content)

        val opened = key.openedRows(sealed)
        assertEquals("491208", opened[0].data["passcode"]!!.jsonPrimitive.content)
    }

    @Test
    fun syncRowJsonRoundTrip() {
        val row = SyncRow(
            table = "repair",
            id = "r1",
            updatedAt = "2026-11-27 12:00:00.000",
            deletedAt = null,
            data = buildJsonObject {
                put("id", "r1")
                put("ticketNumber", 42)
                put("status", "inProgress")
            }
        )
        val decoded = SyncRow.fromJson(row.toJson())
        assertEquals(row, decoded)
    }

    @Test
    fun modelsDateAndCustomerDigits() {
        assertEquals("5145550142", Customer.digits("(514) 555-0142"))
        val now = Instant.parse("2026-11-27T17:00:00Z")
        val repair = Repair(
            id = "r1",
            deviceId = "d1",
            ticketNumber = 7,
            status = RepairStatus.IN_PROGRESS,
            complaint = "No power",
            receivedAt = "2026-11-24 10:00:00.000",
            promisedAt = "2026-11-26 10:00:00.000",
            createdAt = "2026-11-24 10:00:00.000",
            updatedAt = "2026-11-24 10:00:00.000"
        )
        assertEquals("#0007", repair.ticketLabel)
        assertEquals(3, repair.benchDays(now))
        assertTrue(repair.isOverdue(now))
    }

    @Test
    fun syncSetupUriParsesMacQrPayload() {
        val raw = "benchlog://sync?v=1&url=https%3A%2F%2Fbenchlog.example.ts.net%3A8420&token=abc%2B123&key=ABCD-EFGH-JKLM"
        val parsed = io.github.matguitarist.benchlog.sync.SyncSetupUri.parse(raw)
        assertNotNull(parsed)
        assertEquals("https://benchlog.example.ts.net:8420", parsed!!.serverUrl)
        assertEquals("abc+123", parsed.token)
        assertEquals("ABCD-EFGH-JKLM", parsed.recoveryCode)
        assertNull(io.github.matguitarist.benchlog.sync.SyncSetupUri.parse("https://example.com"))
    }
}
