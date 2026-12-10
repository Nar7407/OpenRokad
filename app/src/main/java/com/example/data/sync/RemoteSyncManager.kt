package com.example.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.PreferencesManager
import com.example.data.local.RemoteBackendType
import com.example.data.local.RokadDatabase
import com.example.data.local.entity.SyncEventDto
import com.example.data.local.entity.toDto
import com.example.domain.repository.AccountingRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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

data class SyncRunResult(
    val pushedCount: Int,
    val pulledCount: Int,
    val message: String
)

@Singleton
class RemoteSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: RokadDatabase,
    private val prefs: PreferencesManager,
    private val repository: AccountingRepository,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun syncNow(): Result<SyncRunResult> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = prefs.settingsFlow.first()
            if (settings.remoteBackendType == RemoteBackendType.NONE || settings.remoteBaseUrl.isBlank()) {
                error("Configure a PocketBase or Supabase server URL in Sync settings first.")
            }

            val unsynced = db.syncEventDao().getUnsyncedEvents()
            var pushed = 0
            val syncedIds = mutableListOf<String>()

            when (settings.remoteBackendType) {
                RemoteBackendType.POCKETBASE -> {
                    val baseEndpoint = "${settings.remoteBaseUrl}/api/collections/${settings.remoteCollection}/records"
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

                    // Pull remote updates newer than lastSyncedAt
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
                    SyncRunResult(pushed, pulled, "PocketBase synced: $pushed pushed, $pulled applied.")
                }

                RemoteBackendType.SUPABASE -> {
                    val baseEndpoint = "${settings.remoteBaseUrl}/rest/v1/${settings.remoteCollection}"
                    if (unsynced.isNotEmpty()) {
                        val payload = json.encodeToString(unsynced.map { it.toDto() })
                        val req = Request.Builder()
                            .url(baseEndpoint)
                            .post(payload.toRequestBody(jsonMediaType))
                            .header("apikey", settings.remoteAuthToken)
                            .header("Authorization", "Bearer ${settings.remoteAuthToken}")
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
                        .header("Authorization", "Bearer ${settings.remoteAuthToken}")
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
                    SyncRunResult(pushed, pulled, "Supabase synced: $pushed pushed, $pulled applied.")
                }

                RemoteBackendType.NONE -> error("Remote sync disabled.")
            }
        }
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
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    companion object {
        private const val WORK_NAME = "rokad_khata_periodic_sync"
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
