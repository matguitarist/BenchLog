package io.github.matguitarist.benchlog.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class RepairStatus(val rawValue: String) {
    INTAKE("intake"),
    DIAGNOSING("diagnosing"),
    AWAITING_APPROVAL("awaitingApproval"),
    WAITING_ON_PARTS("waitingOnParts"),
    IN_PROGRESS("inProgress"),
    READY("ready"),
    PICKED_UP("pickedUp"),
    CANCELLED("cancelled");

    val isClosed: Boolean
        get() = this == PICKED_UP || this == CANCELLED

    companion object {
        fun fromRaw(raw: String?): RepairStatus =
            entries.firstOrNull { it.rawValue == raw } ?: INTAKE
    }
}

enum class DeviceCategory(val rawValue: String) {
    COMPUTER("computer"),
    PHONE("phone"),
    TABLET("tablet"),
    CONSOLE("console"),
    HANDHELD("handheld"),
    OTHER("other");

    companion object {
        fun fromRaw(raw: String?): DeviceCategory =
            entries.firstOrNull { it.rawValue == raw } ?: OTHER
    }
}

enum class AttachmentKind(val rawValue: String) {
    INTAKE("intake"),
    PROGRESS("progress"),
    FINAL("final"),
    DOCUMENT("document");

    companion object {
        fun fromRaw(raw: String?): AttachmentKind =
            entries.firstOrNull { it.rawValue == raw } ?: DOCUMENT
    }
}

enum class NoteOwner(val rawValue: String) {
    CUSTOMER("customer"),
    DEVICE("device"),
    REPAIR("repair"),
    GUIDE("guide");

    companion object {
        fun fromRaw(raw: String?): NoteOwner =
            entries.firstOrNull { it.rawValue == raw } ?: REPAIR
    }
}

enum class NoteKind(val rawValue: String) {
    TEXT("text"),
    STATUS("status"),
    ESTIMATE("estimate");

    companion object {
        fun fromRaw(raw: String?): NoteKind =
            entries.firstOrNull { it.rawValue == raw } ?: TEXT
    }
}

enum class PartUseStatus(val rawValue: String) {
    NEEDED("needed"),
    ORDERED("ordered"),
    RECEIVED("received"),
    INSTALLED("installed");

    companion object {
        fun fromRaw(raw: String?): PartUseStatus =
            entries.firstOrNull { it.rawValue == raw } ?: NEEDED
    }
}

/** What a part is, for the inventory (PartKind in Part.swift). */
enum class PartKind(val rawValue: String) {
    PART("part"),
    ACCESSORY("accessory"),
    CABLE("cable"),
    CONTROLLER("controller"),
    GAME("game"),
    SUPPLY("supply")
}

/** The state a part is sold in (PartCondition in Part.swift). */
enum class PartCondition(val rawValue: String) {
    NEW("new"),
    USED("used"),
    REFURBISHED("refurbished")
}

data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val phoneDigits: String = digits(phone),
    val email: String = "",
    val address: String = "",
    val documentsLanguage: String = "fr",
    val isShop: Boolean = false,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
) {
    companion object {
        fun digits(text: String): String =
            text.filter { it in '0'..'9' }
    }
}

data class Device(
    val id: String,
    val customerId: String,
    val category: DeviceCategory,
    val brand: String,
    val model: String,
    val revision: String = "",
    val serial: String = "",
    val colour: String = "",
    val condition: String = "",
    val passcode: String = "",
    val passcodeIsPattern: Boolean = false,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
) {
    val title: String
        get() = listOf(brand, model, revision).filter { it.isNotBlank() }.joinToString(" ")
}

data class Repair(
    val id: String,
    val deviceId: String,
    val ticketNumber: Int,
    val status: RepairStatus,
    val complaint: String,
    val diagnosis: String = "",
    val receivedAt: String,
    val promisedAt: String? = null,
    val completedAt: String? = null,
    val pickedUpAt: String? = null,
    val discountCents: Long = 0,
    val approvalRule: String = "go",
    val approvalLimitCents: Long? = null,
    val warrantyOfId: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
) {
    val ticketLabel: String
        get() = "#%04d".format(ticketNumber)

    fun benchDays(now: Instant = Instant.now()): Int {
        val start = BenchDate.parse(receivedAt)?.atZone(ZoneOffset.UTC)?.toLocalDate() ?: return 0
        val endInstant = pickedUpAt?.let { BenchDate.parse(it) } ?: now
        val end = endInstant.atZone(ZoneOffset.UTC).toLocalDate()
        return ChronoUnit.DAYS.between(start, end).toInt().coerceAtLeast(0)
    }

    fun isOverdue(now: Instant = Instant.now()): Boolean {
        if (status.isClosed || status == RepairStatus.READY) return false
        val promised = promisedAt?.let { BenchDate.parse(it) } ?: return false
        val promisedDay = promised.atZone(ZoneOffset.UTC).toLocalDate()
        val today = now.atZone(ZoneOffset.UTC).toLocalDate()
        return promisedDay.isBefore(today)
    }
}

data class RepairRow(
    val repair: Repair,
    val device: Device,
    val customer: Customer,
    val photoCount: Int = 0,
    val warrantyOfTicket: Int? = null
)

data class Note(
    val id: String,
    val ownerType: NoteOwner,
    val ownerId: String,
    val kind: NoteKind,
    val text: String,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
)

data class Attachment(
    val id: String,
    val ownerType: NoteOwner,
    val ownerId: String,
    val kind: AttachmentKind,
    val path: String,
    val originalName: String,
    val contentType: String,
    val size: Long,
    val caption: String = "",
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
) {
    val isImage: Boolean
        get() {
            val ct = contentType.lowercase()
            if (ct.startsWith("image/") || ct == "public.jpeg" || ct == "public.png" ||
                ct == "public.heic" || ct == "public.heif" || ct == "org.webmproject.webp"
            ) return true
            val ext = originalName.substringAfterLast('.', "").lowercase()
            return ext in setOf("jpg", "jpeg", "png", "heic", "heif", "webp")
        }
}

data class Part(
    val id: String,
    val name: String,
    val sku: String = "",
    val vendor: String = "",
    val costCents: Long? = null,
    val priceCents: Long? = null,
    val quantity: Int = 0,
    val lowStockThreshold: Int = 0,
    val kind: String = "part",
    val condition: String? = null,
    val location: String = "",
    val notes: String = "",
    val barcode: String = "",
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null
) {
    val isLowStock: Boolean
        get() = lowStockThreshold > 0 && quantity <= lowStockThreshold
}

data class PartUse(
    val id: String,
    val repairId: String,
    val partId: String?,
    val name: String,
    val vendor: String = "",
    val quantity: Int = 1,
    val status: PartUseStatus,
    val costCents: Long? = null,
    val priceCents: Long? = null
)

data class CustomerSummary(
    val customer: Customer,
    val deviceCount: Int,
    val openRepairCount: Int
)

data class RepairDetail(
    val row: RepairRow,
    val notes: List<Note>,
    val attachments: List<Attachment>,
    val parts: List<PartUse>
)

data class SearchHit(
    val kind: String,
    val targetId: String,
    val title: String,
    val subtitle: String,
    val repairId: String? = null,
    val customerId: String? = null
)

data class SyncReport(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val uploaded: Int = 0,
    val downloaded: Int = 0
)

object BenchDate {
    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZoneOffset.UTC)

    private val shortFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC)

    fun now(instant: Instant = Instant.now()): String = formatter.format(instant)

    fun parse(text: String?): Instant? {
        if (text.isNullOrBlank()) return null
        return runCatching { Instant.from(formatter.parse(text)) }
            .recoverCatching { Instant.parse(text) }
            .recoverCatching { LocalDate.parse(text.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant() }
            .getOrNull()
    }

    fun formatShort(text: String?): String {
        val instant = parse(text) ?: return text.orEmpty()
        return shortFormatter.withZone(java.time.ZoneId.systemDefault()).format(instant)
    }
}
