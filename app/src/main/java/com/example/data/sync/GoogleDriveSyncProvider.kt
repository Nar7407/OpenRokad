package com.example.data.sync

import com.example.data.local.entity.SyncEventDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

class DriveUnauthorizedException(message: String) : Exception(message)

@Serializable
data class DriveDeltaBatchEnvelope(
    val version: Int = 1,
    @SerialName("user_id") val userId: String = "",
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("exported_at") val exportedAt: Long = System.currentTimeMillis(),
    val events: List<SyncEventDto> = emptyList()
)

@Serializable
private data class DriveFileItem(
    val id: String = "",
    val name: String = "",
    val modifiedTime: String = ""
)

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileItem> = emptyList()
)

/**
 * Default Zero-Backend Sync Provider using Google Drive v3 hidden `appDataFolder` REST API
 * (`https://www.googleapis.com/auth/drive.appdata`).
 * Reads and writes incremental JSON delta batches shared seamlessly between Android and Web
 * under the exact same Google account.
 */
@Singleton
class GoogleDriveSyncProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun pushDeltaBatch(
        accessToken: String,
        deviceId: String,
        userId: String,
        events: List<SyncEventDto>
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val safeDevice = deviceId.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "android" }
        val fileName = "rokad_delta_${safeDevice}_$now.json"
        val metadataJson = """{"name":"$fileName","parents":["appDataFolder"],"mimeType":"application/json"}"""
        val envelope = DriveDeltaBatchEnvelope(
            version = 1,
            userId = userId,
            deviceId = deviceId,
            exportedAt = now,
            events = events
        )
        val payloadJson = json.encodeToString(envelope)

        val multipartBody = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody(jsonMediaType))
            .addPart(payloadJson.toRequestBody(jsonMediaType))
            .build()

        val request = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name")
            .header("Authorization", "Bearer $accessToken")
            .post(multipartBody)
            .build()

        okHttpClient.newCall(request).execute().use { resp ->
            if (resp.code == 401) throw DriveUnauthorizedException("Google Drive token expired.")
            if (!resp.isSuccessful) {
                error("Google Drive upload failed (HTTP ${resp.code}).")
            }
            fileName
        }
    }

    suspend fun pullRemoteDeltas(
        accessToken: String,
        currentDeviceId: String,
        lastSyncedAt: Long
    ): List<SyncEventDto> = withContext(Dispatchers.IO) {
        val listUrl = "https://www.googleapis.com/drive/v3/files" +
            "?spaces=appDataFolder" +
            "&fields=files(id,name,modifiedTime)" +
            "&orderBy=modifiedTime%20asc" +
            "&pageSize=100"

        val listReq = Request.Builder()
            .url(listUrl)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        val files = okHttpClient.newCall(listReq).execute().use { resp ->
            if (resp.code == 401) throw DriveUnauthorizedException("Google Drive token expired.")
            if (!resp.isSuccessful) {
                error("Google Drive list failed (HTTP ${resp.code}).")
            }
            val raw = resp.body?.string().orEmpty()
            json.decodeFromString<DriveFileListResponse>(raw).files
        }

        val collected = mutableListOf<SyncEventDto>()
        val safeDevice = currentDeviceId.replace(Regex("[^a-zA-Z0-9_-]"), "")

        for (file in files) {
            if (!file.name.endsWith(".json", ignoreCase = true)) continue
            val modifiedMs = parseRfc3339Millis(file.modifiedTime)
            val isOwnFile = safeDevice.isNotBlank() && file.name.startsWith("rokad_delta_${safeDevice}_")
            // Always pull files from Web/other devices modified since last sync (with 10s clock-skew buffer)
            // Also pull own files during initial restore when lastSyncedAt == 0L
            if (lastSyncedAt > 0L && modifiedMs > 0L && modifiedMs < (lastSyncedAt - 10_000L)) {
                continue
            }
            if (lastSyncedAt > 0L && isOwnFile) continue

            if (!file.id.matches(Regex("^[a-zA-Z0-9_-]+$"))) continue

            val downloadReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/${file.id}?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            okHttpClient.newCall(downloadReq).execute().use { resp ->
                if (resp.code == 401) throw DriveUnauthorizedException("Google Drive token expired.")
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty().trim()
                    if (body.isNotEmpty()) {
                        val parsed = runCatching {
                            json.decodeFromString<DriveDeltaBatchEnvelope>(body).events
                        }.getOrElse {
                            runCatching { json.decodeFromString<List<SyncEventDto>>(body) }
                                .getOrDefault(emptyList())
                        }
                        collected += parsed
                    }
                }
            }
        }
        collected
    }

    private fun parseRfc3339Millis(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { sdf.parse(raw)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }
}
