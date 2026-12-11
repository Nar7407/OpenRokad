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
import com.example.data.local.ShopSettings
import com.example.data.local.entity.SyncEventDto
import com.example.data.local.entity.toDto
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseUnauthorizedException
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
    LIVE_SYNCED,
    SYNCING,
    OFFLINE_QUEUED,
    LOCAL_OFFLINE,
    NEEDS_SIGN_IN,
    NEEDS_SHOP_SETUP,
    ACCESS_REVOKED,
    ERROR
}

data class SyncStatusSnapshot(
    val status: SyncBadgeStatus = SyncBadgeStatus.LOCAL_OFFLINE,
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val isSupabaseConfigured: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val lastSyncMessage: String = "",
    val activeProvider: RemoteBackendType = RemoteBackendType.SUPABASE
)

data class SyncRunResult(
    val pushedCount: Int,
    val pulledCount: Int,
    val message: String
)

/**
 * Continuous Live Multi-Device Sync Orchestrator (Supabase `sync_events` + `shop_members` Realtime + Offline Outbox):
 * 1. Observes Room `sync_outbox` via Kotlin Flow with 1500ms debounce for instant background push.
 * 2. Subscribes to Supabase Realtime `postgres_changes` on `sync_events` and `shop_members` filtered by `shop_id`.
 * 3. Registers ConnectivityManager.NetworkCallback to auto-flush queued offline vouchers on reconnect.
 * 4. Guarantees offline recovery via WorkManager PeriodicWorkRequest + catch-up OneTimeWorkRequest.
 * 5. Falls back seamlessly to 100% local Room SQLite mode when Supabase env keys are absent or offline.
 */
@OptIn(FlowPreview::class)
@Singleton
class RemoteSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: RokadDatabase,
    private val prefs: PreferencesManager,
    private val authManager: GoogleAuthManager,
    private val supabaseClient: SupabaseClient,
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
        val sbConfigured = supabaseClient.isConfigured
        val status = when {
            settings.isAccessRevoked -> SyncBadgeStatus.ACCESS_REVOKED
            syncing -> SyncBadgeStatus.SYNCING
            provider == RemoteBackendType.NONE -> SyncBadgeStatus.LOCAL_OFFLINE
            provider == RemoteBackendType.SUPABASE && !sbConfigured -> SyncBadgeStatus.LOCAL_OFFLINE
            !online -> SyncBadgeStatus.OFFLINE_QUEUED
            provider == RemoteBackendType.SUPABASE && !session.isSignedIn -> SyncBadgeStatus.NEEDS_SIGN_IN
            provider == RemoteBackendType.SUPABASE && settings.cloudShopId.isBlank() -> SyncBadgeStatus.NEEDS_SHOP_SETUP
            _hasLastError.value && pending > 0 -> SyncBadgeStatus.ERROR
            pending > 0 -> SyncBadgeStatus.OFFLINE_QUEUED
            else -> SyncBadgeStatus.LIVE_SYNCED
        }
        SyncStatusSnapshot(
            status = status,
            isOnline = online,
            isSyncing = syncing,
            isSupabaseConfigured = sbConfigured,
            pendingCount = pending,
            lastSyncedAt = settings.lastSyncedAt,
            lastSyncMessage = _lastSyncMessage.value,
            activeProvider = provider
        )
    }.stateIn(scope, SharingStarted.Eagerly, SyncStatusSnapshot())

    @Volatile
    private var monitorsStarted = false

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

    /** Called on Activity `ON_RESUME`: immediate pull+push + start Supabase Realtime on `sync_events` & `shop_members` */
    fun onAppForegrounded() {
        startContinuousSyncMonitors()
        scope.launch {
            _isOnline.value = checkCurrentlyOnline()
            val settings = prefs.settingsFlow.first()
            if (!_isOnline.value) return@launch

            triggerSilentAutoSync()

            if (settings.remoteBackendType == RemoteBackendType.SUPABASE &&
                supabaseClient.isConfigured &&
                settings.cloudShopId.isNotBlank()
            ) {
                val token = authManager.getFreshSupabaseAccessToken().orEmpty()
                if (token.isNotBlank()) {
                    realtimeCloudSyncClient.startForegroundSubscription(
                        settings = settings,
                        supabaseAccessToken = token,
                        onSyncEventDetected = { scope.launch { triggerSilentAutoSync() } },
                        onMemberPermissionChanged = { scope.launch { refreshLiveShopMembersAndPermissions() } }
                    )
                }
            } else if (settings.remoteBackendType == RemoteBackendType.POCKETBASE) {
                realtimeCloudSyncClient.startForegroundSubscription(
                    settings = settings,
                    supabaseAccessToken = "",
                    onSyncEventDetected = { scope.launch { triggerSilentAutoSync() } },
                    onMemberPermissionChanged = {}
                )
            }
        }
    }

    fun onAppBackgrounded() {
        realtimeCloudSyncClient.stop()
    }

    /**
     * Pulls latest `shop_members` rows from Supabase and updates local Room + live permissions
     * (including instant enforcement if the Owner toggles permissions or revokes this staff account).
     */
    suspend fun refreshLiveShopMembersAndPermissions() = withContext(Dispatchers.IO) {
        if (!supabaseClient.isConfigured || !checkCurrentlyOnline()) return@withContext
        val settings = prefs.settingsFlow.first()
        val shopId = settings.cloudShopId
        if (shopId.isBlank()) return@withContext
        val session = authManager.currentSession()
        if (!session.isSignedIn) return@withContext
        val token = authManager.getFreshSupabaseAccessToken() ?: return@withContext

        supabaseClient.fetchShopMembers(token, shopId).onSuccess { members ->
            if (members.isNotEmpty()) {
                db.shopMemberDao().upsertAll(members)
                val myRow = members.firstOrNull { it.email.equals(session.email, ignoreCase = true) }
                if (myRow != null) {
                    prefs.bindCloudShopMembership(
                        cloudShopId = shopId,
                        shopName = settings.shopName,
                        role = myRow.parsedRole,
                        permissions = myRow.permissions,
                        voucherPrefix = myRow.voucherPrefix,
                        isRevoked = !myRow.isActive
                    )
                }
            }
        }

        if (settings.effectiveAccess.isOwner) {
            supabaseClient.fetchShopInvites(token, shopId).onSuccess { invites ->
                if (invites.isNotEmpty()) db.shopInviteDao().upsertAll(invites)
            }
        }
    }

    private fun triggerSilentAutoSync() {
        scope.launch {
            val settings = prefs.settingsFlow.first()
            if (settings.remoteBackendType == RemoteBackendType.NONE) return@launch
            if (settings.isAccessRevoked) return@launch
            if (settings.remoteBackendType == RemoteBackendType.SUPABASE) {
                if (!supabaseClient.isConfigured) return@launch
                if (!authManager.currentSession().isSignedIn || settings.cloudShopId.isBlank()) return@launch
            }
            if (settings.remoteBackendType == RemoteBackendType.POCKETBASE && settings.remoteBaseUrl.isBlank()) {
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
                return@withContext Result.failure(
                    IllegalStateException("Offline — vouchers queued locally and will flush automatically on reconnect.")
                )
            }
            _isOnline.value = true

            val settings = prefs.settingsFlow.first()
            if (settings.isAccessRevoked) {
                return@withContext Result.failure(
                    IllegalStateException("Access revoked by Shop Owner. Local books remain read-only.")
                )
            }

            val result = runCatching {
                when (settings.remoteBackendType) {
                    RemoteBackendType.SUPABASE -> syncViaSupabase(settings)
                    RemoteBackendType.POCKETBASE -> syncViaPocketBase(settings)
                    RemoteBackendType.NONE -> SyncRunResult(0, 0, "Running in local offline Room mode.")
                }
            }

            result.onSuccess { res ->
                _hasLastError.value = false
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

    private suspend fun syncViaSupabase(settings: ShopSettings): SyncRunResult {
        if (!supabaseClient.isConfigured) {
            return SyncRunResult(0, 0, "Local offline mode (configure SUPABASE_URL & SUPABASE_ANON_KEY in Secrets to enable cloud sync).")
        }
        val session = authManager.currentSession()
        if (!session.isSignedIn) {
            error("Sign in with Google to enable live multi-device shop sync.")
        }
        val shopId = settings.cloudShopId
        if (shopId.isBlank()) {
            error("Create a shop or join with an Owner invite code to start live sync.")
        }

        val token = authManager.getFreshSupabaseAccessToken()
            ?: error("Supabase session expired. Tap Sign in with Google to reconnect.")

        // Claim any offline events created before creating/joining the shop
        repository.claimLocalOutboxForShop(shopId, session.userId, session.email)

        // Refresh live RBAC permissions & revoke status first
        refreshLiveShopMembersAndPermissions()
        if (prefs.settingsFlow.first().isAccessRevoked) {
            error("Access revoked by Shop Owner.")
        }

        val tableName = settings.remoteCollection.ifBlank { "sync_events" }

        // 1. Push local unsynced outbox batch to Supabase `sync_events`
        val unsynced = db.syncEventDao().getUnsyncedEvents()
        var pushed = 0
        if (unsynced.isNotEmpty()) {
            val dtoList = unsynced.map {
                it.toDto(overrideShopId = shopId).copy(
                    userId = session.userId,
                    actorEmail = it.actorEmail.ifBlank { session.email },
                    actorRole = it.actorRole.ifBlank { settings.shopRole.wireValue }
                )
            }
            pushed = try {
                supabaseClient.pushSyncEvents(token, dtoList, tableName).getOrThrow()
            } catch (_: SupabaseUnauthorizedException) {
                val refreshedToken = authManager.getFreshSupabaseAccessToken()
                    ?: error("Supabase session expired. Sign in again.")
                supabaseClient.pushSyncEvents(refreshedToken, dtoList, tableName).getOrThrow()
            }
            db.syncEventDao().markSynced(unsynced.map { it.id })
        }

        // 2. Pull incremental shop events (`shop_id=eq.<shopId>`) and merge transactionally
        val activeToken = authManager.getFreshSupabaseAccessToken() ?: token
        val remoteEvents = supabaseClient.pullSyncEvents(
            accessToken = activeToken,
            shopId = shopId,
            sinceTimestamp = settings.lastSyncedAt,
            tableName = tableName
        ).getOrThrow()

        val pulled = if (remoteEvents.isNotEmpty()) {
            repository.applyIncomingSyncEvents(remoteEvents)
        } else 0

        prefs.updateLastSyncedAt(System.currentTimeMillis())
        return SyncRunResult(
            pushedCount = pushed,
            pulledCount = pulled,
            message = if (pushed == 0 && pulled == 0) "Live Synced with shop counters"
            else "Live Synced: $pushed pushed, $pulled merged"
        )
    }

    private suspend fun syncViaPocketBase(settings: ShopSettings): SyncRunResult {
        val baseUrl = settings.remoteBaseUrl.trim().trimEnd('/')
        if (!RealtimeCloudSyncClient.isValidEndpointUrl(baseUrl)) {
            error("Configure a valid PocketBase Server URL in Sync settings.")
        }
        val session = authManager.currentSession()
        if (session.isSignedIn) repository.claimLocalOutboxForUser(session.userId)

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
                        onAppForegrounded()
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
