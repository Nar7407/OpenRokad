package com.example.data.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.data.local.PreferencesManager
import com.example.data.local.RokadDatabase
import com.example.data.local.entity.SyncEventDto
import com.example.data.local.entity.toDto
import com.example.domain.repository.AccountingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.Inet4Address
import java.net.NetworkInterface
import javax.inject.Inject
import javax.inject.Singleton

data class LanPeer(
    val serviceName: String,
    val host: String,
    val port: Int
)

data class LanSyncState(
    val isServerRunning: Boolean = false,
    val localIp: String = "127.0.0.1",
    val port: Int = 8765,
    val isDiscovering: Boolean = false,
    val discoveredPeers: List<LanPeer> = emptyList(),
    val statusNote: String = ""
)

@Singleton
class LanSyncEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: RokadDatabase,
    private val prefs: PreferencesManager,
    private val repository: AccountingRepository,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val serviceType = "_rokadkhata._tcp."
    private val port = 8765
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private var server: EmbeddedServer<*, *>? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _state = MutableStateFlow(LanSyncState(localIp = findLocalIpv4(), port = port))
    val state: StateFlow<LanSyncState> = _state.asStateFlow()

    private val nsdManager: NsdManager?
        get() = context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    fun startHostServer(pin: String) {
        if (server != null) return
        val ip = findLocalIpv4()
        runCatching {
            val ktorServer = embeddedServer(CIO, port = port, host = "0.0.0.0") {
                install(WebSockets)
                routing {
                    get("/health") {
                        call.respondText("OK", ContentType.Text.Plain)
                    }
                    get("/events") {
                        val headerPin = call.request.headers["X-Rokad-Pin"].orEmpty()
                        if (headerPin != pin) {
                            call.respondText("Invalid PIN", status = HttpStatusCode.Unauthorized)
                            return@get
                        }
                        val since = call.request.queryParameters["since"]?.toLongOrNull() ?: 0L
                        val events = db.syncEventDao().getEventsSince(since).map { it.toDto() }
                        call.respondText(json.encodeToString(events), ContentType.Application.Json)
                    }
                    post("/events") {
                        val headerPin = call.request.headers["X-Rokad-Pin"].orEmpty()
                        if (headerPin != pin) {
                            call.respondText("Invalid PIN", status = HttpStatusCode.Unauthorized)
                            return@post
                        }
                        val raw = call.receiveText()
                        val incoming = json.decodeFromString<List<SyncEventDto>>(raw)
                        val applied = repository.applyIncomingSyncEvents(incoming)
                        call.respondText("""{"applied":$applied}""", ContentType.Application.Json)
                    }
                    webSocket("/ws/sync") {
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                val incomingEvents = runCatching {
                                    json.decodeFromString<List<SyncEventDto>>(frame.readText())
                                }.getOrDefault(emptyList())
                                val applied = repository.applyIncomingSyncEvents(incomingEvents)
                                send(Frame.Text("""{"applied":$applied}"""))
                            }
                        }
                    }
                }
            }.start(wait = false)
            server = ktorServer
            registerNsdService()
            _state.value = _state.value.copy(
                isServerRunning = true,
                localIp = ip,
                statusNote = "LAN Host active at http://$ip:$port (PIN: $pin)"
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isServerRunning = false,
                statusNote = "Could not start LAN server: ${err.message}"
            )
        }
    }

    fun stopHostServer() {
        runCatching { server?.stop(300, 800) }
        server = null
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
        _state.value = _state.value.copy(
            isServerRunning = false,
            statusNote = "LAN Host stopped."
        )
    }

    fun startPeerDiscovery() {
        stopPeerDiscovery()
        val manager = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _state.value = _state.value.copy(isDiscovering = true, statusNote = "Scanning shop Wi-Fi...")
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("_rokadkhata")) return
                @Suppress("DEPRECATION")
                manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val hostAddress = info.host?.hostAddress ?: return
                        val peer = LanPeer(info.serviceName, hostAddress, info.port)
                        val updated = (_state.value.discoveredPeers + peer).distinctBy { "${it.host}:${it.port}" }
                        _state.value = _state.value.copy(discoveredPeers = updated)
                    }
                })
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val updated = _state.value.discoveredPeers.filterNot { it.serviceName == serviceInfo.serviceName }
                _state.value = _state.value.copy(discoveredPeers = updated)
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _state.value = _state.value.copy(isDiscovering = false)
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _state.value = _state.value.copy(isDiscovering = false, statusNote = "Wi-Fi scan failed ($errorCode)")
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _state.value = _state.value.copy(isDiscovering = false)
            }
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopPeerDiscovery() {
        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        _state.value = _state.value.copy(isDiscovering = false)
    }

    suspend fun syncWithPeer(host: String, port: Int, pin: String): Result<SyncRunResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseUrl = "http://${host.trim()}:$port"
                val allLocal = db.syncEventDao().getAllEvents().map { it.toDto() }
                val pushReq = Request.Builder()
                    .url("$baseUrl/events")
                    .header("X-Rokad-Pin", pin)
                    .post(json.encodeToString(allLocal).toRequestBody(jsonMediaType))
                    .build()

                okHttpClient.newCall(pushReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("Peer rejected sync (HTTP ${resp.code}). Verify PIN.")
                }

                val pullReq = Request.Builder()
                    .url("$baseUrl/events?since=0")
                    .header("X-Rokad-Pin", pin)
                    .get()
                    .build()

                var pulled = 0
                okHttpClient.newCall(pullReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("Failed pulling events from peer (HTTP ${resp.code}).")
                    val raw = resp.body?.string().orEmpty()
                    val remoteEvents = json.decodeFromString<List<SyncEventDto>>(raw)
                    pulled = repository.applyIncomingSyncEvents(remoteEvents)
                }

                prefs.updateLastSyncedAt(System.currentTimeMillis())
                SyncRunResult(allLocal.size, pulled, "LAN Sync complete: ${allLocal.size} sent, $pulled applied.")
            }
        }

    private fun registerNsdService() {
        val manager = nsdManager ?: return
        val info = NsdServiceInfo().apply {
            serviceName = "RokadKhata-${android.os.Build.MODEL.take(12)}"
            serviceType = this@LanSyncEngine.serviceType
            port = this@LanSyncEngine.port
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(arg0: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun findLocalIpv4(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress
                ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }
}
