package io.github.matguitarist.benchlog.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.github.matguitarist.benchlog.model.*
import io.github.matguitarist.benchlog.sync.QueuedChange
import io.github.matguitarist.benchlog.sync.SyncRow
import kotlinx.serialization.json.*
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID

/**
 * Local SQLite library matching BenchLog/docs/SCHEMA.md (v19) and Sync.swift.
 */
class BenchDatabase(
    context: Context,
    dbName: String = "benchlog.sqlite",
    val filesDir: File = File(context.filesDir, "Files")
) : SQLiteOpenHelper(context, dbName, null, SCHEMA_VERSION) {

    init {
        filesDir.mkdirs()
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE meta (
                key TEXT PRIMARY KEY NOT NULL,
                value TEXT NOT NULL,
                updatedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("INSERT INTO meta (key, value) VALUES ('nextTicketNumber', '1')")
        db.execSQL("INSERT INTO meta (key, value) VALUES ('nextInvoiceNumber', '1')")
        db.execSQL("INSERT INTO meta (key, value) VALUES ('libraryId', '${UUID.randomUUID().toString().replace("-", "").lowercase()}')")

        db.execSQL(
            """
            CREATE TABLE customer (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT '',
                phoneDigits TEXT NOT NULL DEFAULT '',
                email TEXT NOT NULL DEFAULT '',
                address TEXT NOT NULL DEFAULT '',
                documentsLanguage TEXT NOT NULL DEFAULT 'fr',
                isShop BOOLEAN NOT NULL DEFAULT 0,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX customer_name ON customer(name COLLATE NOCASE)")
        db.execSQL("CREATE INDEX customer_phone ON customer(phoneDigits)")

        db.execSQL(
            """
            CREATE TABLE device (
                id TEXT PRIMARY KEY NOT NULL,
                customerId TEXT NOT NULL REFERENCES customer(id),
                category TEXT NOT NULL,
                brand TEXT NOT NULL,
                model TEXT NOT NULL,
                revision TEXT NOT NULL DEFAULT '',
                serial TEXT NOT NULL DEFAULT '',
                colour TEXT NOT NULL DEFAULT '',
                condition TEXT NOT NULL DEFAULT '',
                passcode TEXT NOT NULL DEFAULT '',
                passcodeIsPattern BOOLEAN NOT NULL DEFAULT 0,
                purchaseCents INTEGER,
                disposition TEXT,
                salePriceCents INTEGER,
                soldAt DATETIME,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX device_customer ON device(customerId)")

        db.execSQL(
            """
            CREATE TABLE repair (
                id TEXT PRIMARY KEY NOT NULL,
                deviceId TEXT NOT NULL REFERENCES device(id),
                ticketNumber INTEGER NOT NULL UNIQUE,
                status TEXT NOT NULL,
                complaint TEXT NOT NULL,
                diagnosis TEXT NOT NULL DEFAULT '',
                receivedAt DATETIME NOT NULL,
                promisedAt DATETIME,
                completedAt DATETIME,
                pickedUpAt DATETIME,
                discountCents INTEGER NOT NULL DEFAULT 0,
                approvalRule TEXT NOT NULL DEFAULT 'go',
                approvalLimitCents INTEGER,
                warrantyOfId TEXT REFERENCES repair(id),
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX repair_device ON repair(deviceId)")
        db.execSQL("CREATE INDEX repair_status ON repair(status)")

        db.execSQL(
            """
            CREATE TABLE note (
                id TEXT PRIMARY KEY NOT NULL,
                ownerType TEXT NOT NULL,
                ownerId TEXT NOT NULL,
                kind TEXT NOT NULL DEFAULT 'text',
                text TEXT NOT NULL,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX note_owner ON note(ownerType, ownerId)")

        db.execSQL(
            """
            CREATE TABLE attachment (
                id TEXT PRIMARY KEY NOT NULL,
                ownerType TEXT NOT NULL,
                ownerId TEXT NOT NULL,
                kind TEXT NOT NULL,
                path TEXT NOT NULL,
                originalName TEXT NOT NULL,
                contentType TEXT NOT NULL,
                size INTEGER NOT NULL,
                caption TEXT NOT NULL DEFAULT '',
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX attachment_owner ON attachment(ownerType, ownerId)")

        db.execSQL(
            """
            CREATE TABLE part (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                sku TEXT NOT NULL DEFAULT '',
                vendor TEXT NOT NULL DEFAULT '',
                url TEXT NOT NULL DEFAULT '',
                costCents INTEGER,
                priceCents INTEGER,
                quantity INTEGER NOT NULL DEFAULT 0,
                lowStockThreshold INTEGER NOT NULL DEFAULT 0,
                kind TEXT NOT NULL DEFAULT 'part',
                condition TEXT,
                location TEXT NOT NULL DEFAULT '',
                notes TEXT NOT NULL DEFAULT '',
                barcode TEXT NOT NULL DEFAULT '',
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX part_name ON part(name COLLATE NOCASE)")

        db.execSQL(
            """
            CREATE TABLE partFit (
                partId TEXT NOT NULL REFERENCES part(id),
                category TEXT NOT NULL,
                brand TEXT NOT NULL,
                model TEXT NOT NULL,
                PRIMARY KEY (partId, category, brand, model)
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE partUse (
                id TEXT PRIMARY KEY NOT NULL,
                repairId TEXT NOT NULL REFERENCES repair(id),
                partId TEXT REFERENCES part(id),
                name TEXT NOT NULL,
                vendor TEXT NOT NULL DEFAULT '',
                quantity INTEGER NOT NULL DEFAULT 1,
                status TEXT NOT NULL,
                costCents INTEGER,
                priceCents INTEGER,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX partUse_repair ON partUse(repairId)")

        db.execSQL(
            """
            CREATE TABLE guide (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                format TEXT NOT NULL,
                tags TEXT NOT NULL DEFAULT '',
                fileId TEXT REFERENCES attachment(id),
                sourcePath TEXT NOT NULL DEFAULT '',
                sourceHash TEXT NOT NULL DEFAULT '',
                isOverview BOOLEAN NOT NULL DEFAULT 0,
                lastPage INTEGER NOT NULL DEFAULT 0,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE guideLink (
                guideId TEXT NOT NULL REFERENCES guide(id),
                category TEXT NOT NULL,
                brand TEXT NOT NULL DEFAULT '',
                model TEXT NOT NULL DEFAULT '',
                revision TEXT NOT NULL DEFAULT '',
                PRIMARY KEY (guideId, category, brand, model, revision)
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE labourLine (
                id TEXT PRIMARY KEY NOT NULL,
                repairId TEXT NOT NULL REFERENCES repair(id),
                description TEXT NOT NULL,
                kind TEXT NOT NULL,
                hundredthHours INTEGER NOT NULL DEFAULT 100,
                unitCents INTEGER NOT NULL DEFAULT 0,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE invoice (
                id TEXT PRIMARY KEY NOT NULL,
                repairId TEXT REFERENCES repair(id),
                deviceId TEXT REFERENCES device(id),
                customerId TEXT REFERENCES customer(id),
                kind TEXT NOT NULL,
                number INTEGER,
                issuedAt DATETIME NOT NULL,
                validUntil DATETIME,
                language TEXT NOT NULL,
                content TEXT NOT NULL,
                totalCents INTEGER NOT NULL,
                paidAt DATETIME,
                paymentMethod TEXT,
                decision TEXT,
                decidedAt DATETIME,
                fileId TEXT REFERENCES attachment(id),
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME,
                creditNumber INTEGER,
                creditsInvoiceId TEXT REFERENCES invoice(id)
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE stockMove (
                id TEXT PRIMARY KEY NOT NULL,
                partId TEXT NOT NULL REFERENCES part(id),
                delta INTEGER NOT NULL,
                quantityAfter INTEGER NOT NULL,
                reason TEXT NOT NULL,
                repairId TEXT REFERENCES repair(id),
                invoiceId TEXT REFERENCES invoice(id),
                restockId TEXT,
                note TEXT NOT NULL DEFAULT '',
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE restock (
                id TEXT PRIMARY KEY NOT NULL,
                vendor TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'draft',
                orderedAt DATETIME,
                receivedAt DATETIME,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE restockLine (
                id TEXT PRIMARY KEY NOT NULL,
                restockId TEXT NOT NULL REFERENCES restock(id),
                partId TEXT NOT NULL REFERENCES part(id),
                quantity INTEGER NOT NULL,
                costCents INTEGER,
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE boardReading (
                id TEXT PRIMARY KEY NOT NULL,
                repairId TEXT NOT NULL REFERENCES repair(id),
                board TEXT NOT NULL,
                target TEXT NOT NULL,
                isPin INTEGER NOT NULL DEFAULT 0,
                mode TEXT NOT NULL,
                value REAL,
                note TEXT NOT NULL DEFAULT '',
                createdAt DATETIME NOT NULL,
                updatedAt DATETIME NOT NULL,
                deletedAt DATETIME
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE catalog (
                category TEXT NOT NULL,
                brand TEXT NOT NULL,
                model TEXT NOT NULL,
                revision TEXT NOT NULL DEFAULT '',
                PRIMARY KEY (category, brand, model, revision)
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE syncQueue (
                tbl TEXT NOT NULL,
                id TEXT NOT NULL,
                version INTEGER NOT NULL DEFAULT 1,
                PRIMARY KEY (tbl, id)
            );
            """.trimIndent()
        )
        db.execSQL("CREATE TABLE syncFlag (applying INTEGER NOT NULL)")
        db.execSQL("INSERT INTO syncFlag VALUES (0)")

        for (table in SYNCED_TABLES) {
            for (event in listOf("INSERT", "UPDATE")) {
                db.execSQL(
                    """
                    CREATE TRIGGER sync_${table}_${event.lowercase()} AFTER $event ON $table
                    WHEN (SELECT applying FROM syncFlag) = 0 BEGIN
                        INSERT INTO syncQueue (tbl, id) VALUES ('$table', NEW.id)
                        ON CONFLICT (tbl, id) DO UPDATE SET version = version + 1;
                    END;
                    """.trimIndent()
                )
            }
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    // MARK: - Queries

    fun repairs(filter: String = "open"): List<RepairRow> {
        val where = when (filter) {
            "open" -> "r.deletedAt IS NULL AND r.status NOT IN ('pickedUp', 'cancelled')"
            "closed" -> "r.deletedAt IS NULL AND r.status IN ('pickedUp', 'cancelled')"
            else -> "r.deletedAt IS NULL"
        }
        val sql = """
            SELECT r.id, r.deviceId, r.ticketNumber, r.status, r.complaint, r.diagnosis,
                   r.receivedAt, r.promisedAt, r.completedAt, r.pickedUpAt, r.discountCents,
                   r.approvalRule, r.approvalLimitCents, r.warrantyOfId, r.createdAt, r.updatedAt, r.deletedAt,
                   d.id, d.customerId, d.category, d.brand, d.model, d.revision, d.serial, d.colour,
                   d.condition, d.passcode, d.passcodeIsPattern, d.createdAt, d.updatedAt, d.deletedAt,
                   c.id, c.name, c.phone, c.phoneDigits, c.email, c.address, c.documentsLanguage,
                   c.isShop, c.createdAt, c.updatedAt, c.deletedAt,
                   (SELECT count(*) FROM attachment a WHERE a.ownerType = 'repair' AND a.ownerId = r.id AND a.deletedAt IS NULL),
                   (SELECT wr.ticketNumber FROM repair wr WHERE wr.id = r.warrantyOfId)
            FROM repair r
            JOIN device d ON d.id = r.deviceId
            JOIN customer c ON c.id = d.customerId
            WHERE $where
            ORDER BY r.ticketNumber DESC
        """.trimIndent()
        val rows = mutableListOf<RepairRow>()
        readableDatabase.rawQuery(sql, null).use { cur ->
            while (cur.moveToNext()) rows += readRepairRow(cur)
        }
        return rows
    }

    fun repairDetail(repairId: String): RepairDetail? {
        val sql = """
            SELECT r.id, r.deviceId, r.ticketNumber, r.status, r.complaint, r.diagnosis,
                   r.receivedAt, r.promisedAt, r.completedAt, r.pickedUpAt, r.discountCents,
                   r.approvalRule, r.approvalLimitCents, r.warrantyOfId, r.createdAt, r.updatedAt, r.deletedAt,
                   d.id, d.customerId, d.category, d.brand, d.model, d.revision, d.serial, d.colour,
                   d.condition, d.passcode, d.passcodeIsPattern, d.createdAt, d.updatedAt, d.deletedAt,
                   c.id, c.name, c.phone, c.phoneDigits, c.email, c.address, c.documentsLanguage,
                   c.isShop, c.createdAt, c.updatedAt, c.deletedAt,
                   (SELECT count(*) FROM attachment a WHERE a.ownerType = 'repair' AND a.ownerId = r.id AND a.deletedAt IS NULL),
                   (SELECT wr.ticketNumber FROM repair wr WHERE wr.id = r.warrantyOfId)
            FROM repair r
            JOIN device d ON d.id = r.deviceId
            JOIN customer c ON c.id = d.customerId
            WHERE r.id = ? AND r.deletedAt IS NULL
        """.trimIndent()
        val row = readableDatabase.rawQuery(sql, arrayOf(repairId)).use { cur ->
            if (cur.moveToFirst()) readRepairRow(cur) else null
        } ?: return null

        val notes = mutableListOf<Note>()
        readableDatabase.rawQuery(
            """
            SELECT id, ownerType, ownerId, kind, text, createdAt, updatedAt, deletedAt
            FROM note
            WHERE ownerType = 'repair' AND ownerId = ? AND deletedAt IS NULL
            ORDER BY createdAt DESC, rowid DESC
            """.trimIndent(),
            arrayOf(repairId)
        ).use { cur ->
            while (cur.moveToNext()) {
                notes += Note(
                    id = cur.getString(0),
                    ownerType = NoteOwner.fromRaw(cur.getString(1)),
                    ownerId = cur.getString(2),
                    kind = NoteKind.fromRaw(cur.getString(3)),
                    text = cur.getString(4),
                    createdAt = cur.getString(5),
                    updatedAt = cur.getString(6),
                    deletedAt = cur.getStringOrNull(7)
                )
            }
        }

        val attachments = attachmentsFor(NoteOwner.REPAIR, repairId)

        val parts = mutableListOf<PartUse>()
        readableDatabase.rawQuery(
            """
            SELECT id, repairId, partId, name, vendor, quantity, status, costCents, priceCents
            FROM partUse
            WHERE repairId = ? AND deletedAt IS NULL
            ORDER BY createdAt ASC
            """.trimIndent(),
            arrayOf(repairId)
        ).use { cur ->
            while (cur.moveToNext()) {
                parts += PartUse(
                    id = cur.getString(0),
                    repairId = cur.getString(1),
                    partId = cur.getStringOrNull(2),
                    name = cur.getString(3),
                    vendor = cur.getString(4),
                    quantity = cur.getInt(5),
                    status = PartUseStatus.fromRaw(cur.getString(6)),
                    costCents = cur.getLongOrNull(7),
                    priceCents = cur.getLongOrNull(8)
                )
            }
        }

        return RepairDetail(row = row, notes = notes, attachments = attachments, parts = parts)
    }

    fun attachmentsFor(owner: NoteOwner, ownerId: String): List<Attachment> {
        val list = mutableListOf<Attachment>()
        readableDatabase.rawQuery(
            """
            SELECT id, ownerType, ownerId, kind, path, originalName, contentType, size, caption, createdAt, updatedAt, deletedAt
            FROM attachment
            WHERE ownerType = ? AND ownerId = ? AND deletedAt IS NULL
            ORDER BY CASE WHEN kind = 'intake' THEN 0 ELSE 1 END, createdAt ASC, rowid ASC
            """.trimIndent(),
            arrayOf(owner.rawValue, ownerId)
        ).use { cur ->
            while (cur.moveToNext()) list += readAttachment(cur)
        }
        return list
    }

    fun customers(): List<CustomerSummary> {
        val list = mutableListOf<CustomerSummary>()
        val sql = """
            SELECT c.id, c.name, c.phone, c.phoneDigits, c.email, c.address, c.documentsLanguage,
                   c.isShop, c.createdAt, c.updatedAt, c.deletedAt,
                   (SELECT count(*) FROM device d WHERE d.customerId = c.id AND d.deletedAt IS NULL),
                   (SELECT count(*) FROM repair r JOIN device d ON d.id = r.deviceId
                    WHERE d.customerId = c.id AND r.deletedAt IS NULL AND r.status NOT IN ('pickedUp', 'cancelled'))
            FROM customer c
            WHERE c.deletedAt IS NULL AND c.isShop = 0
            ORDER BY c.name COLLATE NOCASE ASC
        """.trimIndent()
        readableDatabase.rawQuery(sql, null).use { cur ->
            while (cur.moveToNext()) {
                val c = Customer(
                    id = cur.getString(0),
                    name = cur.getString(1),
                    phone = cur.getString(2),
                    phoneDigits = cur.getString(3),
                    email = cur.getString(4),
                    address = cur.getString(5),
                    documentsLanguage = cur.getString(6),
                    isShop = cur.getInt(7) != 0,
                    createdAt = cur.getString(8),
                    updatedAt = cur.getString(9),
                    deletedAt = cur.getStringOrNull(10)
                )
                list += CustomerSummary(c, cur.getInt(11), cur.getInt(12))
            }
        }
        return list
    }

    fun devicesForCustomer(customerId: String): List<Device> {
        val list = mutableListOf<Device>()
        readableDatabase.rawQuery(
            """
            SELECT id, customerId, category, brand, model, revision, serial, colour, condition,
                   passcode, passcodeIsPattern, createdAt, updatedAt, deletedAt
            FROM device
            WHERE customerId = ? AND deletedAt IS NULL
            ORDER BY createdAt DESC
            """.trimIndent(),
            arrayOf(customerId)
        ).use { cur ->
            while (cur.moveToNext()) {
                list += Device(
                    id = cur.getString(0),
                    customerId = cur.getString(1),
                    category = DeviceCategory.fromRaw(cur.getString(2)),
                    brand = cur.getString(3),
                    model = cur.getString(4),
                    revision = cur.getString(5),
                    serial = cur.getString(6),
                    colour = cur.getString(7),
                    condition = cur.getString(8),
                    passcode = cur.getString(9),
                    passcodeIsPattern = cur.getInt(10) != 0,
                    createdAt = cur.getString(11),
                    updatedAt = cur.getString(12),
                    deletedAt = cur.getStringOrNull(13)
                )
            }
        }
        return list
    }

    fun repairsForCustomer(customerId: String): List<RepairRow> =
        repairs("all").filter { it.customer.id == customerId }

    fun parts(): List<Part> {
        val list = mutableListOf<Part>()
        readableDatabase.rawQuery(
            """
            SELECT id, name, sku, vendor, costCents, priceCents, quantity, lowStockThreshold,
                   kind, condition, location, notes, barcode, createdAt, updatedAt, deletedAt
            FROM part
            WHERE deletedAt IS NULL
            ORDER BY name COLLATE NOCASE ASC
            """.trimIndent(),
            null
        ).use { cur ->
            while (cur.moveToNext()) {
                list += Part(
                    id = cur.getString(0),
                    name = cur.getString(1),
                    sku = cur.getString(2),
                    vendor = cur.getString(3),
                    costCents = cur.getLongOrNull(4),
                    priceCents = cur.getLongOrNull(5),
                    quantity = cur.getInt(6),
                    lowStockThreshold = cur.getInt(7),
                    kind = cur.getString(8),
                    condition = cur.getStringOrNull(9),
                    location = cur.getString(10),
                    notes = cur.getString(11),
                    barcode = cur.getString(12),
                    createdAt = cur.getString(13),
                    updatedAt = cur.getString(14),
                    deletedAt = cur.getStringOrNull(15)
                )
            }
        }
        return list
    }

    fun search(query: String): List<SearchHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val like = "%$q%"
        val digits = Customer.digits(q)
        val hits = mutableListOf<SearchHit>()

        // Repairs (by ticket, complaint, diagnosis, device brand/model/serial, customer name)
        val ticketNum = q.removePrefix("#").toIntOrNull()
        readableDatabase.rawQuery(
            """
            SELECT r.id, r.ticketNumber, d.brand, d.model, d.revision, c.name, r.complaint
            FROM repair r
            JOIN device d ON d.id = r.deviceId
            JOIN customer c ON c.id = d.customerId
            WHERE r.deletedAt IS NULL AND (
                r.complaint LIKE ? OR r.diagnosis LIKE ? OR
                d.brand LIKE ? OR d.model LIKE ? OR d.serial LIKE ? OR
                c.name LIKE ? ${if (ticketNum != null) "OR r.ticketNumber = $ticketNum" else ""}
            )
            ORDER BY r.ticketNumber DESC
            LIMIT 25
            """.trimIndent(),
            arrayOf(like, like, like, like, like, like)
        ).use { cur ->
            while (cur.moveToNext()) {
                val id = cur.getString(0)
                val num = "#%04d".format(cur.getInt(1))
                val dev = listOf(cur.getString(2), cur.getString(3), cur.getString(4)).filter { it.isNotBlank() }.joinToString(" ")
                val cust = cur.getString(5)
                hits += SearchHit("repair", id, "$num · $dev", "$cust — ${cur.getString(6)}", repairId = id)
            }
        }

        // Customers
        val phoneClause = if (digits.length >= 3) "OR phoneDigits LIKE ?" else ""
        val custArgs = if (digits.length >= 3) arrayOf(like, like, "%$digits%") else arrayOf(like, like)
        readableDatabase.rawQuery(
            """
            SELECT id, name, phone, email
            FROM customer
            WHERE deletedAt IS NULL AND isShop = 0 AND (name LIKE ? OR email LIKE ? $phoneClause)
            ORDER BY name COLLATE NOCASE ASC
            LIMIT 20
            """.trimIndent(),
            custArgs
        ).use { cur ->
            while (cur.moveToNext()) {
                val id = cur.getString(0)
                val sub = listOf(cur.getString(2), cur.getString(3)).filter { it.isNotBlank() }.joinToString(" · ")
                hits += SearchHit("customer", id, cur.getString(1), sub, customerId = id)
            }
        }

        // Parts
        readableDatabase.rawQuery(
            """
            SELECT id, name, sku, location, quantity
            FROM part
            WHERE deletedAt IS NULL AND (name LIKE ? OR sku LIKE ? OR barcode LIKE ? OR location LIKE ?)
            ORDER BY name COLLATE NOCASE ASC
            LIMIT 20
            """.trimIndent(),
            arrayOf(like, like, like, like)
        ).use { cur ->
            while (cur.moveToNext()) {
                val sub = listOf(cur.getString(2), cur.getString(3), "×${cur.getInt(4)}").filter { it.isNotBlank() }.joinToString(" · ")
                hits += SearchHit("part", cur.getString(0), cur.getString(1), sub)
            }
        }
        return hits
    }

    // MARK: - Mutations

    fun updateRepairStatus(repairId: String, newStatus: RepairStatus, now: Instant = Instant.now()) {
        val ts = BenchDate.now(now)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("status", newStatus.rawValue)
                put("updatedAt", ts)
                if (newStatus == RepairStatus.READY) put("completedAt", ts)
                if (newStatus == RepairStatus.PICKED_UP) put("pickedUpAt", ts)
            }
            db.update("repair", cv, "id = ?", arrayOf(repairId))
            val noteCv = ContentValues().apply {
                put("id", UUID.randomUUID().toString().lowercase())
                put("ownerType", NoteOwner.REPAIR.rawValue)
                put("ownerId", repairId)
                put("kind", NoteKind.STATUS.rawValue)
                put("text", newStatus.rawValue)
                put("createdAt", ts)
                put("updatedAt", ts)
            }
            db.insert("note", null, noteCv)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateDiagnosis(repairId: String, diagnosis: String, now: Instant = Instant.now()) {
        val cv = ContentValues().apply {
            put("diagnosis", diagnosis.trim())
            put("updatedAt", BenchDate.now(now))
        }
        writableDatabase.update("repair", cv, "id = ?", arrayOf(repairId))
    }

    fun addNote(ownerType: NoteOwner, ownerId: String, text: String, now: Instant = Instant.now()): Note {
        val trimmed = text.trim()
        val id = UUID.randomUUID().toString().lowercase()
        val ts = BenchDate.now(now)
        val cv = ContentValues().apply {
            put("id", id)
            put("ownerType", ownerType.rawValue)
            put("ownerId", ownerId)
            put("kind", NoteKind.TEXT.rawValue)
            put("text", trimmed)
            put("createdAt", ts)
            put("updatedAt", ts)
        }
        writableDatabase.insert("note", null, cv)
        return Note(id, ownerType, ownerId, NoteKind.TEXT, trimmed, ts, ts, null)
    }

    fun addPhoto(
        ownerType: NoteOwner,
        ownerId: String,
        bytes: ByteArray,
        originalName: String,
        kind: AttachmentKind? = null,
        now: Instant = Instant.now()
    ): Attachment {
        val id = UUID.randomUUID().toString().lowercase()
        val ts = BenchDate.now(now)
        val year = now.atZone(ZoneOffset.UTC).year
        val ext = originalName.substringAfterLast('.', "jpg").lowercase().ifBlank { "jpg" }
        val relative = "$year/$id.$ext"
        val dest = File(filesDir, relative)
        dest.parentFile?.mkdirs()
        dest.writeBytes(bytes)

        val chosenKind = kind ?: run {
            val inIntake = ownerType == NoteOwner.REPAIR && repairDetail(ownerId)?.row?.repair?.status == RepairStatus.INTAKE
            if (inIntake) AttachmentKind.INTAKE else AttachmentKind.PROGRESS
        }
        val contentType = when (ext) {
            "heic", "heif" -> "public.heic"
            "png" -> "public.png"
            else -> "public.jpeg"
        }

        val cv = ContentValues().apply {
            put("id", id)
            put("ownerType", ownerType.rawValue)
            put("ownerId", ownerId)
            put("kind", chosenKind.rawValue)
            put("path", relative)
            put("originalName", originalName)
            put("contentType", contentType)
            put("size", bytes.size.toLong())
            put("caption", "")
            put("createdAt", ts)
            put("updatedAt", ts)
        }
        writableDatabase.insert("attachment", null, cv)
        return Attachment(id, ownerType, ownerId, chosenKind, relative, originalName, contentType, bytes.size.toLong(), "", ts, ts, null)
    }

    /**
     * Opens a new repair, optionally creating a new customer and/or device.
     * Returns the new repair's UUID, or null if connected and out of reserved ticket numbers.
     */
    fun createRepair(
        existingCustomerId: String?,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        existingDeviceId: String?,
        category: DeviceCategory,
        brand: String,
        model: String,
        revision: String,
        serial: String,
        colour: String,
        passcode: String,
        complaint: String,
        now: Instant = Instant.now()
    ): String? {
        val ts = BenchDate.now(now)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val ticketNumber = takeNextTicketNumber(db) ?: return null

            val customerId = existingCustomerId ?: UUID.randomUUID().toString().lowercase().also { cid ->
                val cv = ContentValues().apply {
                    put("id", cid)
                    put("name", customerName.trim())
                    put("phone", customerPhone.trim())
                    put("phoneDigits", Customer.digits(customerPhone))
                    put("email", customerEmail.trim())
                    put("address", "")
                    put("documentsLanguage", "fr")
                    put("isShop", 0)
                    put("createdAt", ts)
                    put("updatedAt", ts)
                }
                db.insert("customer", null, cv)
            }

            val deviceId = existingDeviceId ?: UUID.randomUUID().toString().lowercase().also { did ->
                val cv = ContentValues().apply {
                    put("id", did)
                    put("customerId", customerId)
                    put("category", category.rawValue)
                    put("brand", brand.trim())
                    put("model", model.trim())
                    put("revision", revision.trim())
                    put("serial", serial.trim())
                    put("colour", colour.trim())
                    put("condition", "")
                    put("passcode", passcode.trim())
                    put("passcodeIsPattern", 0)
                    put("createdAt", ts)
                    put("updatedAt", ts)
                }
                db.insert("device", null, cv)
            }

            val repairId = UUID.randomUUID().toString().lowercase()
            val rcv = ContentValues().apply {
                put("id", repairId)
                put("deviceId", deviceId)
                put("ticketNumber", ticketNumber)
                put("status", RepairStatus.INTAKE.rawValue)
                put("complaint", complaint.trim())
                put("diagnosis", "")
                put("receivedAt", ts)
                put("discountCents", 0)
                put("approvalRule", "go")
                put("createdAt", ts)
                put("updatedAt", ts)
            }
            db.insert("repair", null, rcv)

            val ncv = ContentValues().apply {
                put("id", UUID.randomUUID().toString().lowercase())
                put("ownerType", NoteOwner.REPAIR.rawValue)
                put("ownerId", repairId)
                put("kind", NoteKind.STATUS.rawValue)
                put("text", RepairStatus.INTAKE.rawValue)
                put("createdAt", ts)
                put("updatedAt", ts)
            }
            db.insert("note", null, ncv)

            db.setTransactionSuccessful()
            return repairId
        } finally {
            db.endTransaction()
        }
    }

    private fun businessValue(key: String): String? {
        val business = metaValue(readableDatabase, "business") ?: return null
        return runCatching {
            Json.parseToJsonElement(business).jsonObject[key]?.jsonPrimitive?.contentOrNull
        }.getOrNull()
    }

    /** The language a new customer's documents start in: French in Québec, English elsewhere. */
    fun defaultDocumentsLanguage(): String =
        when (businessCountry()) {
            "CA" -> if ((businessValue("region") ?: "QC") == "QC") "fr" else "en"
            "FR", "BE", "LU", "CH" -> "fr"
            else -> "en"
        }

    /** The country whose currency prices are in, such as "CA" or "FR". */
    fun businessCountry(): String =
        businessValue("country")?.uppercase()?.takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } } ?: "CA"

    /** Adds a customer, with a first note on their timeline when there is one. Returns the new id. */
    fun createCustomer(
        name: String,
        phone: String,
        email: String,
        address: String,
        documentsLanguage: String,
        firstNote: String,
        now: Instant = Instant.now()
    ): String {
        val id = UUID.randomUUID().toString().lowercase()
        val ts = BenchDate.now(now)
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertOrThrow("customer", null, ContentValues().apply {
                put("id", id)
                put("name", name.trim())
                put("phone", phone.trim())
                put("phoneDigits", Customer.digits(phone))
                put("email", email.trim())
                put("address", address.trim())
                put("documentsLanguage", documentsLanguage)
                put("isShop", 0)
                put("createdAt", ts)
                put("updatedAt", ts)
            })
            if (firstNote.isNotBlank()) addNote(NoteOwner.CUSTOMER, id, firstNote, now)
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Adds a part to the inventory. What is on the shelf opens its stock history, as
     * Library.save does on the Mac: a part's quantity is always the sum of its moves.
     */
    fun createPart(
        name: String,
        kind: PartKind,
        condition: PartCondition?,
        sku: String,
        barcode: String,
        vendor: String,
        location: String,
        costCents: Long?,
        priceCents: Long?,
        quantity: Int,
        lowStockThreshold: Int,
        notes: String,
        now: Instant = Instant.now()
    ): String {
        val id = UUID.randomUUID().toString().lowercase()
        val ts = BenchDate.now(now)
        val onShelf = quantity.coerceAtLeast(0)
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertOrThrow("part", null, ContentValues().apply {
                put("id", id)
                put("name", name.trim())
                put("sku", sku.trim())
                put("vendor", vendor.trim())
                put("url", "")
                put("costCents", costCents)
                put("priceCents", priceCents)
                put("quantity", onShelf)
                put("lowStockThreshold", lowStockThreshold.coerceAtLeast(0))
                put("kind", kind.rawValue)
                put("condition", condition?.rawValue)
                put("location", location.trim())
                put("notes", notes.trim())
                put("barcode", PartInput.barcode(barcode).orEmpty())
                put("createdAt", ts)
                put("updatedAt", ts)
            })
            if (onShelf > 0) {
                db.insertOrThrow("stockMove", null, ContentValues().apply {
                    put("id", UUID.randomUUID().toString().lowercase())
                    put("partId", id)
                    put("delta", onShelf)
                    put("quantityAfter", onShelf)
                    put("reason", "opening")
                    put("note", "")
                    put("createdAt", ts)
                    put("updatedAt", ts)
                })
            }
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    // MARK: - Ticket Numbering (Numbering.swift)

    private fun takeNextTicketNumber(db: SQLiteDatabase): Int? {
        val connected = metaValue(db, "syncServer") != null
        if (connected) {
            val blocks = ticketBlocks(db).toMutableList()
            val idx = blocks.indexOfFirst { it.second > it.first }
            if (idx < 0) return null
            val number = blocks[idx].first
            blocks[idx] = (number + 1) to blocks[idx].second
            saveTicketBlocks(db, blocks)
            return number
        }
        val current = metaValue(db, "nextTicketNumber")?.toIntOrNull() ?: 1
        setMetaInTx(db, "nextTicketNumber", (current + 1).toString())
        return current
    }

    private fun ticketBlocks(db: SQLiteDatabase): List<Pair<Int, Int>> {
        val raw = metaValue(db, "ticketBlocks") ?: return emptyList()
        return runCatching {
            Json.parseToJsonElement(raw).jsonArray.map { el ->
                val obj = el.jsonObject
                obj.getValue("next").jsonPrimitive.int to obj.getValue("end").jsonPrimitive.int
            }
        }.getOrDefault(emptyList())
    }

    private fun saveTicketBlocks(db: SQLiteDatabase, blocks: List<Pair<Int, Int>>) {
        val live = blocks.filter { it.second > it.first }
        val encoded = buildJsonArray {
            live.forEach { (next, end) ->
                add(buildJsonObject {
                    put("next", next)
                    put("end", end)
                })
            }
        }.toString()
        setMetaInTx(db, "ticketBlocks", encoded)
    }

    fun reservedTickets(): Int = ticketBlocks(readableDatabase).sumOf { (next, end) -> (end - next).coerceAtLeast(0) }

    fun addTicketBlock(first: Int, count: Int) {
        val db = writableDatabase
        val blocks = ticketBlocks(db) + (first to (first + count))
        saveTicketBlocks(db, blocks)
    }

    // MARK: - Sync Support (Sync.swift)

    fun libraryId(): String = metaValue(readableDatabase, "libraryId") ?: ""
    fun syncCursor(): Int = metaValue(readableDatabase, "syncCursor")?.toIntOrNull() ?: 0
    fun syncServer(): String? = metaValue(readableDatabase, "syncServer")
    fun syncedAtEpochSeconds(): Double? = metaValue(readableDatabase, "syncedAt")?.toDoubleOrNull()

    fun pendingSyncCount(): Int =
        readableDatabase.rawQuery("SELECT count(*) FROM syncQueue", null).use { cur ->
            if (cur.moveToFirst()) cur.getInt(0) else 0
        }

    fun setLocalMeta(key: String, value: String?) {
        val db = writableDatabase
        if (value == null) {
            db.delete("meta", "key = ?", arrayOf(key))
        } else {
            setMetaInTx(db, key, value)
        }
    }

    fun localNextNumbers(): List<Pair<String, Int>> {
        val db = readableDatabase
        return listOf(
            "ticket" to (metaValue(db, "nextTicketNumber")?.toIntOrNull() ?: 1),
            "invoice" to (metaValue(db, "nextInvoiceNumber")?.toIntOrNull() ?: 1),
            "credit" to (metaValue(db, "nextCreditNumber")?.toIntOrNull() ?: 1)
        )
    }

    fun queueEverything() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (table in SYNCED_TABLES) {
                db.execSQL("INSERT OR IGNORE INTO syncQueue (tbl, id) SELECT ?, id FROM $table", arrayOf(table))
            }
            db.execSQL("INSERT OR IGNORE INTO syncQueue (tbl, id) SELECT 'meta', key FROM meta WHERE key = 'business'")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun queuedChanges(limit: Int = 500): List<Pair<QueuedChange, SyncRow?>> {
        val db = readableDatabase
        val order = (listOf("meta") + SYNCED_TABLES)
            .mapIndexed { idx, t -> "WHEN '$t' THEN $idx" }
            .joinToString(" ")
        val queued = mutableListOf<QueuedChange>()
        db.rawQuery(
            "SELECT tbl, id, version FROM syncQueue ORDER BY CASE tbl $order ELSE 99 END, rowid LIMIT ?",
            arrayOf(limit.toString())
        ).use { cur ->
            while (cur.moveToNext()) {
                queued += QueuedChange(cur.getString(0), cur.getString(1), cur.getInt(2))
            }
        }
        return queued.map { it to exportRow(db, it.table, it.id) }
    }

    fun dequeue(changes: List<QueuedChange>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (c in changes) {
                db.delete("syncQueue", "tbl = ? AND id = ? AND version = ?", arrayOf(c.table, c.id, c.version.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun exportRow(db: SQLiteDatabase, table: String, id: String): SyncRow? {
        if (table == "meta") {
            if (id != "business") return null
            return db.rawQuery("SELECT value, updatedAt FROM meta WHERE key = ?", arrayOf(id)).use { cur ->
                if (!cur.moveToFirst()) return null
                SyncRow(
                    table = "meta",
                    id = id,
                    updatedAt = cur.getStringOrNull(1) ?: "1970-01-01 00:00:00.000",
                    deletedAt = null,
                    data = buildJsonObject { put("value", cur.getString(0)) }
                )
            }
        }
        if (table !in SYNCED_TABLES) return null
        val dataMap = linkedMapOf<String, JsonElement>()
        db.rawQuery("SELECT * FROM $table WHERE id = ?", arrayOf(id)).use { cur ->
            if (!cur.moveToFirst()) return null
            for (i in 0 until cur.columnCount) {
                val col = cur.getColumnName(i)
                dataMap[col] = when (cur.getType(i)) {
                    Cursor.FIELD_TYPE_NULL -> JsonNull
                    Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(cur.getLong(i))
                    Cursor.FIELD_TYPE_FLOAT -> JsonPrimitive(cur.getDouble(i))
                    Cursor.FIELD_TYPE_STRING -> JsonPrimitive(cur.getString(i))
                    Cursor.FIELD_TYPE_BLOB -> buildJsonObject {
                        put("\$blob", Base64.getEncoder().encodeToString(cur.getBlob(i)))
                    }
                    else -> JsonNull
                }
            }
        }
        if (table == "part") {
            val fits = buildJsonArray {
                db.rawQuery("SELECT category, brand, model FROM partFit WHERE partId = ? ORDER BY rowid", arrayOf(id)).use { cur ->
                    while (cur.moveToNext()) {
                        add(buildJsonObject {
                            put("brand", cur.getString(1))
                            put("category", cur.getString(0))
                            put("model", cur.getString(2))
                        })
                    }
                }
            }
            dataMap["_fits"] = JsonPrimitive(fits.toString())
        }
        if (table == "guide") {
            val links = buildJsonArray {
                db.rawQuery("SELECT category, brand, model, revision FROM guideLink WHERE guideId = ? ORDER BY rowid", arrayOf(id)).use { cur ->
                    while (cur.moveToNext()) {
                        add(buildJsonObject {
                            put("brand", cur.getString(1))
                            put("category", cur.getString(0))
                            put("model", cur.getString(2))
                            put("revision", cur.getString(3))
                        })
                    }
                }
            }
            dataMap["_links"] = JsonPrimitive(links.toString())
        }
        val updatedAt = dataMap["updatedAt"]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
            ?: "1970-01-01 00:00:00.000"
        val deletedAt = dataMap["deletedAt"]?.let { if (it is JsonNull) null else runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
        return SyncRow(table, id, updatedAt, deletedAt, JsonObject(dataMap))
    }

    fun apply(rows: List<SyncRow>): Int {
        val db = writableDatabase
        val colCache = mutableMapOf<String, List<String>>()
        var applied = 0
        db.beginTransaction()
        try {
            db.execSQL("PRAGMA defer_foreign_keys = ON")
            db.execSQL("UPDATE syncFlag SET applying = 1")
            for (row in rows) {
                if (row.table == "meta") {
                    if (row.id != "business") continue
                    val local = db.rawQuery("SELECT updatedAt FROM meta WHERE key = ?", arrayOf(row.id)).use {
                        if (it.moveToFirst()) it.getStringOrNull(0) else null
                    }
                    if (local != null && local >= row.updatedAt) continue
                    val value = row.data["value"]?.let { if (it is JsonNull) "" else it.jsonPrimitive.content } ?: ""
                    db.execSQL(
                        "INSERT INTO meta (key, value, updatedAt) VALUES (?, ?, ?) ON CONFLICT (key) DO UPDATE SET value = excluded.value, updatedAt = excluded.updatedAt",
                        arrayOf(row.id, value, row.updatedAt)
                    )
                    db.delete("syncQueue", "tbl = 'meta' AND id = ?", arrayOf(row.id))
                    applied++
                    continue
                }
                if (row.table !in SYNCED_TABLES) continue
                val local = db.rawQuery("SELECT updatedAt FROM ${row.table} WHERE id = ?", arrayOf(row.id)).use {
                    if (it.moveToFirst()) it.getStringOrNull(0) else null
                }
                if (local != null && local >= row.updatedAt) continue

                val knownCols = colCache.getOrPut(row.table) {
                    val cols = mutableListOf<String>()
                    db.rawQuery("PRAGMA table_info(${row.table})", null).use { c ->
                        while (c.moveToNext()) cols += c.getString(1)
                    }
                    cols
                }
                val names = knownCols.filter { row.data.containsKey(it) }
                if ("id" !in names) continue
                val args = names.map { jsonToSqlArg(row.data.getValue(it)) }.toTypedArray()
                val placeholders = names.joinToString(", ") { "?" }
                val updates = names.filter { it != "id" }.joinToString(", ") { "$it = excluded.$it" }
                db.execSQL(
                    "INSERT INTO ${row.table} (${names.joinToString(", ")}) VALUES ($placeholders) ON CONFLICT (id) DO UPDATE SET $updates",
                    args
                )
                applyExtras(db, row)
                db.delete("syncQueue", "tbl = ? AND id = ?", arrayOf(row.table, row.id))
                applied++
            }
            db.execSQL("UPDATE syncFlag SET applying = 0")
            db.setTransactionSuccessful()
        } finally {
            runCatching { db.execSQL("UPDATE syncFlag SET applying = 0") }
            db.endTransaction()
        }
        return applied
    }

    private fun applyExtras(db: SQLiteDatabase, row: SyncRow) {
        if (row.table == "part") {
            db.delete("partFit", "partId = ?", arrayOf(row.id))
            val text = row.data["_fits"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() } ?: return
            runCatching { Json.parseToJsonElement(text).jsonArray }.getOrNull()?.forEach { el ->
                val obj = el.jsonObject
                db.execSQL(
                    "INSERT OR IGNORE INTO partFit (partId, category, brand, model) VALUES (?, ?, ?, ?)",
                    arrayOf(
                        row.id,
                        obj["category"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        obj["brand"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        obj["model"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                )
            }
        } else if (row.table == "guide") {
            db.delete("guideLink", "guideId = ?", arrayOf(row.id))
            val text = row.data["_links"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() } ?: return
            runCatching { Json.parseToJsonElement(text).jsonArray }.getOrNull()?.forEach { el ->
                val obj = el.jsonObject
                db.execSQL(
                    "INSERT OR IGNORE INTO guideLink (guideId, category, brand, model, revision) VALUES (?, ?, ?, ?, ?)",
                    arrayOf(
                        row.id,
                        obj["category"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        obj["brand"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        obj["model"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        obj["revision"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                )
            }
        }
    }

    fun clearForJoin(libraryId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("PRAGMA defer_foreign_keys = ON")
            db.execSQL("UPDATE syncFlag SET applying = 1")
            for (table in listOf(
                "boardReading", "partFit", "guideLink", "stockMove", "restockLine", "restock",
                "partUse", "labourLine", "invoice", "note", "attachment", "guide", "part",
                "repair", "device", "customer", "syncQueue"
            )) {
                db.execSQL("DELETE FROM $table")
            }
            db.delete("meta", "key IN ('business', 'syncCursor', 'ticketBlocks')", null)
            setMetaInTx(db, "libraryId", libraryId)
            db.execSQL("UPDATE syncFlag SET applying = 0")
            db.setTransactionSuccessful()
        } finally {
            runCatching { db.execSQL("UPDATE syncFlag SET applying = 0") }
            db.endTransaction()
        }
    }

    fun fileFor(attachment: Attachment): File = File(filesDir, attachment.path)

    fun fileForAttachmentId(id: String): File? {
        readableDatabase.rawQuery("SELECT path FROM attachment WHERE id = ?", arrayOf(id)).use { cur ->
            if (!cur.moveToFirst()) return null
            return File(filesDir, cur.getString(0))
        }
    }

    fun attachmentsMissingFiles(): List<Attachment> {
        val list = mutableListOf<Attachment>()
        readableDatabase.rawQuery(
            "SELECT id, ownerType, ownerId, kind, path, originalName, contentType, size, caption, createdAt, updatedAt, deletedAt FROM attachment WHERE deletedAt IS NULL",
            null
        ).use { cur ->
            while (cur.moveToNext()) {
                val att = readAttachment(cur)
                if (!fileFor(att).exists()) list += att
            }
        }
        return list
    }

    fun storeFile(data: ByteArray, attachment: Attachment) {
        val target = fileFor(attachment)
        target.parentFile?.mkdirs()
        target.writeBytes(data)
    }

    // MARK: - Sample Seed (for throwaway test copy snapshots only)

    fun seedSampleData() {
        val now = Instant.now()
        val db = writableDatabase
        if (repairs("all").isNotEmpty()) return
        val c1 = UUID.randomUUID().toString().lowercase()
        val c2 = UUID.randomUUID().toString().lowercase()
        val c3 = UUID.randomUUID().toString().lowercase()
        val d1 = UUID.randomUUID().toString().lowercase()
        val d2 = UUID.randomUUID().toString().lowercase()
        val d3 = UUID.randomUUID().toString().lowercase()
        val r1 = UUID.randomUUID().toString().lowercase()
        val r2 = UUID.randomUUID().toString().lowercase()
        val r3 = UUID.randomUUID().toString().lowercase()
        val t1 = BenchDate.now(now.minus(3, ChronoUnit.DAYS))
        val t2 = BenchDate.now(now.minus(1, ChronoUnit.DAYS))
        val t3 = BenchDate.now(now.minus(7, ChronoUnit.DAYS))

        db.beginTransaction()
        try {
            db.execSQL("INSERT INTO customer (id, name, phone, phoneDigits, email, documentsLanguage, createdAt, updatedAt) VALUES (?, 'Émilie Tremblay', '514 555-0142', '5145550142', 'emilie@example.com', 'fr', ?, ?)", arrayOf(c1, t1, t1))
            db.execSQL("INSERT INTO customer (id, name, phone, phoneDigits, email, documentsLanguage, createdAt, updatedAt) VALUES (?, 'Marc-Antoine Gagnon', '438 555-0198', '4385550198', 'marc@example.com', 'fr', ?, ?)", arrayOf(c2, t2, t2))
            db.execSQL("INSERT INTO customer (id, name, phone, phoneDigits, email, documentsLanguage, createdAt, updatedAt) VALUES (?, 'Sophie Lavoie', '450 555-0117', '4505550117', 'sophie@example.com', 'fr', ?, ?)", arrayOf(c3, t3, t3))

            db.execSQL("INSERT INTO device (id, customerId, category, brand, model, revision, serial, colour, condition, passcode, createdAt, updatedAt) VALUES (?, ?, 'handheld', 'Nintendo', 'Switch', 'OLED Model', 'XTW100482910', 'White', 'Light scratches on back', '2580', ?, ?)", arrayOf(d1, c1, t1, t1))
            db.execSQL("INSERT INTO device (id, customerId, category, brand, model, revision, serial, colour, condition, passcode, createdAt, updatedAt) VALUES (?, ?, 'console', 'Sony', 'PlayStation 5', 'CFI-1215A', 'F3310184920', 'White', 'Clean', '', ?, ?)", arrayOf(d2, c2, t2, t2))
            db.execSQL("INSERT INTO device (id, customerId, category, brand, model, revision, serial, colour, condition, passcode, createdAt, updatedAt) VALUES (?, ?, 'computer', 'Apple', 'MacBook Pro 14', 'A2442', 'C02G4192Q05D', 'Space Gray', 'Small dent on lid', '491208', ?, ?)", arrayOf(d3, c3, t3, t3))

            db.execSQL("INSERT INTO repair (id, deviceId, ticketNumber, status, complaint, diagnosis, receivedAt, promisedAt, createdAt, updatedAt) VALUES (?, ?, 42, 'inProgress', 'Will not charge, USB-C port loose.', 'Bent pins on USB-C port, M92T36 shorted on pin 5.', ?, ?, ?, ?)", arrayOf(r1, d1, t1, BenchDate.now(now.plus(1, ChronoUnit.DAYS)), t1, t2))
            db.execSQL("INSERT INTO repair (id, deviceId, ticketNumber, status, complaint, diagnosis, receivedAt, promisedAt, createdAt, updatedAt) VALUES (?, ?, 43, 'waitingOnParts', 'No HDMI output after fall.', 'HDMI retimer IC cracked, port legs lifted.', ?, ?, ?, ?)", arrayOf(r2, d2, t2, BenchDate.now(now.minus(1, ChronoUnit.DAYS)), t2, t2))
            db.execSQL("INSERT INTO repair (id, deviceId, ticketNumber, status, complaint, diagnosis, receivedAt, completedAt, createdAt, updatedAt) VALUES (?, ?, 41, 'ready', 'Trackpad does not click, battery swollen.', 'Replaced battery and cleaned trackpad flex.', ?, ?, ?, ?)", arrayOf(r3, d3, t3, t2, t3, t2))

            db.execSQL("INSERT INTO note (id, ownerType, ownerId, kind, text, createdAt, updatedAt) VALUES (?, 'repair', ?, 'text', 'Removed old USB-C port cleanly, pads intact. Installing new port and testing draw.', ?, ?)", arrayOf(UUID.randomUUID().toString().lowercase(), r1, t2, t2))
            db.execSQL("INSERT INTO note (id, ownerType, ownerId, kind, text, createdAt, updatedAt) VALUES (?, 'repair', ?, 'status', 'inProgress', ?, ?)", arrayOf(UUID.randomUUID().toString().lowercase(), r1, t1, t1))

            val p1 = UUID.randomUUID().toString().lowercase()
            val p2 = UUID.randomUUID().toString().lowercase()
            val p3 = UUID.randomUUID().toString().lowercase()
            db.execSQL("INSERT INTO part (id, name, sku, vendor, costCents, priceCents, quantity, lowStockThreshold, location, createdAt, updatedAt) VALUES (?, 'Nintendo Switch USB-C Port', 'NSW-USBC-01', 'Injured Gadgets', 350, 1500, 12, 4, 'Drawer A2', ?, ?)", arrayOf(p1, t3, t3))
            db.execSQL("INSERT INTO part (id, name, sku, vendor, costCents, priceCents, quantity, lowStockThreshold, location, createdAt, updatedAt) VALUES (?, 'M92T36 Charging IC', 'IC-M92T36', 'MobileSentrix', 590, 2200, 2, 5, 'Bin B4', ?, ?)", arrayOf(p2, t3, t3))
            db.execSQL("INSERT INTO part (id, name, sku, vendor, costCents, priceCents, quantity, lowStockThreshold, location, createdAt, updatedAt) VALUES (?, 'PS5 HDMI 2.1 Port', 'PS5-HDMI-21', 'Injured Gadgets', 420, 1800, 1, 3, 'Drawer A4', ?, ?)", arrayOf(p3, t3, t3))

            db.execSQL("INSERT INTO partUse (id, repairId, partId, name, vendor, quantity, status, costCents, priceCents, createdAt, updatedAt) VALUES (?, ?, ?, 'Nintendo Switch USB-C Port', 'Injured Gadgets', 1, 'installed', 350, 1500, ?, ?)", arrayOf(UUID.randomUUID().toString().lowercase(), r1, p1, t2, t2))
            db.execSQL("INSERT INTO partUse (id, repairId, partId, name, vendor, quantity, status, costCents, priceCents, createdAt, updatedAt) VALUES (?, ?, ?, 'M92T36 Charging IC', 'MobileSentrix', 1, 'needed', 590, 2200, ?, ?)", arrayOf(UUID.randomUUID().toString().lowercase(), r1, p2, t2, t2))

            setMetaInTx(db, "nextTicketNumber", "44")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // MARK: - Helpers

    private fun metaValue(db: SQLiteDatabase, key: String): String? =
        db.rawQuery("SELECT value FROM meta WHERE key = ?", arrayOf(key)).use { cur ->
            if (cur.moveToFirst()) cur.getString(0) else null
        }

    private fun setMetaInTx(db: SQLiteDatabase, key: String, value: String) {
        db.execSQL(
            "INSERT INTO meta (key, value) VALUES (?, ?) ON CONFLICT (key) DO UPDATE SET value = excluded.value",
            arrayOf(key, value)
        )
    }

    private fun jsonToSqlArg(el: JsonElement): Any? = when {
        el is JsonNull -> null
        el is JsonObject && el.containsKey("\$blob") ->
            Base64.getDecoder().decode(el.getValue("\$blob").jsonPrimitive.content)
        el is JsonPrimitive && el.isString -> el.content
        el is JsonPrimitive -> {
            el.longOrNull ?: el.doubleOrNull ?: el.booleanOrNull?.let { if (it) 1L else 0L } ?: el.content
        }
        else -> el.toString()
    }

    private fun readRepairRow(cur: Cursor): RepairRow {
        val repair = Repair(
            id = cur.getString(0),
            deviceId = cur.getString(1),
            ticketNumber = cur.getInt(2),
            status = RepairStatus.fromRaw(cur.getString(3)),
            complaint = cur.getString(4),
            diagnosis = cur.getString(5),
            receivedAt = cur.getString(6),
            promisedAt = cur.getStringOrNull(7),
            completedAt = cur.getStringOrNull(8),
            pickedUpAt = cur.getStringOrNull(9),
            discountCents = cur.getLong(10),
            approvalRule = cur.getString(11),
            approvalLimitCents = cur.getLongOrNull(12),
            warrantyOfId = cur.getStringOrNull(13),
            createdAt = cur.getString(14),
            updatedAt = cur.getString(15),
            deletedAt = cur.getStringOrNull(16)
        )
        val device = Device(
            id = cur.getString(17),
            customerId = cur.getString(18),
            category = DeviceCategory.fromRaw(cur.getString(19)),
            brand = cur.getString(20),
            model = cur.getString(21),
            revision = cur.getString(22),
            serial = cur.getString(23),
            colour = cur.getString(24),
            condition = cur.getString(25),
            passcode = cur.getString(26),
            passcodeIsPattern = cur.getInt(27) != 0,
            createdAt = cur.getString(28),
            updatedAt = cur.getString(29),
            deletedAt = cur.getStringOrNull(30)
        )
        val customer = Customer(
            id = cur.getString(31),
            name = cur.getString(32),
            phone = cur.getString(33),
            phoneDigits = cur.getString(34),
            email = cur.getString(35),
            address = cur.getString(36),
            documentsLanguage = cur.getString(37),
            isShop = cur.getInt(38) != 0,
            createdAt = cur.getString(39),
            updatedAt = cur.getString(40),
            deletedAt = cur.getStringOrNull(41)
        )
        return RepairRow(
            repair = repair,
            device = device,
            customer = customer,
            photoCount = cur.getInt(42),
            warrantyOfTicket = cur.getIntOrNull(43)
        )
    }

    private fun readAttachment(cur: Cursor): Attachment = Attachment(
        id = cur.getString(0),
        ownerType = NoteOwner.fromRaw(cur.getString(1)),
        ownerId = cur.getString(2),
        kind = AttachmentKind.fromRaw(cur.getString(3)),
        path = cur.getString(4),
        originalName = cur.getString(5),
        contentType = cur.getString(6),
        size = cur.getLong(7),
        caption = cur.getString(8),
        createdAt = cur.getString(9),
        updatedAt = cur.getString(10),
        deletedAt = cur.getStringOrNull(11)
    )

    private fun Cursor.getStringOrNull(col: Int): String? = if (isNull(col)) null else getString(col)
    private fun Cursor.getIntOrNull(col: Int): Int? = if (isNull(col)) null else getInt(col)
    private fun Cursor.getLongOrNull(col: Int): Long? = if (isNull(col)) null else getLong(col)

    companion object {
        const val SCHEMA_VERSION = 1
        const val TICKET_RESERVE = 10
        const val TICKET_BLOCK_SIZE = 20

        val SYNCED_TABLES = listOf(
            "customer", "device", "repair", "note", "attachment", "labourLine", "invoice",
            "part", "partUse", "guide", "restock", "restockLine", "stockMove", "boardReading"
        )
    }
}
