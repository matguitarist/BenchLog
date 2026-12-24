package io.github.matguitarist.benchlog.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import io.github.matguitarist.androidlib.store.SecretException
import io.github.matguitarist.androidlib.store.SecretStore
import io.github.matguitarist.benchlog.model.*
import io.github.matguitarist.benchlog.sync.HttpSyncTransport
import io.github.matguitarist.benchlog.sync.LibraryKey
import io.github.matguitarist.benchlog.sync.SyncEngine
import io.github.matguitarist.benchlog.sync.SyncException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UiState(
    val repairs: List<RepairRow> = emptyList(),
    val repairFilter: String = "open",
    val customers: List<CustomerSummary> = emptyList(),
    val parts: List<Part> = emptyList(),
    val businessCountry: String = "CA",
    val accentId: String = "teal",
    val serverUrl: String = "",
    val token: String = "",
    val recoveryCode: String = "",
    val isConnected: Boolean = false,
    val isSyncing: Boolean = false,
    val pendingSyncCount: Int = 0,
    val reservedTickets: Int = 0,
    val lastSyncedEpoch: Double? = null,
    val lastSyncReport: SyncReport? = null,
    val pendingReplaceRows: Int? = null,
    val errorMessage: String? = null
)

class BenchStore(
    private val context: Context,
    dbName: String = "benchlog.sqlite",
    seedSample: Boolean = false
) {
    val db: BenchDatabase = BenchDatabase(
        context = context.applicationContext,
        dbName = dbName,
        filesDir = File(context.applicationContext.filesDir, if (dbName == "benchlog.sqlite") "Files" else "Files_$dbName")
    )
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(
            if (dbName == "benchlog.sqlite") "benchlog_prefs" else "benchlog_prefs_$dbName",
            Context.MODE_PRIVATE
        )
    private val secrets = SyncSecrets(
        plain = prefs,
        secrets = SecretStore(context, if (dbName == "benchlog.sqlite") "benchlog_secrets" else "benchlog_secrets_$dbName")
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** There is a Library Key that this phone can't open: never to be replaced by a new one without being told. */
    @Volatile
    private var isLibraryKeyUnreadable = false

    private val _state = MutableStateFlow(
        UiState(
            accentId = prefs.getString("accent", "teal") ?: "teal",
            serverUrl = prefs.getString("server_url", "") ?: ""
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** The token and the Library Key, on their way from the Keystore. Connecting and syncing wait for them. */
    private val secretsLoading = scope.launch {
        val saved = withContext(Dispatchers.IO) { secrets.load() }
        isLibraryKeyUnreadable = saved.recoveryCode == null
        _state.update {
            it.copy(
                token = saved.token.orEmpty(),
                recoveryCode = saved.recoveryCode.orEmpty(),
                errorMessage = if (saved.token == null || saved.recoveryCode == null) "secrets_unreadable" else it.errorMessage
            )
        }
    }

    init {
        if (seedSample) {
            db.seedSampleData()
        }
        refresh()
    }

    fun refresh() {
        val filter = _state.value.repairFilter
        scope.launch {
            val snap = withContext(Dispatchers.IO) {
                SnapshotData(
                    repairs = db.repairs(filter),
                    customers = db.customers(),
                    parts = db.parts(),
                    country = db.businessCountry(),
                    connected = db.syncServer() != null,
                    pending = db.pendingSyncCount(),
                    reserved = db.reservedTickets(),
                    syncedAt = db.syncedAtEpochSeconds()
                )
            }
            _state.update {
                it.copy(
                    repairs = snap.repairs,
                    customers = snap.customers,
                    parts = snap.parts,
                    businessCountry = snap.country,
                    isConnected = snap.connected,
                    pendingSyncCount = snap.pending,
                    reservedTickets = snap.reserved,
                    lastSyncedEpoch = snap.syncedAt
                )
            }
        }
    }

    fun setRepairFilter(filter: String) {
        _state.update { it.copy(repairFilter = filter) }
        refresh()
    }

    fun setAccent(accentId: String) {
        prefs.edit().putString("accent", accentId).apply()
        _state.update { it.copy(accentId = accentId) }
    }

    suspend fun loadRepairDetail(repairId: String): RepairDetail? = withContext(Dispatchers.IO) {
        db.repairDetail(repairId)
    }

    suspend fun loadCustomerDevices(customerId: String): List<Device> = withContext(Dispatchers.IO) {
        db.devicesForCustomer(customerId)
    }

    suspend fun loadCustomerRepairs(customerId: String): List<RepairRow> = withContext(Dispatchers.IO) {
        db.repairsForCustomer(customerId)
    }

    suspend fun search(query: String): List<SearchHit> = withContext(Dispatchers.IO) {
        db.search(query)
    }

    fun updateRepairStatus(repairId: String, status: RepairStatus, onDone: () -> Unit = {}) {
        scope.launch {
            withContext(Dispatchers.IO) { db.updateRepairStatus(repairId, status) }
            refresh()
            onDone()
            triggerBackgroundSyncIfConnected()
        }
    }

    fun updateDiagnosis(repairId: String, diagnosis: String, onDone: () -> Unit = {}) {
        scope.launch {
            withContext(Dispatchers.IO) { db.updateDiagnosis(repairId, diagnosis) }
            refresh()
            onDone()
            triggerBackgroundSyncIfConnected()
        }
    }

    fun addNote(repairId: String, text: String, onDone: () -> Unit = {}) {
        if (text.isBlank()) return
        scope.launch {
            withContext(Dispatchers.IO) { db.addNote(NoteOwner.REPAIR, repairId, text) }
            refresh()
            onDone()
            triggerBackgroundSyncIfConnected()
        }
    }

    fun addPhotoFromUri(repairId: String, uri: Uri, originalName: String, onDone: (Boolean) -> Unit = {}) {
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                val bytes = PhotoProcessor.processUri(context, uri) ?: return@withContext false
                db.addPhoto(NoteOwner.REPAIR, repairId, bytes, originalName)
                true
            }
            refresh()
            onDone(added)
            if (added) triggerBackgroundSyncIfConnected()
        }
    }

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
        onResult: (String?) -> Unit
    ) {
        scope.launch {
            val id = withContext(Dispatchers.IO) {
                db.createRepair(
                    existingCustomerId = existingCustomerId,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    customerEmail = customerEmail,
                    existingDeviceId = existingDeviceId,
                    category = category,
                    brand = brand,
                    model = model,
                    revision = revision,
                    serial = serial,
                    colour = colour,
                    passcode = passcode,
                    complaint = complaint
                )
            }
            refresh()
            onResult(id)
            if (id != null) triggerBackgroundSyncIfConnected()
        }
    }

    suspend fun defaultDocumentsLanguage(): String = withContext(Dispatchers.IO) {
        db.defaultDocumentsLanguage()
    }

    fun createCustomer(
        name: String,
        phone: String,
        email: String,
        address: String,
        documentsLanguage: String,
        firstNote: String,
        onCreated: (String) -> Unit
    ) {
        scope.launch {
            val id = withContext(Dispatchers.IO) {
                db.createCustomer(name, phone, email, address, documentsLanguage, firstNote)
            }
            refresh()
            onCreated(id)
            triggerBackgroundSyncIfConnected()
        }
    }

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
        onCreated: (String) -> Unit
    ) {
        scope.launch {
            val id = withContext(Dispatchers.IO) {
                db.createPart(
                    name = name,
                    kind = kind,
                    condition = condition,
                    sku = sku,
                    barcode = barcode,
                    vendor = vendor,
                    location = location,
                    costCents = costCents,
                    priceCents = priceCents,
                    quantity = quantity,
                    lowStockThreshold = lowStockThreshold,
                    notes = notes
                )
            }
            refresh()
            onCreated(id)
            triggerBackgroundSyncIfConnected()
        }
    }

    fun connect(url: String, token: String, recoveryCode: String, join: Boolean = false) {
        scope.launch {
            secretsLoading.join()
            startConnecting(url, token, recoveryCode, join)
        }
    }

    private fun startConnecting(url: String, token: String, recoveryCode: String, join: Boolean) {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanToken = token.trim()
        val cleanCode = recoveryCode.trim()
        if (cleanCode.isEmpty() && isLibraryKeyUnreadable) {
            _state.update { it.copy(errorMessage = "secrets_unreadable") }
            return
        }
        val key = if (cleanCode.isEmpty()) LibraryKey.generate() else LibraryKey.fromRecoveryCode(cleanCode)
        if (key == null) {
            _state.update { it.copy(errorMessage = "invalid_key") }
            return
        }
        prefs.edit().putString("server_url", cleanUrl).apply()
        _state.update {
            it.copy(
                serverUrl = cleanUrl,
                token = cleanToken,
                recoveryCode = key.recoveryCode,
                isSyncing = true,
                errorMessage = null,
                pendingReplaceRows = null
            )
        }
        scope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    // Before anything is sealed with this key: the server would keep what no one can open.
                    secrets.save(cleanToken, key.recoveryCode)
                    isLibraryKeyUnreadable = false
                    val engine = SyncEngine(db, HttpSyncTransport(cleanUrl, cleanToken), key)
                    val rep = engine.connect(join = join)
                    db.setLocalMeta("syncServer", cleanUrl)
                    rep
                }
                _state.update { it.copy(isSyncing = false, lastSyncReport = report, errorMessage = null) }
                refresh()
            } catch (_: SecretException) {
                _state.update { it.copy(isSyncing = false, errorMessage = "secrets_unsaved") }
            } catch (e: SyncException.OtherLibrary) {
                _state.update { it.copy(isSyncing = false, pendingReplaceRows = e.rows) }
            } catch (e: SyncException.Unauthorized) {
                _state.update { it.copy(isSyncing = false, errorMessage = "unauthorized") }
            } catch (e: SyncException.WrongKey) {
                _state.update { it.copy(isSyncing = false, errorMessage = "wrong_key") }
            } catch (e: Exception) {
                _state.update { it.copy(isSyncing = false, errorMessage = e.message ?: "sync_failed") }
            }
        }
    }

    fun dismissReplacePrompt() {
        _state.update { it.copy(pendingReplaceRows = null) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun disconnect() {
        scope.launch {
            withContext(Dispatchers.IO) {
                db.setLocalMeta("syncServer", null)
                db.setLocalMeta("syncedAt", null)
            }
            _state.update { it.copy(isConnected = false, lastSyncReport = null, errorMessage = null) }
            refresh()
        }
    }

    fun syncNow() {
        scope.launch {
            secretsLoading.join()
            startSyncing()
        }
    }

    private fun startSyncing() {
        val st = _state.value
        if (st.isSyncing || !st.isConnected || st.serverUrl.isBlank() || st.token.isBlank()) return
        val key = LibraryKey.fromRecoveryCode(st.recoveryCode) ?: return
        _state.update { it.copy(isSyncing = true, errorMessage = null) }
        scope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    val engine = SyncEngine(db, HttpSyncTransport(st.serverUrl, st.token), key)
                    engine.sync()
                }
                _state.update { it.copy(isSyncing = false, lastSyncReport = report) }
                refresh()
            } catch (e: SyncException.Unauthorized) {
                _state.update { it.copy(isSyncing = false, errorMessage = "unauthorized") }
            } catch (e: SyncException.WrongKey) {
                _state.update { it.copy(isSyncing = false, errorMessage = "wrong_key") }
            } catch (e: Exception) {
                _state.update { it.copy(isSyncing = false, errorMessage = e.message ?: "sync_failed") }
            }
        }
    }

    private fun triggerBackgroundSyncIfConnected() {
        if (_state.value.isConnected && !_state.value.isSyncing) {
            syncNow()
        }
    }

    private data class SnapshotData(
        val repairs: List<RepairRow>,
        val customers: List<CustomerSummary>,
        val parts: List<Part>,
        val country: String,
        val connected: Boolean,
        val pending: Int,
        val reserved: Int,
        val syncedAt: Double?
    )
}
