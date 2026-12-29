package io.nekohasekai.sagernet.api

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.aidl.SpeedDisplayData
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.DataInputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Proxy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class TailscaleUserGroup(
    val userId: Long = 0L,
    val loginName: String = "",
    val displayName: String = "",
    val profilePicUrl: String = "",
    val peers: List<TailscalePeer> = emptyList(),
)

data class TailscaleEndpointStatus(
    val tag: String = "",
    val backendState: String = "",
    val stateText: String = "",
    val authUrl: String = "",
    val networkName: String = "",
    val magicDNSSuffix: String = "",
    val self: TailscalePeer? = null,
    val exitNode: TailscalePeer? = null,
    val peers: List<TailscalePeer> = emptyList(),
    val userGroups: List<TailscaleUserGroup> = emptyList(),
    val keyAuth: Boolean = false,
    val canShareFiles: Boolean = false,
    val unreadFileCount: Int = 0,
    val waitingFileCount: Int = 0,
    val receivingFileCount: Int = 0,
) {
    val exitNodes: List<TailscalePeer>
        get() {
            val selfStableId = self?.stableID.orEmpty()
            return peers.filter {
                (it.exitNodeOption || it.exitNode) &&
                    (selfStableId.isEmpty() || it.stableID != selfStableId)
            }
        }

    val canLogout: Boolean
        get() = !keyAuth && backendState.equals("Running", ignoreCase = true)

    val canReauthenticate: Boolean
        get() = !keyAuth && (
            backendState.equals("Running", ignoreCase = true) ||
                (backendState.equals("NeedsLogin", ignoreCase = true) && authUrl.isEmpty())
            )

    val canReauthenticateOnEndpoint: Boolean
        get() = !keyAuth &&
            backendState.equals("NeedsLogin", ignoreCase = true) &&
            authUrl.isEmpty()

    val canInteractiveAuthOnSelf: Boolean
        get() = !keyAuth && backendState.equals("Running", ignoreCase = true)

    fun findPeer(peerId: String): TailscalePeer? {
        if (peerId.isEmpty()) return null
        if (self?.peerId == peerId || (self != null && self.stableID.isNotEmpty() && self.stableID == peerId)) {
            return self
        }
        return peers.firstOrNull {
            it.peerId == peerId || (it.stableID.isNotEmpty() && it.stableID == peerId)
        }
    }
}

data class TailscalePeer(
    val id: Long = 0,
    val name: String = "",
    val dnsName: String = "",
    val os: String = "",
    val tailscaleIps: List<String> = emptyList(),
    val online: Boolean = false,
    val active: Boolean = false,
    val exitNode: Boolean = false,
    val rxBytes: Long = 0,
    val txBytes: Long = 0,
    val keyExpiry: Long = 0,
    val stableID: String = "",
    val expired: Boolean = false,
    val lastSeen: Long = 0,
    val exitNodeOption: Boolean = false,
    val canReceiveFiles: Boolean = false,
    val shareeNode: Boolean = false,
    val sshHostKeys: List<String> = emptyList(),
) {
    val magicDnsName: String
        get() = dnsName.removeSuffix(".")

    val peerId: String
        get() = magicDnsName.ifEmpty { name }.ifEmpty { stableID }

    val displayName: String
        get() = magicDnsName.substringBefore('.').ifEmpty { name }
}

data class OpenConnectEndpointStatus(
    val tag: String = "",
    val state: String = "",
    val stateText: String = "",
    val error: String = "",
    val tunnelInfo: OpenConnectTunnelInfo? = null,
    val authChallenge: OpenConnectAuthChallenge? = null,
)

data class OpenConnectTunnelInfo(
    val server: String = "",
    val flavor: String = "",
    val transport: String = "",
    val ipv4: List<String> = emptyList(),
    val ipv6: List<String> = emptyList(),
    val dns: List<String> = emptyList(),
    val mtu: Int = 0,
    val connectedSince: Long = 0L,
)

data class OpenVPNEndpointStatus(
    val tag: String = "",
    val state: String = "",
    val stateText: String = "",
    val error: String = "",
    val tunnelInfo: OpenVPNTunnelInfo? = null,
    val challenge: OpenVPNChallenge? = null,
)

data class OpenVPNTunnelInfo(
    val server: String = "",
    val network: String = "",
    val cipher: String = "",
    val ipv4: List<String> = emptyList(),
    val ipv6: List<String> = emptyList(),
    val dns: List<String> = emptyList(),
    val mtu: Int = 0,
    val connectedSince: Long = 0L,
)

data class NetworkInterfaceInfo(
    val name: String,
    val addresses: List<String>,
)

data class ConnectionItem(
    val id: String,
    val host: String,
    val destinationPort: String,
    val network: String,
    val type: String,
    val rule: String,
    val rulePayload: String = "",
    val chains: List<String>,
    val upload: Long,
    val download: Long,
    val start: String,
    val uploadSpeed: Long = 0,
    val downloadSpeed: Long = 0,
    val sourceIP: String = "",
    val sourcePort: String = "",
    val destinationIP: String = "",
    val process: String = "",
    val processPath: String = "",
    val uid: Int = -1,
    val isClosed: Boolean = false,
    val closedAt: String = "",
    val inbound: String = "",
    val protocol: String = "",
    val inboundType: String = "",
    val ipVersion: Int? = null,
    val outbound: String = "",
    val outboundType: String = "",
    val src: String = "",
    val dst: String = "",
    val processes: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
    val closedAtMillis: Long = 0L,
) {
    val inboundLabel: String
        get() = formatBound(inbound, inboundType.ifEmpty { type })

    val outboundLabel: String
        get() = formatBound(outbound, outboundType)

    val matchedRuleOrFinal: String
        get() = when {
            rulePayload.isNotBlank() && rule.isNotBlank() -> "$rule / $rulePayload"
            rulePayload.isNotBlank() -> rulePayload
            rule.isNotBlank() -> rule
            else -> "final"
        }

    val effectiveSrc: String
        get() = src.ifEmpty {
            if (sourcePort.isNotEmpty()) "$sourceIP:$sourcePort" else sourceIP
        }

    val effectiveDst: String
        get() = dst.ifEmpty {
            val base = destinationIP.ifEmpty { host }
            if (destinationPort.isNotEmpty()) "$base:$destinationPort" else base
        }

    val effectiveProcesses: List<String>
        get() = processes.ifEmpty {
            listOfNotNull(process.ifEmpty { null } ?: processPath.ifEmpty { null })
        }
}

data class ProxyGroupItem(
    val name: String,
    val type: String,
    val now: String,
    val all: List<String>,
    val delayMap: Map<String, Int> = emptyMap(),
    val fixed: String = "",
    val smartInfoMap: Map<String, String> = emptyMap(),
    val selectable: Boolean = true,
    val itemTypes: Map<String, String> = emptyMap(),
)

data class ExitIPInfo(
    val ip: String? = null,
    val countryCode: String = "",
    val country: String = "",
    val city: String = "",
    val error: String? = null,
    val isLoading: Boolean = false,
)

object DashboardDaemonClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    private val shortHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .build()

    private val delayTestClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    val proxyDelayCache = ConcurrentHashMap<String, Int>()

    val tailscaleEndpoints = MutableStateFlow<List<TailscaleEndpointStatus>>(emptyList())
    val vpnEndpoints = MutableStateFlow<List<VpnEndpointStatus>>(emptyList())
    val openConnectEndpoints = MutableStateFlow<List<OpenConnectEndpointStatus>>(emptyList())
    val openVPNEndpoints = MutableStateFlow<List<OpenVPNEndpointStatus>>(emptyList())
    val liveUploadSpeed = MutableStateFlow(0L)
    val liveDownloadSpeed = MutableStateFlow(0L)
    val memoryInUse = MutableStateFlow(0L)
    val memoryOS = MutableStateFlow(0L)
    val goroutinesCount = MutableStateFlow(0)
    val activeConnections = MutableStateFlow<List<ConnectionItem>>(emptyList())
    val closedConnections = MutableStateFlow<List<ConnectionItem>>(emptyList())
    val allConnections = MutableStateFlow<List<ConnectionItem>>(emptyList())
    val proxyGroups = MutableStateFlow<List<ProxyGroupItem>>(emptyList())
    val groupTestProgress = MutableStateFlow<Map<String, Pair<Int, Int>>>(emptyMap())

    val exitIPState = MutableStateFlow(ExitIPInfo())
    val clashModes = MutableStateFlow<List<String>>(emptyList())
    val clashMode = MutableStateFlow("")

    val speedStats = MutableStateFlow(SpeedDisplayData())
    val proxySpeedHistory = MutableStateFlow<List<Float>>(emptyList())
    val directSpeedHistory = MutableStateFlow<List<Float>>(emptyList())

    private val proxyHistoryList = mutableListOf<Float>()
    private val directHistoryList = mutableListOf<Float>()
    private val progressLock = Any()
    private val groupsLock = Any()
    private var daemonGroupsCache: List<DaemonGroupPayload> = emptyList()
    private var daemonOutboundsCache: List<DaemonGroupItemPayload> = emptyList()

    private var pollJob: Job? = null
    private var activePollingScope: CoroutineScope? = null
    private val clientScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var tailscaleCall: Call? = null
    private var vpnCall: Call? = null
    private var openConnectCall: Call? = null
    private var openVPNCall: Call? = null
    private var clashModeCall: Call? = null
    private var connectionsCall: Call? = null
    private var statusCall: Call? = null
    private var groupsCall: Call? = null
    private var outboundsCall: Call? = null

    fun onSpeedUpdate(stats: SpeedDisplayData) {
        speedStats.value = stats
        val proxyRate = (stats.txRateProxy + stats.rxRateProxy).toFloat()
        val directRate = (stats.txRateDirect + stats.rxRateDirect).toFloat()

        synchronized(proxyHistoryList) {
            proxyHistoryList.add(proxyRate)
            if (proxyHistoryList.size > 30) proxyHistoryList.removeAt(0)
            proxySpeedHistory.value = proxyHistoryList.toList()
        }
        synchronized(directHistoryList) {
            directHistoryList.add(directRate)
            if (directHistoryList.size > 30) directHistoryList.removeAt(0)
            directSpeedHistory.value = directHistoryList.toList()
        }
    }

    fun startPolling(scope: CoroutineScope) {
        activePollingScope = scope
        restartPollingIfConnected(scope)
    }

    fun onServiceStateChanged(connected: Boolean) {
        OutboundNameResolver.clear()
        if (!connected) {
            cancelPollingJobsOnly()
            resetDisconnectedState()
        } else {
            val scope = activePollingScope ?: return
            if (pollJob?.isActive != true) {
                restartPollingIfConnected(scope)
            }
        }
    }

    fun stopPolling() {
        activePollingScope = null
        cancelPollingJobsOnly()
    }

    private fun cancelPollingJobsOnly() {
        pollJob?.cancel()
        pollJob = null
        listOf(
            tailscaleCall,
            vpnCall,
            openConnectCall,
            openVPNCall,
            clashModeCall,
            connectionsCall,
            statusCall,
            groupsCall,
            outboundsCall,
        ).forEach {
            try {
                it?.cancel()
            } catch (_: Exception) {}
        }
        tailscaleCall = null
        vpnCall = null
        openConnectCall = null
        openVPNCall = null
        clashModeCall = null
        connectionsCall = null
        statusCall = null
        groupsCall = null
        outboundsCall = null
    }

    private fun resetDisconnectedState() {
        tailscaleEndpoints.value = emptyList()
        runCatching {
            io.nekohasekai.sagernet.bg.TailscaleNotificationWatcher.clearAll(
                io.nekohasekai.sagernet.SagerNet.application
            )
        }
        vpnEndpoints.value = emptyList()
        runCatching {
            io.nekohasekai.sagernet.bg.VpnAuthNotificationWatcher.clearAll(
                io.nekohasekai.sagernet.SagerNet.application
            )
        }
        openConnectEndpoints.value = emptyList()
        openVPNEndpoints.value = emptyList()
        liveUploadSpeed.value = 0L
        liveDownloadSpeed.value = 0L
        clashModes.value = emptyList()
        clashMode.value = ""
        connectionTracker.clear()
        synchronized(activeConnectionCache) {
            activeConnectionCache.clear()
            closedConnectionCache.clear()
        }
        prevHttpConns = emptyMap()
        activeConnections.value = emptyList()
        closedConnections.value = emptyList()
        allConnections.value = emptyList()
        synchronized(groupsLock) {
            daemonGroupsCache = emptyList()
            daemonOutboundsCache = emptyList()
        }
        proxyDelayCache.clear()
        synchronized(progressLock) {
            groupTestProgress.value = emptyMap()
        }
        proxyGroups.value = emptyList()
        memoryInUse.value = 0L
        memoryOS.value = 0L
        goroutinesCount.value = 0
        speedStats.value = SpeedDisplayData()
        synchronized(proxyHistoryList) {
            proxyHistoryList.clear()
            proxySpeedHistory.value = emptyList()
        }
        synchronized(directHistoryList) {
            directHistoryList.clear()
            directSpeedHistory.value = emptyList()
        }
        exitIPState.value = ExitIPInfo()
    }

    private fun restartPollingIfConnected(scope: CoroutineScope) {
        cancelPollingJobsOnly()
        if (!DataStore.serviceState.connected) {
            resetDisconnectedState()
            return
        }
        pollJob = scope.launch(Dispatchers.IO) {
            launch { subscribeTailscaleLoop() }
            launch { subscribeVpnStatusLoop() }
            launch { subscribeStatusLoop() }
            launch { subscribeConnectionsLoop() }
            launch { subscribeGroupsLoop() }
            launch { subscribeOutboundsLoop() }
            launch { subscribeClashModeLoop() }
            launch { detectExitIP() }
        }
    }

    private suspend fun streamGrpcWebLoop(
        methodPath: String,
        requestFrame: ByteArray = DaemonProto.EMPTY_GRPC_WEB_FRAME,
        assignCall: (Call?) -> Unit,
        onDataFrame: (ByteArray) -> Unit,
        onStreamUnavailable: (suspend () -> Unit)? = null,
    ) {
        while (currentCoroutineContext().isActive && DataStore.serviceState.connected) {
            val port = DataStore.effectiveDashboardPort()
            if (port <= 0) {
                if (onStreamUnavailable != null) {
                    onStreamUnavailable()
                } else {
                    delay(2000)
                }
                continue
            }
            val url = "http://127.0.0.1:$port/$methodPath"
            var unavailable = false
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(requestFrame.toRequestBody("application/grpc-web".toMediaType()))
                    .header("Content-Type", "application/grpc-web")
                    .header("X-Grpc-Web", "1")
                    .build()

                val call = httpClient.newCall(request)
                assignCall(call)
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        unavailable = true
                        return@use
                    }
                    val stream = response.body?.byteStream() ?: return@use
                    val dis = DataInputStream(stream)
                    while (currentCoroutineContext().isActive && DataStore.serviceState.connected) {
                        val flag = dis.read()
                        if (flag == -1) break
                        val length = dis.readInt()
                        if (length < 0 || length > 10 * 1024 * 1024) break
                        val buffer = ByteArray(length)
                        dis.readFully(buffer)
                        if (!currentCoroutineContext().isActive || !DataStore.serviceState.connected) break
                        if (flag == 0) {
                            onDataFrame(buffer)
                        }
                    }
                }
            } catch (_: Exception) {
                unavailable = true
            } finally {
                assignCall(null)
            }
            if (!currentCoroutineContext().isActive || !DataStore.serviceState.connected) break
            if (unavailable && onStreamUnavailable != null) {
                onStreamUnavailable()
            } else {
                delay(2000)
            }
        }
    }

    private suspend fun subscribeTailscaleLoop() {
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeTailscaleStatus",
            assignCall = { tailscaleCall = it },
            onDataFrame = { buffer ->
                try {
                    val endpoints = parseTailscaleStatusUpdate(buffer)
                    tailscaleEndpoints.value = endpoints
                    runCatching {
                        io.nekohasekai.sagernet.bg.TailscaleNotificationWatcher.onEndpointsUpdated(
                            io.nekohasekai.sagernet.SagerNet.application,
                            endpoints,
                        )
                    }
                } catch (e: Exception) {
                    Logs.w("Failed to parse tailscale status: ${e.message}")
                }
            },
        )
    }

    private suspend fun subscribeVpnStatusLoop() {
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeVPNStatus",
            assignCall = { vpnCall = it },
            onDataFrame = { buffer ->
                try {
                    val endpoints = DaemonProto.parseVpnStatusUpdate(buffer)
                    vpnEndpoints.value = endpoints
                    runCatching {
                        io.nekohasekai.sagernet.bg.VpnAuthNotificationWatcher.onEndpointsUpdated(
                            io.nekohasekai.sagernet.SagerNet.application,
                            endpoints,
                        )
                    }
                } catch (e: Exception) {
                    Logs.w("Failed to parse VPN status: ${e.message}")
                }
            },
        )
    }

    private suspend fun subscribeOpenConnectLoop() {
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeOpenConnectStatus",
            assignCall = { openConnectCall = it },
            onDataFrame = { buffer ->
                try {
                    openConnectEndpoints.value = parseOpenConnectStatusUpdate(buffer)
                } catch (e: Exception) {
                    Logs.w("Failed to parse OpenConnect status: ${e.message}")
                }
            },
        )
    }

    private suspend fun subscribeOpenVPNLoop() {
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeOpenVPNStatus",
            assignCall = { openVPNCall = it },
            onDataFrame = { buffer ->
                try {
                    openVPNEndpoints.value = parseOpenVPNStatusUpdate(buffer)
                } catch (e: Exception) {
                    Logs.w("Failed to parse OpenVPN status: ${e.message}")
                }
            },
        )
    }

    private suspend fun subscribeStatusLoop() {
        val requestFrame = DaemonProto.buildSubscribeStatusRequest(1000L)
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeStatus",
            requestFrame = requestFrame,
            assignCall = { statusCall = it },
            onDataFrame = { buffer ->
                try {
                    val status = DaemonProto.parseStatus(buffer)
                    applyDaemonStatus(status)
                } catch (e: Exception) {
                    Logs.w("Failed to parse daemon status: ${e.message}")
                }
            },
            onStreamUnavailable = {
                pollMemoryOnceHttpFallback()
                delay(2000)
            },
        )
    }

    internal fun applyDaemonStatus(status: DaemonStatusPayload) {
        if (status.memory > 0L) {
            memoryInUse.value = status.memory
        }
        if (status.goroutines > 0) {
            goroutinesCount.value = status.goroutines
        }
        if (status.trafficAvailable) {
            liveUploadSpeed.value = status.uplink.coerceAtLeast(0L)
            liveDownloadSpeed.value = status.downlink.coerceAtLeast(0L)
            val current = speedStats.value
            if (status.uplinkTotal > current.txTotal || status.downlinkTotal > current.rxTotal) {
                speedStats.value = current.copy(
                    txTotal = maxOf(current.txTotal, status.uplinkTotal),
                    rxTotal = maxOf(current.rxTotal, status.downlinkTotal),
                )
            }
        }
    }

    private fun pollMemoryOnceHttpFallback() {
        val port = DataStore.effectiveClashPort()
        if (port <= 0) return
        val memoryUrl = "http://127.0.0.1:$port/memory"
        try {
            val req = Request.Builder().url(memoryUrl).build()
            shortHttpClient.newCall(req).execute().use { resp ->
                val source = resp.body?.source() ?: return
                val line = source.readUtf8Line() ?: return
                if (line.isBlank()) return
                val json = JSONObject(line)
                val inuse = json.optLong("inuse", 0L)
                val oslimit = json.optLong("oslimit", 0L)
                if (inuse > 0L) memoryInUse.value = inuse
                if (oslimit > 0L) memoryOS.value = oslimit
            }
        } catch (_: Exception) {}
    }

    private suspend fun subscribeGroupsLoop() {
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeGroups",
            assignCall = { groupsCall = it },
            onDataFrame = { buffer ->
                try {
                    val groups = DaemonProto.parseGroups(buffer)
                    synchronized(groupsLock) {
                        daemonGroupsCache = groups
                    }
                    publishDaemonProxyGroups()
                } catch (e: Exception) {
                    Logs.w("Failed to parse daemon groups: ${e.message}")
                }
            },
            onStreamUnavailable = {
                if (DataStore.effectiveClashPort() > 0) {
                    pollProxiesOnce()
                }
                delay(3000)
            },
        )
    }

    private suspend fun subscribeOutboundsLoop() {
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeOutbounds",
            assignCall = { outboundsCall = it },
            onDataFrame = { buffer ->
                try {
                    val outbounds = DaemonProto.parseOutboundList(buffer)
                    synchronized(groupsLock) {
                        daemonOutboundsCache = outbounds
                    }
                    publishDaemonProxyGroups()
                } catch (e: Exception) {
                    Logs.w("Failed to parse daemon outbounds: ${e.message}")
                }
            },
        )
    }

    internal fun publishDaemonProxyGroups() {
        val (groups, outbounds) = synchronized(groupsLock) {
            daemonGroupsCache to daemonOutboundsCache
        }
        val mapped = buildProxyGroupsFromDaemon(groups, outbounds, proxyDelayCache)
        proxyGroups.value = mapped
    }

    internal fun buildProxyGroupsFromDaemon(
        groups: List<DaemonGroupPayload>,
        outbounds: List<DaemonGroupItemPayload>,
        delayCache: MutableMap<String, Int>,
    ): List<ProxyGroupItem> {
        for (o in outbounds) {
            if (o.urlTestDelay > 0) {
                delayCache[o.tag] = o.urlTestDelay
            }
        }
        val result = mutableListOf<ProxyGroupItem>()
        for (g in groups) {
            val all = mutableListOf<String>()
            val delayMap = mutableMapOf<String, Int>()
            val itemTypes = mutableMapOf<String, String>()
            for (item in g.items) {
                all.add(item.tag)
                if (item.type.isNotEmpty()) {
                    itemTypes[item.tag] = item.type
                }
                if (item.urlTestDelay > 0) {
                    delayMap[item.tag] = item.urlTestDelay
                    delayCache[item.tag] = item.urlTestDelay
                } else {
                    delayCache[item.tag]?.let { delayMap[item.tag] = it }
                }
            }
            result.add(
                ProxyGroupItem(
                    name = g.tag,
                    type = g.type,
                    now = g.selected,
                    all = all,
                    delayMap = delayMap,
                    selectable = g.selectable,
                    itemTypes = itemTypes,
                ),
            )
        }
        if (result.isEmpty() && outbounds.isNotEmpty()) {
            val visible = outbounds.filter { item ->
                val t = item.type.lowercase()
                t != "direct" && t != "block" && t != "dns"
            }
            if (visible.isNotEmpty()) {
                val delayMap = mutableMapOf<String, Int>()
                val itemTypes = mutableMapOf<String, String>()
                for (item in visible) {
                    if (item.type.isNotEmpty()) itemTypes[item.tag] = item.type
                    val d = if (item.urlTestDelay > 0) item.urlTestDelay else delayCache[item.tag] ?: 0
                    if (d > 0) delayMap[item.tag] = d
                }
                result.add(
                    ProxyGroupItem(
                        name = "All proxies",
                        type = "Outbounds",
                        now = visible.first().tag,
                        all = visible.map { it.tag },
                        delayMap = delayMap,
                        selectable = false,
                        itemTypes = itemTypes,
                    ),
                )
            }
        }
        return result
    }

    private val connectionTracker = DaemonConnectionTracker(intervalSeconds = 1.0, maxClosedConnections = 1000)
    private val closedConnectionCache = ArrayDeque<ConnectionItem>()
    private val activeConnectionCache = mutableMapOf<String, ConnectionItem>()
    private var prevHttpConns = mapOf<String, Pair<Long, Long>>()

    private suspend fun subscribeConnectionsLoop() {
        val requestFrame = DaemonProto.buildSubscribeConnectionsRequest(1000L)
        streamGrpcWebLoop(
            methodPath = "daemon.StartedService/SubscribeConnections",
            requestFrame = requestFrame,
            assignCall = { connectionsCall = it },
            onDataFrame = { buffer ->
                try {
                    val events = DaemonProto.parseConnectionEvents(buffer)
                    val updated = connectionTracker.apply(events)
                    if (updated != null) {
                        publishTrackedConnections(updated)
                    }
                } catch (e: Exception) {
                    Logs.w("Failed to parse connections stream: ${e.message}")
                }
            },
            onStreamUnavailable = {
                pollConnectionsOnceHttp()
                delay(1500)
            },
        )
    }

    private fun publishTrackedConnections(all: List<ConnectionItem>) {
        val active = all.filter { !it.isClosed }
        val closed = all.filter { it.isClosed }.asReversed()
        activeConnections.value = active
        closedConnections.value = closed
        allConnections.value = active + closed
        val totalUp = all.sumOf { it.upload }
        val totalDown = all.sumOf { it.download }
        val current = speedStats.value
        if (totalUp > current.txTotal || totalDown > current.rxTotal) {
            speedStats.value = current.copy(
                txTotal = maxOf(current.txTotal, totalUp),
                rxTotal = maxOf(current.rxTotal, totalDown),
            )
        }
    }

    private fun pollConnectionsOnceHttp() {
        val port = DataStore.effectiveClashPort()
        val url = "http://127.0.0.1:$port/connections"
        try {
            val req = Request.Builder().url(url).build()
            shortHttpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string() ?: return
                val root = JSONObject(text)
                val uploadTotal = root.optLong("uploadTotal", 0L)
                val downloadTotal = root.optLong("downloadTotal", 0L)
                if (uploadTotal > 0L || downloadTotal > 0L) {
                    val current = speedStats.value
                    if (uploadTotal >= current.txTotal || downloadTotal >= current.rxTotal) {
                        speedStats.value = current.copy(txTotal = uploadTotal, rxTotal = downloadTotal)
                    }
                }
                val arr = root.optJSONArray("connections")
                val list = mutableListOf<ConnectionItem>()
                val newPrev = mutableMapOf<String, Pair<Long, Long>>()
                val currentActiveIds = mutableSetOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val c = arr.getJSONObject(i)
                        val id = c.optString("id")
                        currentActiveIds.add(id)
                        val metadata = c.optJSONObject("metadata")
                        val host = metadata?.optString("host").orEmpty()
                        val dPort = metadata?.optString("destinationPort").orEmpty()
                        val net = metadata?.optString("network").orEmpty()
                        val type = metadata?.optString("type").orEmpty()
                        val sourceIP = metadata?.optString("sourceIP").orEmpty()
                        val sourcePort = metadata?.optString("sourcePort").orEmpty()
                        val destinationIP = metadata?.optString("destinationIP").orEmpty()
                        val process = metadata?.optString("process").orEmpty()
                        val processPath = metadata?.optString("processPath").orEmpty()
                        val uidFromMeta = metadata?.optInt("uid", -1) ?: -1
                        val uidRegex = "\\((\\d+)\\)".toRegex().find(processPath)
                        val uid = if (uidFromMeta >= 0) uidFromMeta else uidRegex?.groupValues?.get(1)?.toIntOrNull() ?: -1
                        val inbound = metadata?.optString("inbound")?.ifBlank { type } ?: type
                        val protocol = metadata?.optString("protocol").orEmpty()
                        val rule = c.optString("rule")
                        val rulePayload = c.optString("rulePayload")
                        val chainsArr = c.optJSONArray("chains")
                        val chains = mutableListOf<String>()
                        if (chainsArr != null) {
                            for (j in 0 until chainsArr.length()) {
                                chains.add(chainsArr.getString(j))
                            }
                        }
                        val upload = c.optLong("upload")
                        val download = c.optLong("download")
                        val start = c.optString("start")

                        val prev = prevHttpConns[id]
                        val uSpeed = if (prev != null) (upload - prev.first).coerceAtLeast(0) else 0L
                        val dSpeed = if (prev != null) (download - prev.second).coerceAtLeast(0) else 0L
                        newPrev[id] = upload to download

                        val srcFull = if (sourcePort.isNotEmpty()) "$sourceIP:$sourcePort" else sourceIP
                        val dstFull = if (dPort.isNotEmpty()) "$destinationIP:$dPort" else destinationIP
                        val procList = listOfNotNull(process.ifEmpty { null } ?: processPath.ifEmpty { null })
                        val item = ConnectionItem(
                            id = id,
                            host = host,
                            destinationPort = dPort,
                            network = net,
                            type = type,
                            rule = rule,
                            rulePayload = rulePayload,
                            chains = chains.asReversed(),
                            upload = upload,
                            download = download,
                            start = start,
                            uploadSpeed = uSpeed,
                            downloadSpeed = dSpeed,
                            sourceIP = sourceIP,
                            sourcePort = sourcePort,
                            destinationIP = destinationIP,
                            process = process,
                            processPath = processPath,
                            uid = uid,
                            isClosed = false,
                            closedAt = "",
                            inbound = inbound,
                            protocol = protocol,
                            inboundType = type,
                            outbound = chains.firstOrNull().orEmpty(),
                            src = srcFull,
                            dst = dstFull,
                            processes = procList,
                        )
                        list.add(item)
                        synchronized(activeConnectionCache) {
                            activeConnectionCache[id] = item
                        }
                    }
                }

                val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                val activeSnapshot: List<ConnectionItem>
                val closedSnapshot: List<ConnectionItem>
                synchronized(activeConnectionCache) {
                    val nowClosedIds = activeConnectionCache.keys - currentActiveIds
                    for (closedId in nowClosedIds) {
                        val old = activeConnectionCache.remove(closedId) ?: continue
                        closedConnectionCache.addFirst(
                            old.copy(
                                isClosed = true,
                                closedAt = timeStr,
                                uploadSpeed = 0,
                                downloadSpeed = 0,
                            )
                        )
                    }
                    while (closedConnectionCache.size > 100) {
                        closedConnectionCache.removeLast()
                    }
                    activeSnapshot = list
                    closedSnapshot = closedConnectionCache.toList()
                }

                prevHttpConns = newPrev
                activeConnections.value = activeSnapshot
                closedConnections.value = closedSnapshot
                allConnections.value = activeSnapshot + closedSnapshot
            }
        } catch (_: Exception) {}
    }

    suspend fun pollProxiesOnce() = withContext(Dispatchers.IO) {
        val port = DataStore.effectiveClashPort()
        if (port <= 0) return@withContext
        val url = "http://127.0.0.1:$port/proxies"
        try {
            val req = Request.Builder().url(url).build()
            shortHttpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string()
                if (text != null) {
                    val root = JSONObject(text)
                    val proxies = root.optJSONObject("proxies")
                    val list = mutableListOf<ProxyGroupItem>()
                    if (proxies != null) {
                        val keys = proxies.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val p = proxies.getJSONObject(key)
                            val type = p.optString("type")
                            if (type == "Selector" || type == "URLTest" || type == "Fallback") {
                                val now = p.optString("now")
                                val fixed = p.optString("fixed", "")
                                val allArr = p.optJSONArray("all")
                                val all = mutableListOf<String>()
                                if (allArr != null) {
                                    for (i in 0 until allArr.length()) {
                                        all.add(allArr.getString(i))
                                    }
                                }
                                val delayMap = mutableMapOf<String, Int>()
                                delayMap.putAll(proxyDelayCache)
                                val smartInfoMap = mutableMapOf<String, String>()
                                for (item in all) {
                                    val itemObj = proxies.optJSONObject(item)
                                    val smartRank = itemObj?.optString("smartRank", "").orEmpty()
                                    val smartWeight = if (itemObj?.has("smartWeight") == true) itemObj.optDouble("smartWeight") else null
                                    val smartParts = mutableListOf<String>()
                                    if (smartRank.isNotBlank()) {
                                        val rankLabel = when (smartRank) {
                                            "MostUsed" -> "常用"
                                            "OccasionalUsed" -> "偶用"
                                            "RarelyUsed" -> "少用"
                                            else -> smartRank
                                        }
                                        smartParts.add(rankLabel)
                                    }
                                    if (smartWeight != null && smartWeight.isFinite() && smartWeight > 0.0) {
                                        val scaled = kotlin.math.round(smartWeight * 100) / 100.0
                                        smartParts.add(scaled.toString())
                                    }
                                    if (smartParts.isNotEmpty()) {
                                        smartInfoMap[item] = smartParts.joinToString(" · ")
                                    }

                                    val hist = itemObj?.optJSONArray("history")
                                    if (hist != null && hist.length() > 0) {
                                        val last = hist.getJSONObject(hist.length() - 1)
                                        val delay = last.optInt("delay", 0)
                                        if (delay > 0) {
                                            delayMap[item] = delay
                                            proxyDelayCache[item] = delay
                                        }
                                    }
                                }
                                list.add(
                                    ProxyGroupItem(
                                        name = key,
                                        type = type,
                                        now = now,
                                        all = all,
                                        delayMap = delayMap,
                                        fixed = fixed,
                                        smartInfoMap = smartInfoMap,
                                        selectable = type.equals("Selector", ignoreCase = true),
                                    )
                                )
                            }
                        }
                    }
                    proxyGroups.value = list
                }
            }
        } catch (_: Exception) {}
    }

    private suspend fun subscribeClashModeLoop() {
        while (currentCoroutineContext().isActive && DataStore.serviceState.connected) {
            val loaded = fetchClashMode()
            if (!loaded) {
                delay(1000)
                continue
            }
            var streamFailed = false
            val port = DataStore.effectiveDashboardPort()
            val url = "http://127.0.0.1:$port/daemon.StartedService/SubscribeClashMode"
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(DaemonProto.EMPTY_GRPC_WEB_FRAME.toRequestBody("application/grpc-web".toMediaType()))
                    .header("Content-Type", "application/grpc-web")
                    .header("X-Grpc-Web", "1")
                    .build()
                val call = httpClient.newCall(request)
                clashModeCall = call
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        streamFailed = true
                        return@use
                    }
                    val stream = response.body?.byteStream() ?: return@use
                    val dis = DataInputStream(stream)
                    while (currentCoroutineContext().isActive && DataStore.serviceState.connected) {
                        val flag = dis.read()
                        if (flag == -1) break
                        val length = dis.readInt()
                        if (length < 0 || length > 1024 * 1024) break
                        val buffer = ByteArray(length)
                        dis.readFully(buffer)
                        if (!currentCoroutineContext().isActive || !DataStore.serviceState.connected) break
                        if (flag == 0) {
                            val m = DaemonProto.parseClashMode(buffer)
                            if (m.isNotEmpty()) {
                                clashMode.value = m
                                DataStore.clashMode = m
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                streamFailed = true
            } finally {
                clashModeCall = null
            }
            if (!currentCoroutineContext().isActive || !DataStore.serviceState.connected) break
            delay(if (streamFailed) 2000 else 1000)
        }
    }

    private suspend fun fetchClashMode(): Boolean {
        if (!DataStore.serviceState.connected) {
            clashModes.value = emptyList()
            clashMode.value = ""
            return false
        }

        // 1. Primary: sing-box gRPC StartedService.GetClashModeStatus (exact parity with husi)
        if (DataStore.enableNativeDashboard) {
            val port = DataStore.effectiveDashboardPort()
            val url = "http://127.0.0.1:$port/daemon.StartedService/GetClashModeStatus"
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(DaemonProto.EMPTY_GRPC_WEB_FRAME.toRequestBody("application/grpc-web".toMediaType()))
                    .header("Content-Type", "application/grpc-web")
                    .header("X-Grpc-Web", "1")
                    .build()
                shortHttpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val stream = resp.body?.byteStream()
                        if (stream != null) {
                            val dis = DataInputStream(stream)
                            val flag = dis.read()
                            if (flag != -1) {
                                val len = dis.readInt()
                                if (len in 0..1024 * 1024) {
                                    val buf = ByteArray(len)
                                    dis.readFully(buf)
                                    val status = DaemonProto.parseClashModeStatus(buf)
                                    clashModes.value = status.modeList
                                    clashMode.value = status.currentMode
                                    if (status.currentMode.isNotEmpty()) {
                                        DataStore.clashMode = status.currentMode
                                    }
                                    return true
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        // 2. Fallback: sing-box Clash API GET /configs (mode-list & mode)
        try {
            val clashUrl = "http://127.0.0.1:${DataStore.effectiveClashPort()}/configs"
            val req = Request.Builder().url(clashUrl).build()
            shortHttpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string()
                if (resp.isSuccessful && !text.isNullOrBlank()) {
                    val json = JSONObject(text)
                    val modeListArr = json.optJSONArray("mode-list")
                    val modes = buildList {
                        if (modeListArr != null) {
                            for (i in 0 until modeListArr.length()) {
                                val item = modeListArr.optString(i)
                                if (item.isNotBlank()) add(item)
                            }
                        }
                    }
                    val current = json.optString("mode")
                    clashModes.value = modes
                    clashMode.value = current
                    if (current.isNotEmpty()) {
                        DataStore.clashMode = current
                    }
                    return true
                }
            }
        } catch (_: Exception) {}

        return false
    }

    suspend fun setClashMode(mode: String): Boolean = withContext(Dispatchers.IO) {
        if (!DataStore.serviceState.connected) return@withContext false
        var success = false

        // 1. Primary: native daemon StartedService.SetClashMode (exact parity with husi)
        if (DataStore.enableNativeDashboard) {
            val port = DataStore.effectiveDashboardPort()
            val url = "http://127.0.0.1:$port/daemon.StartedService/SetClashMode"
            try {
                val frame = DaemonProto.buildSetClashModeRequest(mode)
                val request = Request.Builder()
                    .url(url)
                    .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                    .header("Content-Type", "application/grpc-web")
                    .header("X-Grpc-Web", "1")
                    .build()
                shortHttpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        success = true
                    }
                }
            } catch (_: Exception) {}
        }

        // 2. Fallback: sing-box Clash API PATCH /configs
        if (!success) {
            try {
                val clashUrl = "http://127.0.0.1:${DataStore.effectiveClashPort()}/configs"
                val json = JSONObject().put("mode", mode).toString()
                val req = Request.Builder()
                    .url(clashUrl)
                    .patch(json.toRequestBody("application/json".toMediaType()))
                    .build()
                shortHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        success = true
                    }
                }
            } catch (_: Exception) {}
        }

        if (success) {
            clashMode.value = mode
            DataStore.clashMode = mode
            clientScope.launch {
                delay(300)
                detectExitIP()
            }
        }

        success
    }

    private fun createProxyClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
        try {
            val port = DataStore.mixedPort
            if (port in 1..65535) {
                builder.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port)))
            }
        } catch (_: Exception) {}
        return builder.build()
    }

    suspend fun detectExitIP() = withContext(Dispatchers.IO) {
        exitIPState.value = exitIPState.value.copy(isLoading = true, error = null)

        val parsers = listOf<(String) -> ExitIPInfo?>(
            // 1. api.ip.sb (HTTPS - includes geo info)
            { body ->
                try {
                    val j = JSONObject(body)
                    val ip = j.optString("ip")
                    if (ip.isNotBlank()) {
                        val country = j.optString("country")
                        val code = j.optString("country_code")
                        val city = j.optString("city")
                        ExitIPInfo(ip = ip, countryCode = code, country = country, city = city, isLoading = false)
                    } else null
                } catch (_: Exception) { null }
            },
            // 2. ipify (fast, HTTPS, works reliably through SOCKS5)
            { body ->
                try {
                    val ip = JSONObject(body).optString("ip")
                    if (ip.isNotBlank()) {
                        ExitIPInfo(ip = ip, isLoading = false)
                    } else null
                } catch (_: Exception) { null }
            },
            // 3. api.myip.com (HTTPS)
            { body ->
                try {
                    val j = JSONObject(body)
                    val ip = j.optString("ip")
                    if (ip.isNotBlank()) {
                        val country = j.optString("country")
                        val code = j.optString("cc")
                        ExitIPInfo(ip = ip, countryCode = code, country = country, city = "", isLoading = false)
                    } else null
                } catch (_: Exception) { null }
            },
            // 4. ipapi.co (HTTPS)
            { body ->
                try {
                    val j = JSONObject(body)
                    val ip = j.optString("ip")
                    if (ip.isNotBlank()) {
                        val country = j.optString("country_name")
                        val code = j.optString("country_code")
                        val city = j.optString("city")
                        ExitIPInfo(ip = ip, countryCode = code, country = country, city = city, isLoading = false)
                    } else null
                } catch (_: Exception) { null }
            }
        )

        val urls = listOf(
            "https://api.ip.sb/geoip",
            "https://api.ipify.org?format=json",
            "https://api.myip.com",
            "https://ipapi.co/json/"
        )

        val currentMode = clashMode.value.lowercase()
        // If mode is Direct, try direct connection first; if Global or Rule, try SOCKS5 proxy first
        val clients = if (currentMode == "direct") {
            listOf(shortHttpClient, createProxyClient())
        } else {
            listOf(createProxyClient(), shortHttpClient)
        }
        for (client in clients) {
            for (i in urls.indices) {
                val url = urls[i]
                val parser = parsers[i]
                try {
                    val req = Request.Builder().url(url).build()
                    client.newCall(req).execute().use { resp ->
                        val text = resp.body?.string()
                        if (resp.isSuccessful && !text.isNullOrBlank()) {
                            val parsed = parser(text)
                            if (parsed != null && !parsed.ip.isNullOrBlank()) {
                                exitIPState.value = parsed
                                return@withContext
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        exitIPState.value = exitIPState.value.copy(isLoading = false, error = "检测失败")
    }

    suspend fun closeAllConnections(): Boolean = withContext(Dispatchers.IO) {
        if (DataStore.enableNativeDashboard) {
            val port = DataStore.effectiveDashboardPort()
            try {
                val request = Request.Builder()
                    .url("http://127.0.0.1:$port/daemon.StartedService/CloseAllConnections")
                    .post(DaemonProto.EMPTY_GRPC_WEB_FRAME.toRequestBody("application/grpc-web".toMediaType()))
                    .header("Content-Type", "application/grpc-web")
                    .header("X-Grpc-Web", "1")
                    .build()
                shortHttpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) return@withContext true
                }
            } catch (_: Exception) {}
        }
        val port = DataStore.effectiveClashPort()
        val url = "http://127.0.0.1:$port/connections"
        try {
            val req = Request.Builder().url(url).delete().build()
            shortHttpClient.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun closeConnection(id: String): Boolean = withContext(Dispatchers.IO) {
        if (DataStore.enableNativeDashboard) {
            val port = DataStore.effectiveDashboardPort()
            try {
                val frame = DaemonProto.buildCloseConnectionRequest(id)
                val request = Request.Builder()
                    .url("http://127.0.0.1:$port/daemon.StartedService/CloseConnection")
                    .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                    .header("Content-Type", "application/grpc-web")
                    .header("X-Grpc-Web", "1")
                    .build()
                shortHttpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) return@withContext true
                }
            } catch (_: Exception) {}
        }
        val port = DataStore.effectiveClashPort()
        val url = "http://127.0.0.1:$port/connections/$id"
        try {
            val req = Request.Builder().url(url).delete().build()
            shortHttpClient.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun selectProxy(groupName: String, outboundName: String): Boolean = selectOutbound(groupName, outboundName)
    suspend fun testGroupDelay(groupName: String): Boolean = triggerGroupDelayTest(groupName)
    suspend fun testProxyDelay(proxyName: String): Int = triggerSingleProxyTest(proxyName)

    suspend fun selectOutbound(groupName: String, outboundName: String): Boolean = withContext(Dispatchers.IO) {
        // 1. Primary: sing-box daemon.StartedService/SelectOutbound (works without Clash API)
        if (DataStore.enableNativeDashboard) {
            val dashPort = DataStore.effectiveDashboardPort()
            if (dashPort > 0) {
                try {
                    val frame = DaemonProto.buildSelectOutboundRequest(groupName, outboundName)
                    val request = Request.Builder()
                        .url("http://127.0.0.1:$dashPort/daemon.StartedService/SelectOutbound")
                        .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                        .header("Content-Type", "application/grpc-web")
                        .header("X-Grpc-Web", "1")
                        .build()
                    shortHttpClient.newCall(request).execute().use { resp ->
                        if (resp.isSuccessful) {
                            clientScope.launch {
                                delay(300)
                                detectExitIP()
                            }
                            return@withContext true
                        }
                    }
                } catch (_: Exception) {}
            }
        }
        // 2. Fallback: Clash HTTP API
        val port = DataStore.effectiveClashPort()
        if (port <= 0) return@withContext false
        val encodedGroup = java.net.URLEncoder.encode(groupName, "UTF-8")
        val url = "http://127.0.0.1:$port/proxies/$encodedGroup"
        try {
            val json = JSONObject().put("name", outboundName)
            val body = json.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url(url).put(body).build()
            shortHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    pollProxiesOnce()
                    clientScope.launch {
                        delay(300)
                        detectExitIP()
                    }
                    true
                } else false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun clearFixedProxy(groupName: String): Boolean = withContext(Dispatchers.IO) {
        val port = DataStore.effectiveClashPort()
        if (port <= 0) return@withContext false
        val encoded = java.net.URLEncoder.encode(groupName, "UTF-8")
        try {
            val req1 = Request.Builder().url("http://127.0.0.1:$port/proxies/$encoded/fixed").delete().build()
            val ok1 = shortHttpClient.newCall(req1).execute().use { it.isSuccessful }
            if (ok1) {
                pollProxiesOnce()
                return@withContext true
            }
            val req2 = Request.Builder().url("http://127.0.0.1:$port/group/$encoded/clearFixed").put("{}".toRequestBody("application/json".toMediaType())).build()
            val ok2 = shortHttpClient.newCall(req2).execute().use { it.isSuccessful }
            pollProxiesOnce()
            ok2
        } catch (_: Exception) {
            false
        }
    }

    private fun invokeDaemonUrlTest(outboundTag: String): Boolean {
        if (!DataStore.enableNativeDashboard) return false
        val dashPort = DataStore.effectiveDashboardPort()
        if (dashPort <= 0) return false
        return try {
            val frame = DaemonProto.buildURLTestRequest(outboundTag)
            val request = Request.Builder()
                .url("http://127.0.0.1:$dashPort/daemon.StartedService/URLTest")
                .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                .header("Content-Type", "application/grpc-web")
                .header("X-Grpc-Web", "1")
                .build()
            delayTestClient.newCall(request).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun triggerGroupDelayTest(
        groupName: String,
        timeout: Int = 10000,
    ): Boolean = withContext(Dispatchers.IO) {
        val group = proxyGroups.value.find { it.name.equals(groupName, ignoreCase = true) }
        val isVirtualAll = groupName == "All proxies" && group?.type == "Outbounds"

        // 1. Primary: native daemon URLTest RPC for real sing-box groups
        if (!isVirtualAll && invokeDaemonUrlTest(groupName)) {
            return@withContext true
        }

        val targets = group?.all.orEmpty()
        val validTargets = targets.filter { tag ->
            !tag.equals("direct", ignoreCase = true) && !tag.equals("block", ignoreCase = true)
        }
        if (validTargets.isEmpty()) {
            pollProxiesOnce()
            return@withContext false
        }

        val total = validTargets.size
        var finished = 0
        synchronized(progressLock) {
            val currentProgress = groupTestProgress.value.toMutableMap()
            currentProgress[groupName] = Pair(0, total)
            groupTestProgress.value = currentProgress
        }

        val semaphore = Semaphore(10)
        coroutineScope {
            validTargets.map { targetProxy ->
                async {
                    semaphore.withPermit {
                        try {
                            triggerSingleProxyTest(targetProxy, timeout = timeout)
                        } finally {
                            synchronized(progressLock) {
                                finished++
                                val p = groupTestProgress.value.toMutableMap()
                                p[groupName] = Pair(finished, total)
                                groupTestProgress.value = p
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        synchronized(progressLock) {
            val p = groupTestProgress.value.toMutableMap()
            p.remove(groupName)
            groupTestProgress.value = p
        }
        updateProxyGroupsWithDelayCache()
        true
    }

    private fun getCandidateTestUrls(): List<String> {
        val list = mutableListOf<String>()
        val custom = DataStore.connectionTestURL.trim()
        if (custom.isNotBlank()) {
            val https = if (custom.startsWith("http://", ignoreCase = true)) {
                "https://" + custom.substring(7)
            } else if (!custom.startsWith("https://", ignoreCase = true)) {
                "https://$custom"
            } else custom
            list.add(https)
        }
        if (!list.contains("https://www.google.com/generate_204")) list.add("https://www.google.com/generate_204")
        if (!list.contains("https://cp.cloudflare.com/generate_204")) list.add("https://cp.cloudflare.com/generate_204")
        if (!list.contains("https://www.gstatic.com/generate_204")) list.add("https://www.gstatic.com/generate_204")
        return list
    }

    suspend fun triggerSingleProxyTest(
        proxyName: String,
        timeout: Int = 10000,
    ): Int = withContext(Dispatchers.IO) {
        // 1. Primary: native daemon URLTest RPC
        if (invokeDaemonUrlTest(proxyName)) {
            delay(250)
            val cached = proxyDelayCache[proxyName]
            if (cached != null && cached > 0) {
                return@withContext cached
            }
        }
        // 2. Fallback: Clash HTTP API
        val port = DataStore.effectiveClashPort()
        if (port <= 0) return@withContext proxyDelayCache[proxyName] ?: -1
        val encodedProxy = java.net.URLEncoder.encode(proxyName, "UTF-8")
        val candidateUrls = getCandidateTestUrls()

        for (candidateUrl in candidateUrls) {
            val encodedUrl = java.net.URLEncoder.encode(candidateUrl, "UTF-8")
            val testUrl = "http://127.0.0.1:$port/proxies/$encodedProxy/delay?url=$encodedUrl&timeout=$timeout"
            try {
                val req = Request.Builder().url(testUrl).build()
                delayTestClient.newCall(req).execute().use { resp ->
                    val text = resp.body?.string()
                    if (resp.isSuccessful && !text.isNullOrBlank()) {
                        val delay = JSONObject(text).optInt("delay", -1)
                        if (delay > 0) {
                            proxyDelayCache[proxyName] = delay
                            updateProxyGroupsWithDelayCache()
                            return@withContext delay
                        }
                    }
                }
            } catch (e: Exception) {
                Logs.w("triggerSingleProxyTest failed for $candidateUrl: ${e.message}")
            }
        }
        -1
    }

    private fun updateProxyGroupsWithDelayCache() {
        val current = proxyGroups.value
        if (current.isEmpty()) return
        val updated = current.map { group ->
            val mergedDelays = group.delayMap.toMutableMap()
            mergedDelays.putAll(proxyDelayCache)
            group.copy(delayMap = mergedDelays)
        }
        proxyGroups.value = updated
    }

    fun getLocalIPv4(): String? {
        return try {
            val connectivity = SagerNet.connectivity
            @Suppress("DEPRECATION")
            val networks = connectivity.allNetworks.toList().ifEmpty {
                connectivity.activeNetwork?.let(::listOf).orEmpty()
            }
            for (item in networks) {
                val linkProperties = connectivity.getLinkProperties(item) ?: continue
                for (la in linkProperties.linkAddresses) {
                    val addr = la.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun getLocalIPv6(): String? {
        return try {
            val connectivity = SagerNet.connectivity
            @Suppress("DEPRECATION")
            val networks = connectivity.allNetworks.toList().ifEmpty {
                connectivity.activeNetwork?.let(::listOf).orEmpty()
            }
            for (item in networks) {
                val linkProperties = connectivity.getLinkProperties(item) ?: continue
                for (la in linkProperties.linkAddresses) {
                    val addr = la.address
                    if (addr is Inet6Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        return addr.hostAddress?.substringBefore('%')
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun loadInterfaceAddresses(interfaceName: String): List<Pair<InetAddress, Short>> {
        for (i in 0 until 5) {
            val addresses = runCatching {
                NetworkInterface.getByName(interfaceName)?.interfaceAddresses?.map {
                    it.address to it.networkPrefixLength
                }
            }.getOrNull()?.filter { it.first != null }
            if (!addresses.isNullOrEmpty()) return addresses
            try { Thread.sleep(50) } catch (_: Exception) {}
        }
        return emptyList()
    }

    private fun findWifiInterfaceFallback(
        knownNames: MutableSet<String>,
    ): Pair<NetworkInterfaceInfo, List<InetAddress>>? {
        val networkInterfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull()
            ?: return null
        while (networkInterfaces.hasMoreElements()) {
            val netInterface = networkInterfaces.nextElement()
            val name = netInterface.name ?: continue
            val normalizedName = name.lowercase()
            if (!normalizedName.startsWith("wlan") && !normalizedName.startsWith("wifi")) continue
            val active = runCatching { netInterface.isUp && !netInterface.isLoopback }.getOrDefault(false)
            if (!active) continue
            if (!knownNames.add(name)) continue
            val addressPairs = loadInterfaceAddresses(name).ifEmpty {
                netInterface.interfaceAddresses.map { it.address to it.networkPrefixLength }
                    .filter { it.first != null }
            }
            if (addressPairs.isEmpty()) continue
            val hosts = addressPairs.map { it.first }
            val addresses = addressPairs.map { (address, prefix) ->
                val host = address.hostAddress?.substringBefore('%') ?: ""
                "$host/$prefix"
            }
            return NetworkInterfaceInfo(name = name, addresses = addresses) to hosts
        }
        return null
    }

    suspend fun getActiveNetworkInterfaces(): List<NetworkInterfaceInfo> = withContext(Dispatchers.IO) {
        try {
            val connectivity = SagerNet.connectivity
            @Suppress("DEPRECATION")
            val networks = connectivity.allNetworks.toList().ifEmpty {
                connectivity.activeNetwork?.let(::listOf).orEmpty()
            }
            if (networks.isEmpty()) return@withContext emptyList()

            val interfaces = mutableListOf<Pair<Int, Pair<NetworkInterfaceInfo, List<InetAddress>>>>()
            val knownNames = mutableSetOf<String>()

            for (item in networks) {
                val capabilities = connectivity.getNetworkCapabilities(item) ?: continue
                val linkProperties = connectivity.getLinkProperties(item) ?: continue
                val interfaceName = linkProperties.interfaceName ?: continue
                if (!knownNames.add(interfaceName)) continue

                val addressPairs = loadInterfaceAddresses(interfaceName).ifEmpty {
                    linkProperties.linkAddresses.map { linkAddress ->
                        linkAddress.address to linkAddress.prefixLength.toShort()
                    }
                }
                val hosts = addressPairs.map { it.first }
                val addresses = addressPairs.map { (address, prefix) ->
                    val host = address.hostAddress?.substringBefore('%') ?: ""
                    "$host/$prefix"
                }
                val priority = when {
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 0
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> 1
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> 3
                    else -> 2
                }
                interfaces += priority to (NetworkInterfaceInfo(
                    name = interfaceName,
                    addresses = addresses,
                ) to hosts)
            }

            if (interfaces.none { it.first == 0 }) {
                findWifiInterfaceFallback(knownNames)?.let { interfaces += 0 to it }
            }

            val sortedInterfaces = interfaces.sortedWith(
                compareBy<Pair<Int, Pair<NetworkInterfaceInfo, List<InetAddress>>>> { it.first }
                    .thenBy { it.second.first.name },
            )

            sortedInterfaces.map { it.second.first }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun setTailscaleExitNode(tag: String, exitNodeStableIdOrName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val port = DataStore.effectiveDashboardPort()
            val url = "http://127.0.0.1:$port/daemon.StartedService/SetTailscaleExitNode"
            val frame = DaemonProto.buildSetTailscaleExitNodeRequest(tag, exitNodeStableIdOrName)
            val request = Request.Builder()
                .url(url)
                .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                .header("Content-Type", "application/grpc-web")
                .header("X-Grpc-Web", "1")
                .build()

            shortHttpClient.newCall(request).execute().use { resp ->
                resp.isSuccessful
            }
        } catch (e: Exception) {
            Logs.e("Failed to set tailscale exit node", e)
            false
        }
    }

    suspend fun tailscaleLogout(tag: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val port = DataStore.effectiveDashboardPort()
            val url = "http://127.0.0.1:$port/daemon.StartedService/TailscaleLogout"
            val frame = DaemonProto.buildTailscaleLogoutRequest(tag)
            val request = Request.Builder()
                .url(url)
                .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                .header("Content-Type", "application/grpc-web")
                .header("X-Grpc-Web", "1")
                .build()
            shortHttpClient.newCall(request).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            Logs.e("Failed to logout tailscale", e)
            false
        }
    }

    suspend fun tailscaleReauthenticate(tag: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val port = DataStore.effectiveDashboardPort()
            val url = "http://127.0.0.1:$port/daemon.StartedService/TailscaleReauthenticate"
            val frame = DaemonProto.buildTailscaleReauthenticateRequest(tag)
            val request = Request.Builder()
                .url(url)
                .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                .header("Content-Type", "application/grpc-web")
                .header("X-Grpc-Web", "1")
                .build()
            shortHttpClient.newCall(request).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            Logs.e("Failed to reauthenticate tailscale", e)
            false
        }
    }

    fun startTailscalePing(tag: String, peerIP: String): Flow<TailscalePingResponsePayload> = flow {
        val port = DataStore.effectiveDashboardPort()
        val url = "http://127.0.0.1:$port/daemon.StartedService/StartTailscalePing"
        val frame = DaemonProto.buildTailscalePingRequest(tag, peerIP)
        val request = Request.Builder()
            .url(url)
            .post(frame.toRequestBody("application/grpc-web".toMediaType()))
            .header("Content-Type", "application/grpc-web")
            .header("X-Grpc-Web", "1")
            .build()

        val call = httpClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    emit(TailscalePingResponsePayload(error = "HTTP ${response.code}"))
                    return@use
                }
                val stream = response.body?.byteStream() ?: return@use
                val dis = DataInputStream(stream)
                while (currentCoroutineContext().isActive) {
                    val flag = dis.read()
                    if (flag == -1) break
                    val length = dis.readInt()
                    if (length < 0 || length > 10 * 1024 * 1024) break
                    val buffer = ByteArray(length)
                    dis.readFully(buffer)
                    if (flag == 0) {
                        emit(DaemonProto.parseTailscalePingResponse(buffer))
                    }
                }
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } finally {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun postGrpcWebUnary(methodPath: String, frame: ByteArray): Boolean = withContext(Dispatchers.IO) {
        val port = DataStore.effectiveDashboardPort()
        if (port <= 0) return@withContext false
        try {
            val request = Request.Builder()
                .url("http://127.0.0.1:$port/$methodPath")
                .post(frame.toRequestBody("application/grpc-web".toMediaType()))
                .header("Content-Type", "application/grpc-web")
                .header("X-Grpc-Web", "1")
                .build()
            shortHttpClient.newCall(request).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            Logs.e("gRPC-Web unary call $methodPath failed", e)
            false
        }
    }

    suspend fun submitVpnFormResponse(
        tag: String,
        challengeId: String,
        values: Map<String, String>,
    ): Boolean = postGrpcWebUnary(
        "daemon.StartedService/SubmitVPNAuthResponse",
        DaemonProto.buildVpnFormResponseSubmission(tag, challengeId, values),
    )

    suspend fun submitVpnBrowserResponse(
        tag: String,
        challengeId: String,
        finalUrl: String,
        cookies: List<Pair<String, String>> = emptyList(),
        headers: List<VpnBrowserHeader> = emptyList(),
    ): Boolean = postGrpcWebUnary(
        "daemon.StartedService/SubmitVPNAuthResponse",
        DaemonProto.buildVpnBrowserResponseSubmission(tag, challengeId, finalUrl, cookies, headers),
    )

    suspend fun requestVpnDeviceCode(tag: String, challengeId: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/RequestVPNDeviceCode",
            DaemonProto.buildVpnAuthTarget(tag, challengeId),
        )

    suspend fun cancelVpnAuthChallenge(tag: String, challengeId: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/CancelVPNAuthChallenge",
            DaemonProto.buildVpnAuthTarget(tag, challengeId),
        )

    fun subscribeNetBirdStatus(tag: String): Flow<NetBirdEndpointStatus> =
        streamGrpcWebOnce(
            methodPath = "daemon.StartedService/SubscribeNetBirdStatus",
            requestFrame = DaemonProto.buildNetBirdEndpointRequest(tag),
            parser = DaemonProto::parseNetBirdEndpointStatus,
        )

    fun startNetBirdPing(tag: String, publicKey: String): Flow<NetBirdPingResponse> =
        streamGrpcWebOnce(
            methodPath = "daemon.StartedService/StartNetBirdPing",
            requestFrame = DaemonProto.buildNetBirdPingRequest(tag, publicKey),
            parser = DaemonProto::parseNetBirdPingResponse,
        )

    suspend fun setNetBirdExitNode(tag: String, selection: NetBirdExitNodeSelection): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/SetNetBirdExitNode",
            DaemonProto.buildSetNetBirdExitNodeRequest(tag, selection),
        )

    suspend fun setNetBirdNetworks(
        tag: String,
        networkIDs: List<String>,
        enabled: Boolean,
    ): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/SetNetBirdNetworks",
            DaemonProto.buildSetNetBirdNetworksRequest(tag, networkIDs, enabled),
        )

    suspend fun netBirdLogin(tag: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/NetBirdLogin",
            DaemonProto.buildNetBirdEndpointRequest(tag),
        )

    suspend fun netBirdLogout(tag: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/NetBirdLogout",
            DaemonProto.buildNetBirdEndpointRequest(tag),
        )

    suspend fun submitOpenConnectFormResponse(
        tag: String,
        challengeId: String,
        values: Map<String, String>,
    ): Boolean = postGrpcWebUnary(
        "daemon.StartedService/SubmitOpenConnectAuthResponse",
        DaemonProto.buildOpenConnectFormResponseSubmission(tag, challengeId, values),
    )

    suspend fun submitOpenConnectBrowserResponse(
        tag: String,
        challengeId: String,
        finalUrl: String,
        cookies: List<Pair<String, String>>,
    ): Boolean = postGrpcWebUnary(
        "daemon.StartedService/SubmitOpenConnectAuthResponse",
        DaemonProto.buildOpenConnectBrowserResponseSubmission(tag, challengeId, finalUrl, cookies),
    )

    suspend fun cancelOpenConnectAuthChallenge(tag: String, challengeId: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/CancelOpenConnectAuthChallenge",
            DaemonProto.buildOpenConnectAuthChallengeCancel(tag, challengeId),
        )

    suspend fun submitOpenVPNChallengeResponse(
        tag: String,
        challengeId: String,
        username: String = "",
        password: String = "",
        secret: String = "",
    ): Boolean = postGrpcWebUnary(
        "daemon.StartedService/SubmitOpenVPNChallengeResponse",
        DaemonProto.buildOpenVPNChallengeSubmission(tag, challengeId, username, password, secret),
    )

    suspend fun cancelOpenVPNChallenge(tag: String, challengeId: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/CancelOpenVPNChallenge",
            DaemonProto.buildOpenVPNChallengeCancel(tag, challengeId),
        )

    fun subscribeTaildropInbox(endpointTag: String): Flow<TaildropInboxPayload> = flow {
        val port = DataStore.effectiveDashboardPort()
        if (port <= 0) return@flow
        val frame = DaemonProto.buildTaildropEndpointRequest(endpointTag)
        val request = Request.Builder()
            .url("http://127.0.0.1:$port/daemon.StartedService/SubscribeTaildropInbox")
            .post(frame.toRequestBody("application/grpc-web".toMediaType()))
            .header("Content-Type", "application/grpc-web")
            .header("X-Grpc-Web", "1")
            .build()
        val call = httpClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) return@use
                val stream = response.body?.byteStream() ?: return@use
                val dis = DataInputStream(stream)
                while (currentCoroutineContext().isActive) {
                    val flag = dis.read()
                    if (flag == -1) break
                    val length = dis.readInt()
                    if (length < 0 || length > 10 * 1024 * 1024) break
                    val buffer = ByteArray(length)
                    dis.readFully(buffer)
                    if (flag == 0) {
                        emit(DaemonProto.parseTaildropInbox(buffer))
                    }
                }
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } finally {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun markTaildropInboxRead(endpointTag: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/MarkTaildropInboxRead",
            DaemonProto.buildTaildropEndpointRequest(endpointTag),
        )

    suspend fun deleteTaildropFile(endpointTag: String, fileName: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/DeleteTaildropFile",
            DaemonProto.buildTaildropFileRequest(endpointTag, fileName),
        )

    suspend fun cancelTaildropReceiving(endpointTag: String, senderID: String, fileName: String): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/CancelTaildropReceiving",
            DaemonProto.buildCancelTaildropReceivingRequest(endpointTag, senderID, fileName),
        )

    fun sendTaildropFiles(
        endpointTag: String,
        peerStableID: String,
        files: List<Pair<TaildropOutgoingFileMeta, () -> java.io.InputStream>>,
    ): Flow<TaildropSendProgressPayload> = flow {
        val port = DataStore.effectiveDashboardPort()
        if (port <= 0 || files.isEmpty()) return@flow
        val body = object : okhttp3.RequestBody() {
            override fun contentType() = "application/grpc-web".toMediaType()
            override fun writeTo(sink: okio.BufferedSink) {
                sink.write(
                    DaemonProto.buildTaildropSendStartFrame(
                        endpointTag = endpointTag,
                        peerStableID = peerStableID,
                        files = files.map { it.first },
                    ),
                )
                sink.flush()
                val buf = ByteArray(16 * 1024 - 64)
                for ((_, openStream) in files) {
                    openStream().use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            sink.write(DaemonProto.buildTaildropFileChunkFrame(buf, 0, read))
                            sink.flush()
                        }
                    }
                    sink.write(DaemonProto.buildTaildropFileDoneFrame())
                    sink.flush()
                }
            }
        }
        val request = Request.Builder()
            .url("http://127.0.0.1:$port/daemon.StartedService/SendTaildropFiles")
            .post(body)
            .header("Content-Type", "application/grpc-web")
            .header("X-Grpc-Web", "1")
            .build()
        val call = httpClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("SendTaildropFiles HTTP ${response.code}")
                }
                val stream = response.body?.byteStream() ?: return@use
                val dis = DataInputStream(stream)
                while (currentCoroutineContext().isActive) {
                    val flag = dis.read()
                    if (flag == -1) break
                    val length = dis.readInt()
                    if (length < 0 || length > 10 * 1024 * 1024) break
                    val buffer = ByteArray(length)
                    dis.readFully(buffer)
                    if (flag == 0) {
                        emit(DaemonProto.parseTaildropSendServerMessage(buffer))
                    } else if ((flag and 0x80) != 0) {
                        val trailers = String(buffer, Charsets.UTF_8)
                        val grpcStatus = trailers.lineSequence()
                            .firstOrNull { it.startsWith("grpc-status:", ignoreCase = true) }
                            ?.substringAfter(':')?.trim()?.toIntOrNull()
                        if (grpcStatus != null && grpcStatus != 0) {
                            val grpcMsg = trailers.lineSequence()
                                .firstOrNull { it.startsWith("grpc-message:", ignoreCase = true) }
                                ?.substringAfter(':')?.trim().orEmpty()
                            throw IllegalStateException(
                                grpcMsg.ifEmpty { "Taildrop send failed (grpc-status=$grpcStatus)" },
                            )
                        }
                        break
                    }
                }
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } finally {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    private fun <T> streamGrpcWebOnce(
        methodPath: String,
        requestFrame: ByteArray,
        parser: (ByteArray) -> T,
    ): Flow<T> = flow {
        val port = DataStore.effectiveDashboardPort()
        if (port <= 0) error("Native dashboard daemon is not running")
        val request = Request.Builder()
            .url("http://127.0.0.1:$port/$methodPath")
            .post(requestFrame.toRequestBody("application/grpc-web".toMediaType()))
            .header("Content-Type", "application/grpc-web")
            .header("X-Grpc-Web", "1")
            .build()
        val call = httpClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val stream = response.body?.byteStream() ?: return@use
                val dis = DataInputStream(stream)
                while (currentCoroutineContext().isActive) {
                    val flag = dis.read()
                    if (flag == -1) break
                    val length = dis.readInt()
                    if (length < 0 || length > 10 * 1024 * 1024) break
                    val buffer = ByteArray(length)
                    dis.readFully(buffer)
                    if (flag == 0) {
                        emit(parser(buffer))
                    }
                }
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } finally {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    fun startStunTest(server: String, outboundTag: String = ""): Flow<STUNTestProgressPayload> =
        streamGrpcWebOnce(
            methodPath = "daemon.StartedService/StartSTUNTest",
            requestFrame = DaemonProto.buildSTUNTestRequest(server, outboundTag),
            parser = DaemonProto::parseSTUNTestProgress,
        )

    fun startNetworkQualityTest(
        configURL: String,
        outboundTag: String = "",
        serial: Boolean = false,
        maxRuntimeSeconds: Int = 20,
        http3: Boolean = false,
    ): Flow<NetworkQualityProgressPayload> =
        streamGrpcWebOnce(
            methodPath = "daemon.StartedService/StartNetworkQualityTest",
            requestFrame = DaemonProto.buildNetworkQualityTestRequest(
                configURL = configURL,
                outboundTag = outboundTag,
                serial = serial,
                maxRuntimeSeconds = maxRuntimeSeconds,
                http3 = http3,
            ),
            parser = DaemonProto::parseNetworkQualityProgress,
        )

    fun subscribeLog(): Flow<DaemonLogBatchPayload> =
        streamGrpcWebOnce(
            methodPath = "daemon.StartedService/SubscribeLog",
            requestFrame = DaemonProto.EMPTY_GRPC_WEB_FRAME,
            parser = DaemonProto::parseLogBatch,
        )

    suspend fun clearDaemonLogs(): Boolean =
        postGrpcWebUnary(
            "daemon.StartedService/ClearLogs",
            DaemonProto.EMPTY_GRPC_WEB_FRAME,
        )

    fun getAvailableOutboundTags(): List<String> {
        val tags = linkedSetOf<String>()
        synchronized(groupsLock) {
            daemonOutboundsCache.forEach { if (it.tag.isNotBlank()) tags.add(it.tag) }
            daemonGroupsCache.forEach { g ->
                if (g.tag.isNotBlank()) tags.add(g.tag)
                g.items.forEach { if (it.tag.isNotBlank()) tags.add(it.tag) }
            }
        }
        proxyGroups.value.forEach { g ->
            if (g.name != "All proxies") tags.add(g.name)
            tags.addAll(g.all)
        }
        return tags.toList()
    }

    suspend fun downloadTaildropFile(
        endpointTag: String,
        fileName: String,
        output: java.io.OutputStream,
    ): Boolean = withContext(Dispatchers.IO) {
        val port = DataStore.effectiveDashboardPort()
        if (port <= 0) return@withContext false
        val frame = DaemonProto.buildTaildropFileRequest(endpointTag, fileName)
        val request = Request.Builder()
            .url("http://127.0.0.1:$port/daemon.StartedService/DownloadTaildropFile")
            .post(frame.toRequestBody("application/grpc-web".toMediaType()))
            .header("Content-Type", "application/grpc-web")
            .header("X-Grpc-Web", "1")
            .build()
        val call = httpClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) return@withContext false
                val stream = response.body?.byteStream() ?: return@withContext false
                val dis = DataInputStream(stream)
                while (currentCoroutineContext().isActive) {
                    val flag = dis.read()
                    if (flag == -1) break
                    val length = dis.readInt()
                    if (length < 0 || length > 32 * 1024 * 1024) break
                    val buffer = ByteArray(length)
                    dis.readFully(buffer)
                    if (flag == 0) {
                        val chunk = DaemonProto.parseDownloadTaildropFileChunk(buffer)
                        if (chunk.data.isNotEmpty()) {
                            output.write(chunk.data)
                        }
                    }
                }
                output.flush()
                true
            }
        } catch (e: Exception) {
            Logs.e("Failed to download Taildrop file $fileName", e)
            false
        } finally {
            call.cancel()
        }
    }

    fun parseTailscaleStatusUpdate(bytes: ByteArray): List<TailscaleEndpointStatus> {
        val reader = ProtoWireReader(bytes)
        val endpoints = mutableListOf<TailscaleEndpointStatus>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                endpoints.add(parseEndpointStatus(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return endpoints
    }

    private fun parseEndpointStatus(bytes: ByteArray): TailscaleEndpointStatus {
        val reader = ProtoWireReader(bytes)
        var endpointTag = ""
        var backendState = ""
        var stateText = ""
        var authUrl = ""
        var networkName = ""
        var magicDNSSuffix = ""
        var selfPeer: TailscalePeer? = null
        var exitNode: TailscalePeer? = null
        val peers = mutableListOf<TailscalePeer>()
        val userGroups = mutableListOf<TailscaleUserGroup>()
        var keyAuth = false
        var canShareFiles = false
        var unreadFileCount = 0
        var waitingFileCount = 0
        var receivingFileCount = 0

        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) endpointTag = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) backendState = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) stateText = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) authUrl = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) networkName = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) magicDNSSuffix = reader.readString() else reader.skip(wire)
                7 -> if (wire == 2) selfPeer = parsePeer(reader.readBytes()) else reader.skip(wire)
                8 -> if (wire == 2) {
                    val groupBytes = reader.readBytes()
                    val groupReader = ProtoWireReader(groupBytes)
                    var userId = 0L
                    var loginName = ""
                    var displayName = ""
                    var profilePicUrl = ""
                    val groupPeers = mutableListOf<TailscalePeer>()
                    while (groupReader.hasMore()) {
                        val (gTag, gWire) = groupReader.readTag() ?: break
                        when (gTag) {
                            1 -> if (gWire == 0) userId = groupReader.readVarint() else groupReader.skip(gWire)
                            2 -> if (gWire == 2) loginName = groupReader.readString() else groupReader.skip(gWire)
                            3 -> if (gWire == 2) displayName = groupReader.readString() else groupReader.skip(gWire)
                            4 -> if (gWire == 2) profilePicUrl = groupReader.readString() else groupReader.skip(gWire)
                            5 -> if (gWire == 2) {
                                val peer = parsePeer(groupReader.readBytes())
                                groupPeers.add(peer)
                                peers.add(peer)
                            } else groupReader.skip(gWire)
                            else -> groupReader.skip(gWire)
                        }
                    }
                    if (groupPeers.isNotEmpty()) {
                        userGroups.add(
                            TailscaleUserGroup(
                                userId = userId,
                                loginName = loginName,
                                displayName = displayName,
                                profilePicUrl = profilePicUrl,
                                peers = groupPeers,
                            ),
                        )
                    }
                } else reader.skip(wire)
                9 -> if (wire == 2) exitNode = parsePeer(reader.readBytes()) else reader.skip(wire)
                10 -> if (wire == 0) keyAuth = reader.readVarint() != 0L else reader.skip(wire)
                11 -> if (wire == 0) canShareFiles = reader.readVarint() != 0L else reader.skip(wire)
                12 -> if (wire == 0) waitingFileCount = reader.readVarint().toInt() else reader.skip(wire)
                13 -> if (wire == 0) receivingFileCount = reader.readVarint().toInt() else reader.skip(wire)
                14 -> if (wire == 0) unreadFileCount = reader.readVarint().toInt() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TailscaleEndpointStatus(
            tag = endpointTag,
            backendState = backendState,
            stateText = stateText,
            authUrl = authUrl,
            networkName = networkName,
            magicDNSSuffix = magicDNSSuffix,
            self = selfPeer,
            exitNode = exitNode,
            peers = peers,
            userGroups = userGroups,
            keyAuth = keyAuth,
            canShareFiles = canShareFiles,
            unreadFileCount = unreadFileCount,
            waitingFileCount = waitingFileCount,
            receivingFileCount = receivingFileCount,
        )
    }

    private fun parsePeer(bytes: ByteArray): TailscalePeer {
        val reader = ProtoWireReader(bytes)
        var name = ""
        var dnsName = ""
        var os = ""
        val ips = mutableListOf<String>()
        var online = false
        var active = false
        var exitNode = false
        var rxBytes = 0L
        var txBytes = 0L
        var keyExpiry = 0L
        var stableID = ""
        var expired = false
        val sshHostKeys = mutableListOf<String>()
        var shareeNode = false
        var lastSeen = 0L
        var exitNodeOption = false
        var canReceiveFiles = false

        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) name = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) dnsName = reader.readString().removeSuffix(".") else reader.skip(wire)
                3 -> if (wire == 2) os = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) ips.add(reader.readString()) else reader.skip(wire)
                5 -> if (wire == 0) online = reader.readVarint() != 0L else reader.skip(wire)
                6 -> if (wire == 0) exitNode = reader.readVarint() != 0L else reader.skip(wire)
                7 -> if (wire == 0) exitNodeOption = reader.readVarint() != 0L else reader.skip(wire)
                8 -> if (wire == 0) active = reader.readVarint() != 0L else reader.skip(wire)
                9 -> if (wire == 0) rxBytes = reader.readVarint() else reader.skip(wire)
                10 -> if (wire == 0) txBytes = reader.readVarint() else reader.skip(wire)
                11 -> if (wire == 0) keyExpiry = reader.readVarint() else reader.skip(wire)
                12 -> if (wire == 2) stableID = reader.readString() else reader.skip(wire)
                13 -> if (wire == 0) expired = reader.readVarint() != 0L else reader.skip(wire)
                14 -> if (wire == 2) sshHostKeys.add(reader.readString()) else reader.skip(wire)
                15 -> if (wire == 0) shareeNode = reader.readVarint() != 0L else reader.skip(wire)
                16 -> if (wire == 0) lastSeen = reader.readVarint() else reader.skip(wire)
                17 -> if (wire == 0) canReceiveFiles = reader.readVarint() != 0L else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TailscalePeer(
            id = 0,
            name = name,
            dnsName = dnsName,
            os = os,
            tailscaleIps = ips,
            online = online,
            active = active,
            exitNode = exitNode,
            rxBytes = rxBytes,
            txBytes = txBytes,
            keyExpiry = keyExpiry,
            stableID = stableID,
            expired = expired,
            lastSeen = lastSeen,
            exitNodeOption = exitNodeOption,
            canReceiveFiles = canReceiveFiles,
            shareeNode = shareeNode,
            sshHostKeys = sshHostKeys,
        )
    }

    fun parseOpenConnectStatusUpdate(bytes: ByteArray): List<OpenConnectEndpointStatus> {
        val reader = ProtoWireReader(bytes)
        val endpoints = mutableListOf<OpenConnectEndpointStatus>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                endpoints.add(parseOpenConnectEndpoint(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return endpoints
    }

    private fun parseOpenConnectEndpoint(bytes: ByteArray): OpenConnectEndpointStatus {
        val reader = ProtoWireReader(bytes)
        var endpointTag = ""
        var state = ""
        var stateText = ""
        var authChallenge: OpenConnectAuthChallenge? = null
        var error = ""
        var tunnelInfo: OpenConnectTunnelInfo? = null

        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) endpointTag = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) state = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) stateText = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) authChallenge = DaemonProto.parseOpenConnectAuthChallenge(reader.readBytes()) else reader.skip(wire)
                5 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) tunnelInfo = parseOpenConnectTunnelInfo(reader.readBytes()) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenConnectEndpointStatus(endpointTag, state, stateText, error, tunnelInfo, authChallenge)
    }

    private fun parseOpenConnectTunnelInfo(bytes: ByteArray): OpenConnectTunnelInfo {
        val reader = ProtoWireReader(bytes)
        var server = ""
        var flavor = ""
        var transport = ""
        val ipv4 = mutableListOf<String>()
        val ipv6 = mutableListOf<String>()
        val dns = mutableListOf<String>()
        var mtu = 0
        var connectedSince = 0L

        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) server = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) flavor = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) transport = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) ipv4.add(reader.readString()) else reader.skip(wire)
                5 -> if (wire == 2) ipv6.add(reader.readString()) else reader.skip(wire)
                6 -> if (wire == 2) dns.add(reader.readString()) else reader.skip(wire)
                7 -> if (wire == 0) mtu = reader.readVarint().toInt() else reader.skip(wire)
                8 -> if (wire == 0) connectedSince = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenConnectTunnelInfo(server, flavor, transport, ipv4, ipv6, dns, mtu, connectedSince)
    }

    fun parseOpenVPNStatusUpdate(bytes: ByteArray): List<OpenVPNEndpointStatus> {
        val reader = ProtoWireReader(bytes)
        val endpoints = mutableListOf<OpenVPNEndpointStatus>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                endpoints.add(parseOpenVPNEndpoint(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return endpoints
    }

    private fun parseOpenVPNEndpoint(bytes: ByteArray): OpenVPNEndpointStatus {
        val reader = ProtoWireReader(bytes)
        var endpointTag = ""
        var state = ""
        var stateText = ""
        var challenge: OpenVPNChallenge? = null
        var error = ""
        var tunnelInfo: OpenVPNTunnelInfo? = null

        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) endpointTag = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) state = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) stateText = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) challenge = DaemonProto.parseOpenVPNChallenge(reader.readBytes()) else reader.skip(wire)
                5 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) tunnelInfo = parseOpenVPNTunnelInfo(reader.readBytes()) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenVPNEndpointStatus(endpointTag, state, stateText, error, tunnelInfo, challenge)
    }

    private fun parseOpenVPNTunnelInfo(bytes: ByteArray): OpenVPNTunnelInfo {
        val reader = ProtoWireReader(bytes)
        var server = ""
        var network = ""
        val ipv4 = mutableListOf<String>()
        val ipv6 = mutableListOf<String>()
        val dns = mutableListOf<String>()
        var mtu = 0
        var connectedSince = 0L
        var cipher = ""

        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) server = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) network = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) ipv4.add(reader.readString()) else reader.skip(wire)
                5 -> if (wire == 2) ipv6.add(reader.readString()) else reader.skip(wire)
                6 -> if (wire == 2) dns.add(reader.readString()) else reader.skip(wire)
                7 -> if (wire == 0) mtu = reader.readVarint().toInt() else reader.skip(wire)
                8 -> if (wire == 0) connectedSince = reader.readVarint() else reader.skip(wire)
                9 -> if (wire == 2) cipher = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenVPNTunnelInfo(server, network, cipher, ipv4, ipv6, dns, mtu, connectedSince)
    }
}
