package com.example.data.sync

import com.example.data.local.RemoteBackendType
import com.example.data.local.ShopSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class SupabaseIdTokenAuthBody(
    val provider: String = "google",
    @SerialName("id_token") val idToken: String
)

@Serializable
private data class SupabaseTokenResponse(
    @SerialName("access_token") val accessToken: String = ""
)

/**
 * Optional Custom Cloud Realtime Client for Supabase (Google ID Token exchange + Phoenix WebSocket)
 * and PocketBase (OAuth2 token exchange + SSE Realtime stream) when the app is in the foreground.
 */
@Singleton
class RealtimeCloudSyncClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private var activeWebSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var sseJob: Job? = null
    private var cachedExchangedToken: String = ""
    private var cachedTokenKey: String = ""

    /**
     * Exchanges the user's Google ID Token for a Supabase Auth JWT so row-level security policies
     * tie directly to the exact same Google account used on the Web app.
     */
    suspend fun resolveBackendBearerToken(
        settings: ShopSettings,
        googleIdToken: String
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = settings.remoteBaseUrl.trim().trimEnd('/')
        val configuredKey = settings.remoteAuthToken.trim()
        if (googleIdToken.isBlank() || baseUrl.isBlank()) return@withContext configuredKey

        val cacheKey = "${settings.remoteBackendType.name}|$baseUrl|${googleIdToken.takeLast(16)}"
        if (cachedTokenKey == cacheKey && cachedExchangedToken.isNotBlank()) {
            return@withContext cachedExchangedToken
        }

        if (settings.remoteBackendType == RemoteBackendType.SUPABASE && configuredKey.isNotBlank()) {
            val exchanged = runCatching {
                val body = json.encodeToString(SupabaseIdTokenAuthBody(idToken = googleIdToken))
                    .toRequestBody(jsonMediaType)
                val req = Request.Builder()
                    .url("$baseUrl/auth/v1/token?grant_type=id_token")
                    .header("apikey", configuredKey)
                    .post(body)
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val raw = resp.body?.string().orEmpty()
                        json.decodeFromString<SupabaseTokenResponse>(raw).accessToken
                    } else ""
                }
            }.getOrDefault("")
            if (exchanged.isNotBlank()) {
                cachedTokenKey = cacheKey
                cachedExchangedToken = exchanged
                return@withContext exchanged
            }
        }
        configuredKey
    }

    fun startForegroundSubscription(
        settings: ShopSettings,
        googleIdToken: String,
        onRemoteChangeDetected: () -> Unit
    ) {
        stop()
        val baseUrl = settings.remoteBaseUrl.trim().trimEnd('/')
        if (baseUrl.isBlank() || !isValidEndpointUrl(baseUrl)) return

        when (settings.remoteBackendType) {
            RemoteBackendType.SUPABASE -> startSupabaseRealtime(settings, baseUrl, googleIdToken, onRemoteChangeDetected)
            RemoteBackendType.POCKETBASE -> startPocketBaseSse(settings, baseUrl, onRemoteChangeDetected)
            else -> Unit
        }
    }

    fun stop() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        sseJob?.cancel()
        sseJob = null
        runCatching { activeWebSocket?.close(1000, "App backgrounded") }
        activeWebSocket = null
    }

    private fun startSupabaseRealtime(
        settings: ShopSettings,
        baseUrl: String,
        googleIdToken: String,
        onRemoteChangeDetected: () -> Unit
    ) {
        val apiKey = settings.remoteAuthToken.trim()
        if (apiKey.isBlank()) return
        val wsBase = when {
            baseUrl.startsWith("https://") -> "wss://${baseUrl.removePrefix("https://")}"
            baseUrl.startsWith("http://") -> "ws://${baseUrl.removePrefix("http://")}"
            else -> return
        }
        val collection = settings.remoteCollection.trim()
            .replace(Regex("[^a-zA-Z0-9_.-]"), "")
            .ifBlank { "rokad_sync_events" }

        scope.launch {
            val bearer = resolveBackendBearerToken(settings, googleIdToken)
            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val wsUrl = "$wsBase/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
            val req = Request.Builder().url(wsUrl).build()

            activeWebSocket = okHttpClient.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val joinFrame = buildJsonObject {
                        put("topic", "realtime:public:$collection")
                        put("event", "phx_join")
                        putJsonObject("payload") {
                            putJsonObject("config") {
                                putJsonArray("postgres_changes") {
                                    addJsonObject {
                                        put("event", "*")
                                        put("schema", "public")
                                        put("table", collection)
                                    }
                                }
                            }
                            put("access_token", bearer)
                        }
                        put("ref", "1")
                    }.toString()
                    webSocket.send(joinFrame)
                    heartbeatJob?.cancel()
                    heartbeatJob = scope.launch {
                        while (isActive) {
                            delay(25_000L)
                            webSocket.send("""{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"hb"}""")
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (text.contains("postgres_changes") || text.contains("\"INSERT\"") || text.contains("\"UPDATE\"")) {
                        onRemoteChangeDetected()
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    heartbeatJob?.cancel()
                }
            })
        }
    }

    private fun startPocketBaseSse(
        settings: ShopSettings,
        baseUrl: String,
        onRemoteChangeDetected: () -> Unit
    ) {
        val collection = settings.remoteCollection.trim().ifBlank { "rokad_sync_events" }
        sseJob = scope.launch {
            runCatching {
                val sseClient = okHttpClient.newBuilder()
                    .readTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS)
                    .build()
                val reqBuilder = Request.Builder()
                    .url("$baseUrl/api/realtime")
                    .header("Accept", "text/event-stream")
                if (settings.remoteAuthToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer ${settings.remoteAuthToken}")
                }
                sseClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val stream = resp.body?.byteStream() ?: return@use
                    BufferedReader(InputStreamReader(stream)).use { reader ->
                        var currentEvent = ""
                        while (isActive) {
                            val line = reader.readLine() ?: break
                            when {
                                line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                                line.startsWith("data:") -> {
                                    val data = line.removePrefix("data:").trim()
                                    if (currentEvent == "PB_CONNECT") {
                                        val clientId = runCatching {
                                            json.decodeFromString<JsonObject>(data)["clientId"]?.jsonPrimitive?.contentOrNull
                                        }.getOrNull().orEmpty()
                                        if (clientId.isNotBlank()) {
                                            subscribePocketBaseTopic(baseUrl, settings.remoteAuthToken, clientId, collection)
                                        }
                                    } else if (currentEvent.contains(collection)) {
                                        onRemoteChangeDetected()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun subscribePocketBaseTopic(baseUrl: String, token: String, clientId: String, collection: String) {
        runCatching {
            val payload = buildJsonObject {
                put("clientId", clientId)
                putJsonArray("subscriptions") {
                    add(collection)
                }
            }.toString()
            val reqBuilder = Request.Builder()
                .url("$baseUrl/api/realtime")
                .post(payload.toRequestBody(jsonMediaType))
            if (token.isNotBlank()) reqBuilder.header("Authorization", "Bearer $token")
            okHttpClient.newCall(reqBuilder.build()).execute().close()
        }
    }

    companion object {
        fun isValidEndpointUrl(url: String): Boolean {
            val lower = url.trim().lowercase()
            return (lower.startsWith("https://") || lower.startsWith("http://")) && lower.length >= 10
        }
    }
}
