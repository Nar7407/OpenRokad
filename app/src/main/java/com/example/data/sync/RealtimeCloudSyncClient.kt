package com.example.data.sync

import com.example.data.local.RemoteBackendType
import com.example.data.local.ShopSettings
import com.example.data.supabase.SupabaseClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Foreground Realtime Client for Supabase Phoenix WebSockets:
 * Subscribes simultaneously to:
 * 1. `postgres_changes` on `sync_events` filtered by `shop_id=eq.<shopId>` (live multi-counter billing & Rokad sync)
 * 2. `postgres_changes` on `shop_members` filtered by `shop_id=eq.<shopId>` (live permission toggles & access revocation)
 */
@Singleton
class RealtimeCloudSyncClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val supabaseClient: SupabaseClient,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private var activeWebSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var sseJob: Job? = null

    fun startForegroundSubscription(
        settings: ShopSettings,
        supabaseAccessToken: String,
        onSyncEventDetected: () -> Unit,
        onMemberPermissionChanged: () -> Unit
    ) {
        stop()
        when (settings.remoteBackendType) {
            RemoteBackendType.SUPABASE -> {
                if (supabaseClient.isConfigured && settings.cloudShopId.isNotBlank() && supabaseAccessToken.isNotBlank()) {
                    startSupabaseShopRealtime(
                        baseUrl = supabaseClient.supabaseUrl,
                        apiKey = supabaseClient.supabaseAnonKey,
                        bearerToken = supabaseAccessToken,
                        shopId = settings.cloudShopId,
                        eventsTable = settings.remoteCollection.ifBlank { "sync_events" },
                        onSyncEventDetected = onSyncEventDetected,
                        onMemberPermissionChanged = onMemberPermissionChanged
                    )
                }
            }
            RemoteBackendType.POCKETBASE -> {
                val baseUrl = settings.remoteBaseUrl.trim().trimEnd('/')
                if (isValidEndpointUrl(baseUrl)) {
                    startPocketBaseSse(settings, baseUrl, onSyncEventDetected)
                }
            }
            RemoteBackendType.NONE -> Unit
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

    private fun startSupabaseShopRealtime(
        baseUrl: String,
        apiKey: String,
        bearerToken: String,
        shopId: String,
        eventsTable: String,
        onSyncEventDetected: () -> Unit,
        onMemberPermissionChanged: () -> Unit
    ) {
        val wsBase = when {
            baseUrl.startsWith("https://") -> "wss://${baseUrl.removePrefix("https://")}"
            baseUrl.startsWith("http://") -> "ws://${baseUrl.removePrefix("http://")}"
            else -> return
        }
        val safeTable = eventsTable.trim().replace(Regex("[^a-zA-Z0-9_]"), "").ifBlank { "sync_events" }
        val safeShopId = shopId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safeShopId.isBlank()) return

        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val wsUrl = "$wsBase/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
        val req = Request.Builder().url(wsUrl).build()

        activeWebSocket = okHttpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val joinFrame = buildJsonObject {
                    put("topic", "realtime:shop:$safeShopId")
                    put("event", "phx_join")
                    putJsonObject("payload") {
                        putJsonObject("config") {
                            putJsonArray("postgres_changes") {
                                addJsonObject {
                                    put("event", "*")
                                    put("schema", "public")
                                    put("table", safeTable)
                                    put("filter", "shop_id=eq.$safeShopId")
                                }
                                addJsonObject {
                                    put("event", "*")
                                    put("schema", "public")
                                    put("table", "shop_members")
                                    put("filter", "shop_id=eq.$safeShopId")
                                }
                            }
                        }
                        put("access_token", bearerToken)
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
                if (!text.contains("postgres_changes")) return
                if (text.contains("\"shop_members\"")) {
                    onMemberPermissionChanged()
                }
                if (text.contains("\"$safeTable\"") || text.contains("\"INSERT\"") || text.contains("\"UPDATE\"")) {
                    onSyncEventDetected()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
            }
        })
    }

    private fun startPocketBaseSse(
        settings: ShopSettings,
        baseUrl: String,
        onRemoteChangeDetected: () -> Unit
    ) {
        val collection = settings.remoteCollection.trim()
            .replace(Regex("[^a-zA-Z0-9_.-]"), "")
            .ifBlank { "sync_events" }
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
