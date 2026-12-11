package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.auth.GoogleAuthManager
import com.example.data.local.PreferencesManager
import com.example.data.local.RemoteBackendType
import com.example.data.local.RokadDatabase
import com.example.data.local.entity.SyncEventDto
import com.example.data.local.entity.toDto
import com.example.domain.repository.AccountingRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class PocketBaseListResponse(
    val items: List<SyncEventDto> = emptyList()
)

enum class SyncBadgeStatus {
    SYNCED,
    SYNCING,
    OFFLINE,
    NEEDS_SIGN_IN,
    NEEDS_DRIVE_CONSENT,
    ERROR
}

data class SyncStatusSnapshot(
    val status: SyncBadgeStatus = SyncBadgeStatus.NEEDS_SIGN_IN,
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val lastSyncMessage: String = "",
    val activeProvider: RemoteBackendType = RemoteBackendType.GOOGLE_DRIVE
)

data class SyncRunResult(
    val pushedCount: Int,
    val pulledCount: Int,
    val message: String
)

/**
 * Continuous Automatic Background Sync Orchestrator:
 * 1. Observes Room `sync_outbox` via Kotlin Flow with 1500ms debounce for instant push on Dispatchers.IO.
 * 2. Registers ConnectivityManager.NetworkCallback to trigger immediate pull+push on network reconnect.
 * 3. Exposes lifecycle hooks (`onAppForegrounded` / `onAppBackgrounded`) for `ON_RESUME` sync & Realtime sockets.
 * 4. Schedules constraint-based WorkManager PeriodicWorkRequest + catch-up OneTimeWorkRequest (`NetworkType.CONNECTED`).
 */
@OptIn(FlowPreview::class)
@Singleton
class RemoteSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: RokadDatabase,
    private val prefs: PreferencesManager,
    private val authManager: GoogleAuthManager,
    private val driveSyncProvider: GoogleDriveSyncProvider,
    private val realtimeCloudSyncClient: RealtimeCloudSyncClient,
    private val repository: AccountingRepository,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncMessage = MutableStateFlow("")
    private val _needsDriveConsent = MutableStateFlow(false)
    private val _hasLastError = MutableStateFlow(false)

    val isSyncingFlow: StateFlow<Boolean> = _isSyncing

    val syncStatusFlow: StateFlow<SyncStatusSnapshot> = combine(
        _isOnline,
        _isSyncing,
        db.syncEventDao().observePendingSyncCount(),
        prefs.settingsFlow,
        authManager.sessionFlow
    ) { online, syncing, pending, settings, session ->
        val provider = settings.remoteBackendType
        val status = when {
            syncing -> SyncBadgeStatus.SYNCING
            !online -> SyncBadgeStatus.OFFLINE
            provider == RemoteBackendType.GOOGLE_DRIVE && !session.isSignedIn -> SyncBadgeStatus.NEEDS_SIGN_IN
            provider == RemoteBackendType.GOOGLE_DRIVE && _needsDriveConsent.value && !session.driveAuthorized ->
                SyncBadgeStatus.NEEDS_DRIVE_CONSENT
            _hasLastError.value && pending > 0 -> SyncBadgeStatus.ERROR
            pending > 0 -> SyncBadgeStatus.OFFLINE
            else -> SyncBadgeStatus.SYNCED
        }
        SyncStatusSnapshot(
            status = status,
            isOnline = online,
            isSyncing = syncing,
            pendingCount = pending,
            lastSyncedAt = settings.lastSyncedAt,
            lastSyncMessage = _lastSyncMessage.value,
            activeProvider = provider
        )
    }.stateIn(scope, SharingStarted.Eagerly, SyncStatusSnapshot())

    @Volatile
    private var monitorsStarted = false

    /**
     * Starts continuous outbox Flow observation (1500ms debounce), ConnectivityManager reconnect
     * callback, and periodic WorkManager background sync guarantee.
     */
    fun startContinuousSyncMonitors() {
        if (monitorsStarted) return
        monitorsStarted = true

        // 1. Immediate Foreground Outbox Push/Pull with 1500ms debounce on Dispatchers.IO
        scope.launch {
            db.syncEventDao().observePendingSyncCount()
                .distinctUntilChanged()
                .debounce(1500L)
                .collect { pending ->
                    if (pending > 0) {
                        if (_isOnline.value) {
                            triggerSilentAutoSync()
                        } else {
                            enqueueOfflineCatchUpWork()
                        }
                    }
                }
        }

        // 2. ConnectivityManager.NetworkCallback — auto pull+push the moment network reconnects
        registerNetworkReconnectCallback()

        // 3. Ensure Periodic WorkManager guarantee is scheduled
        scope.launch {
            val settings = prefs.settingsFlow.first()
            scheduleBackgroundSync(settings.backgroundSyncEnabled && settings.remoteBackendType != RemoteBackendType.NONE)
        }
    }

    /** Called on Activity `ON_RESUME`: immediate pull+push + start foreground realtime listener if enabled */
    fun onAppForegrounded() {
        startContinuousSyncMonitors()
        scope.launch {
            _isOnline.value = checkCurrentlyOnline()
            val settings = prefs.settingsFlow.first()
            val session = authManager.currentSession()
            if (_isOnline.value) {
                triggerSilentAutoSync()
                if (settings.remoteBackendType == RemoteBackendType.SUPABASE ||
                    settings.remoteBackendType == RemoteBackendType.POCKETBASE
                ) {
                    realtimeCloudSyncClient.startForegroundSubscription(
                        settings = settings,
                        googleIdToken = session.idToken,
                        onRemoteChangeDetected = {
                            scope.launch { triggerSilentAutoSync() }
                        }
                    )
                }
            }
        }
    }

    /** Called on Activity `ON_STOP`: pause foreground realtime socket to conserve battery */
    fun onAppBackgrounded() {
        realtimeCloudSyncClient.stop()
    }

    private fun triggerSilentAutoSync() {
        scope.launch {
            val settings = prefs.settingsFlow.first()
            if (settings.remoteBackendType == RemoteBackendType.NONE) return@launch
            if (settings.remoteBackendType == RemoteBackendType.GOOGLE_DRIVE && !authManager.currentSession().isSignedIn) {
                return@launch
            }
            if ((settings.remoteBackendType == RemoteBackendType.SUPABASE ||
                    settings.remoteBackendType == RemoteBackendType.POCKETBASE) &&
                settings.remoteBaseUrl.isBlank()
            ) {
                return@launch
            }
            val result = syncNow()
            if (result.isFailure) {
                enqueueOfflineCatchUpWork()
            }
        }
    }

    suspend fun syncNow(): Result<SyncRunResult> = withContext(Dispatchers.IO) {
        if (!syncMutex.tryLock()) {
            return@withContext Result.success(SyncRunResult(0, 0, "Sync already in progress."))
        }
        _isSyncing.value = true
        try {
            if (!checkCurrentlyOnline()) {
                _isOnline.value = false
                enqueueOfflineCatchUpWork()
                return@withContext Result.failure(IllegalStateException("Offline — entries queued in outbox and will sync automatically when connected."))
            }
            _isOnline.value = true

            val settings = prefs.settingsFlow.first()
            val deviceId = prefs.getOrCreateDeviceId()

            val result = runCatching {
                when (settings.remoteBackendType) {
                    RemoteBackendType.GOOGLE_DRIVE -> syncViaGoogleDrive(deviceId, settings.lastSyncedAt)
                    RemoteBackendType.SUPABASE -> syncViaSupabase(settings)
                    RemoteBackendType.POCKETBASE -> syncViaPocketBase(settings)
                    RemoteBackendType.NONE -> error("Cloud sync is turned off. Switch to Google Drive Auto-Sync or Custom Cloud Server.")
                }
            }

            result.onSuccess { res ->
                _hasLastError.value = false
                _needsDriveConsent.value = false
                _lastSyncMessage.value = res.message
            }.onFailure { err ->
                _hasLastError.value = true
                _lastSyncMessage.value = err.message ?: "Sync paused"
            }
            result
        } finally {
            _isSyncing.value = false
            syncMutex.unlock()
        }
    }

    private suspend fun syncViaGoogleDrive(deviceId: String, lastSyncedAt: Long): SyncRunResult {
        val session = authManager.currentSession()
        if (!session.isSignedIn) {
            error("Sign in with Google to enable automatic Google Drive sync.")
        }

        // Claim any offline events recorded before Google Sign-In
        repository.claimLocalOutboxForUser(session.googleSub)

        var accessToken = authManager.getFreshDriveAccessTokenSilent()
        if (accessToken.isNullOrBlank()) {
            _needsDriveConsent.value = true
            error("Tap 'Grant Drive Access' to authorize hidden appDataFolder sync.")
        }

        return try {
            executeGoogleDriveExchange(accessToken, deviceId, session.googleSub, lastSyncedAt)
        } catch (_: DriveUnauthorizedException) {
            authManager.clearExpiredDriveToken()
            accessToken = authManager.getFreshDriveAccessTokenSilent()
                ?: run {
                    _needsDriveConsent.value = true
                    error("Google Drive session expired. Tap 'Grant Drive Access' to reconnect.")
                }
            executeGoogleDriveExchange(accessToken, deviceId, session.googleSub, lastSyncedAt)
        }
    }

    private suspend fun executeGoogleDriveExchange(
        accessToken: String,
        deviceId: String,
        userId: String,
        lastSyncedAt: Long
    ): SyncRunResult {
        // 1. Pull remote deltas from Web / other Android devices first & merge via LWW
        val remoteEvents = driveSyncProvider.pullRemoteDeltas(
            accessToken = accessToken,
            currentDeviceId = deviceId,
            lastSyncedAt = lastSyncedAt
        )
        val pulled = if (remoteEvents.isNotEmpty()) {
            repository.applyIncomingSyncEvents(remoteEvents)
        } else 0

        // 2. Push local unsynced outbox batch
        val unsynced = db.syncEventDao().getUnsyncedEvents()
        var pushed = 0
        if (unsynced.isNotEmpty()) {
            val dtoList = unsynced.map { it.toDto().copy(userId = userId) }
            driveSyncProvider.pushDeltaBatch(
                accessToken = accessToken,
                deviceId = deviceId,
                userId = userId,
                events = dtoList
            )
            db.syncEventDao().markSynced(unsynced.map { it.id })
            pushed = unsynced.size
        }

        prefs.updateLastSyncedAt(System.currentTimeMillis())
        return SyncRunResult(
            pushedCount = pushed,
            pulledCount = pulled,
            message = if (pushed == 0 && pulled == 0) "Google Drive up to date"
            else "Drive synced: $pushed pushed, $pulled merged"
        )
    }

    private suspend fun syncViaPocketBase(settings: com.example.data.local.ShopSettings): SyncRunResult {
        val baseUrl = settings.remoteBaseUrl.trim().trimEnd('/')
        if (!RealtimeCloudSyncClient.isValidEndpointUrl(baseUrl)) {
            error("Configure a valid PocketBase Server URL in Sync settings.")
        }
        val session = authManager.currentSession()
        if (session.isSignedIn) repository.claimLocalOutboxForUser(session.googleSub)

        val unsynced = db.syncEventDao().getUnsyncedEvents()
        var pushed = 0
        val syncedIds = mutableListOf<String>()
        val baseEndpoint = "$baseUrl/api/collections/${settings.remoteCollection}/records"

        for (event in unsynced) {
            val body = json.encodeToString(event.toDto()).toRequestBody(jsonMediaType)
            val reqBuilder = Request.Builder().url(baseEndpoint).post(body)
            if (settings.remoteAuthToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${settings.remoteAuthToken}")
            }
            okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 400 || resp.code == 409) {
                    syncedIds += event.id
                    pushed++
                }
            }
        }
        if (syncedIds.isNotEmpty()) db.syncEventDao().markSynced(syncedIds)

        val pullUrl = "$baseEndpoint?perPage=200&filter=(updated_at>${settings.lastSyncedAt})"
        val pullReq = Request.Builder().url(pullUrl).get().apply {
            if (settings.remoteAuthToken.isNotBlank()) {
                header("Authorization", "Bearer ${settings.remoteAuthToken}")
            }
        }.build()

        var pulled = 0
        okHttpClient.newCall(pullReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val raw = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<PocketBaseListResponse>(raw)
                pulled = repository.applyIncomingSyncEvents(parsed.items)
            }
        }
        prefs.updateLastSyncedAt(System.currentTimeMillis())
        return SyncRunResult(pushed, pulled, "PocketBase synced: $pushed pushed, $pulled merged")
    }

    private suspend fun syncViaSupabase(settings: com.example.data.local.ShopSettings): SyncRunResult {
        val baseUrl = settings.remoteBaseUrl.trim().trimEnd('/')
        if (!RealtimeCloudSyncClient.isValidEndpointUrl(baseUrl)) {
            error("Configure a valid Supabase Server URL in Sync settings.")
        }
        val session = authManager.currentSession()
        if (session.isSignedIn) repository.claimLocalOutboxForUser(session.googleSub)

        val bearerToken = realtimeCloudSyncClient.resolveBackendBearerToken(settings, session.idToken)
        val baseEndpoint = "$baseUrl/rest/v1/${settings.remoteCollection}"

        val unsynced = db.syncEventDao().getUnsyncedEvents()
        var pushed = 0
        if (unsynced.isNotEmpty()) {
            val payload = json.encodeToString(unsynced.map { it.toDto() })
            val req = Request.Builder()
                .url(baseEndpoint)
                .post(payload.toRequestBody(jsonMediaType))
                .header("apikey", settings.remoteAuthToken)
                .header("Authorization", "Bearer $bearerToken")
                .header("Prefer", "resolution=merge-duplicates")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Supabase push failed (HTTP ${resp.code})")
                pushed = unsynced.size
                db.syncEventDao().markSynced(unsynced.map { it.id })
            }
        }

        val pullUrl = "$baseEndpoint?updated_at=gt.${settings.lastSyncedAt}&order=updated_at.asc"
        val pullReq = Request.Builder()
            .url(pullUrl)
            .get()
            .header("apikey", settings.remoteAuthToken)
            .header("Authorization", "Bearer $bearerToken")
            .build()

        var pulled = 0
        okHttpClient.newCall(pullReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val raw = resp.body?.string().orEmpty()
                val events = json.decodeFromString<List<SyncEventDto>>(raw)
                pulled = repository.applyIncomingSyncEvents(events)
            }
        }
        prefs.updateLastSyncedAt(System.currentTimeMillis())
        return SyncRunResult(pushed, pulled, "Supabase synced: $pushed pushed, $pulled merged")
    }

    fun scheduleBackgroundSync(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<RokadSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun enqueueOfflineCatchUpWork() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val work = OneTimeWorkRequestBuilder<RokadSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            CATCHUP_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            work
        )
    }

    private fun registerNetworkReconnectCallback() {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val wasOffline = !_isOnline.value
                    _isOnline.value = true
                    if (wasOffline) {
                        triggerSilentAutoSync()
                    }
                }

                override fun onLost(network: Network) {
                    _isOnline.value = checkCurrentlyOnline()
                }
            })
        }
    }

    private fun checkCurrentlyOnline(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    companion object {
        private const val WORK_NAME = "rokad_khata_periodic_sync"
        private const val CATCHUP_WORK_NAME = "rokad_khata_catchup_sync"
    }
}

@HiltWorker
class RokadSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val remoteSyncManager: RemoteSyncManager
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val result = remoteSyncManager.syncNow()
        return if (result.isSuccess) Result.success() else Result.retry()
    }
}
