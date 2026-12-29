package io.nekohasekai.sagernet.api

import io.nekohasekai.sagernet.fmt.trusttunnel.splitAddress
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ClashModeStatusPayload(
    val modeList: List<String> = emptyList(),
    val currentMode: String = "",
)

data class TailscalePingResponsePayload(
    val latencyMs: Double = 0.0,
    val isDirect: Boolean = false,
    val endpoint: String = "",
    val derpRegionID: Int = 0,
    val derpRegionCode: String = "",
    val error: String = "",
    val peerRelay: String = "",
)

data class DaemonStatusPayload(
    val memory: Long = 0L,
    val goroutines: Int = 0,
    val connectionsIn: Int = 0,
    val connectionsOut: Int = 0,
    val trafficAvailable: Boolean = false,
    val uplink: Long = 0L,
    val downlink: Long = 0L,
    val uplinkTotal: Long = 0L,
    val downlinkTotal: Long = 0L,
)

data class DaemonGroupItemPayload(
    val tag: String = "",
    val type: String = "",
    val urlTestTime: Long = 0L,
    val urlTestDelay: Int = 0,
)

data class DaemonGroupPayload(
    val tag: String = "",
    val type: String = "",
    val selectable: Boolean = false,
    val selected: String = "",
    val isExpand: Boolean = false,
    val items: List<DaemonGroupItemPayload> = emptyList(),
)

data class TaildropFile(
    val name: String = "",
    val size: Long = 0L,
    val senderName: String = "",
    val modifiedAt: Long = 0L,
)

data class TaildropReceivingFile(
    val name: String = "",
    val size: Long = 0L,
    val receivedBytes: Long = 0L,
    val senderID: String = "",
    val senderName: String = "",
)

data class TaildropInboxPayload(
    val endpointTag: String = "",
    val files: List<TaildropFile> = emptyList(),
    val receiving: List<TaildropReceivingFile> = emptyList(),
)

data class TaildropDownloadChunkPayload(
    val size: Long = 0L,
    val data: ByteArray = ByteArray(0),
)

data class TaildropOutgoingFileMeta(
    val name: String,
    val size: Long,
)

data class TaildropSendProgressPayload(
    val fileIndex: Int = -1,
    val sentBytes: Long = 0L,
    val fileCompleted: Boolean = false,
    val receivedBytes: Long = 0L,
)

data class OpenConnectAuthFormChoice(
    val value: String = "",
    val label: String = "",
)

data class OpenConnectAuthFormField(
    val submissionKey: String = "",
    val name: String = "",
    val label: String = "",
    val kind: String = "",
    val value: String = "",
    val options: List<OpenConnectAuthFormChoice> = emptyList(),
)

data class OpenConnectAuthForm(
    val fields: List<OpenConnectAuthFormField> = emptyList(),
)

data class OpenConnectBrowserRequest(
    val url: String = "",
    val finalURL: String = "",
    val cookieNames: List<String> = emptyList(),
    val headerNames: List<String> = emptyList(),
    val callbackURLPrefixes: List<String> = emptyList(),
    val earlyCookieNames: List<String> = emptyList(),
    val cacheID: String = "",
)

data class OpenConnectAuthChallenge(
    val id: String = "",
    val banner: String = "",
    val message: String = "",
    val error: String = "",
    val form: OpenConnectAuthForm? = null,
    val browser: OpenConnectBrowserRequest? = null,
)

data class OpenVPNChallenge(
    val id: String = "",
    val kind: String = "",
    val username: String = "",
    val message: String = "",
    val url: String = "",
    val secretMessage: String = "",
    val echo: Boolean = false,
    val previousError: String = "",
    val deadline: Long = 0L,
)

data class VpnTunnelInfo(
    val server: String = "",
    val transport: String = "",
    val network: String = "",
    val flavor: String = "",
    val cipher: String = "",
    val authMethod: String = "",
    val localAddress: String = "",
    val remoteAddress: String = "",
    val ipv4: List<String> = emptyList(),
    val ipv6: List<String> = emptyList(),
    val dns: List<String> = emptyList(),
    val mtu: Int = 0,
    val connectedSince: Long = 0L,
)

data class VpnAuthFormChoice(
    val value: String = "",
    val label: String = "",
)

data class VpnAuthFormField(
    val submissionKey: String = "",
    val name: String = "",
    val label: String = "",
    val kind: String = "",
    val value: String = "",
    val options: List<VpnAuthFormChoice> = emptyList(),
)

data class VpnAuthForm(
    val fields: List<VpnAuthFormField> = emptyList(),
)

sealed class VpnBrowserMode {
    data class Callback(val prefixes: List<String>) : VpnBrowserMode()
    data class Cookie(
        val finalURL: String,
        val names: List<String>,
        val earlyNames: List<String>,
    ) : VpnBrowserMode()
    data class Header(
        val required: List<String>,
        val alternatives: List<String>,
    ) : VpnBrowserMode()
    object Invalid : VpnBrowserMode()
}

data class VpnBrowserRequest(
    val url: String = "",
    val storageID: String = "",
    val mode: VpnBrowserMode = VpnBrowserMode.Invalid,
) {
    val isValid: Boolean get() = url.isNotBlank() && mode !is VpnBrowserMode.Invalid
}

data class VpnBrowserHeader(
    val name: String,
    val values: List<String>,
)

data class VpnAuthUrl(
    val url: String = "",
    val local: Boolean = false,
    val code: String = "",
    val deadline: Long = 0L,
)

data class VpnAuthLinks(
    val urls: List<VpnAuthUrl> = emptyList(),
    val canRequestDeviceCode: Boolean = false,
)

data class VpnAuthChallenge(
    val id: String = "",
    val banner: String = "",
    val message: String = "",
    val error: String = "",
    val form: VpnAuthForm? = null,
    val browser: VpnBrowserRequest? = null,
    val openURL: String = "",
    val deadline: Long = 0L,
    val username: String = "",
    val links: VpnAuthLinks? = null,
) {
    val effectiveLinks: VpnAuthLinks?
        get() = when {
            links != null -> links
            openURL.isNotBlank() -> VpnAuthLinks(urls = listOf(VpnAuthUrl(url = openURL)))
            else -> null
        }
}

const val NETBIRD_EXIT_NODE_DEFAULT = "default"
const val NETBIRD_EXIT_NODE_DISABLED = "disabled"
const val NETBIRD_EXIT_NODE_NETWORK = "network"
const val NETBIRD_EXIT_NODE_PEER = "peer"

const val NETBIRD_CONNECTION_CONNECTED = "connected"
const val NETBIRD_CONNECTION_CONNECTING = "connecting"
const val NETBIRD_CONNECTION_IDLE = "idle"
const val NETBIRD_CONNECTION_SUSPENDED = "suspended"

data class NetBirdPeer(
    val publicKey: String = "",
    val hostName: String = "",
    val fqdn: String = "",
    val agentVersion: String = "",
    val netBirdIPs: List<String> = emptyList(),
    val connection: String = "",
    val relayed: Boolean = false,
    val endpoint: String = "",
    val relayServer: String = "",
    val expired: Boolean = false,
    val exitNode: Boolean = false,
    val exitNodeOption: Boolean = false,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
) {
    val displayName: String
        get() = hostName.ifEmpty { netBirdIPs.firstOrNull() ?: publicKey }

    val formattedFqdn: String
        get() = fqdn.trimEnd('.')

    val sortOrder: Int
        get() = when (connection.lowercase()) {
            NETBIRD_CONNECTION_CONNECTED -> 0
            NETBIRD_CONNECTION_CONNECTING, NETBIRD_CONNECTION_IDLE -> 1
            else -> 2
        }
}

data class NetBirdExitNodeSelection(
    val mode: String = NETBIRD_EXIT_NODE_DEFAULT,
    val networkID: String = "",
    val publicKey: String = "",
) {
    fun normalized(): NetBirdExitNodeSelection = when (mode) {
        NETBIRD_EXIT_NODE_DISABLED -> NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_DISABLED)
        NETBIRD_EXIT_NODE_NETWORK -> NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_NETWORK, networkID = networkID)
        NETBIRD_EXIT_NODE_PEER -> NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_PEER, publicKey = publicKey)
        else -> NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_DEFAULT)
    }

    fun matchesActiveNode(node: NetBirdActiveExitNode): Boolean = when (mode) {
        NETBIRD_EXIT_NODE_NETWORK -> node.networkID == networkID
        NETBIRD_EXIT_NODE_PEER -> node.publicKey == publicKey
        else -> false
    }
}

data class NetBirdActiveExitNode(
    val networkID: String = "",
    val publicKey: String = "",
)

data class NetBirdExitNodeStatus(
    val selection: NetBirdExitNodeSelection? = null,
    val defaultExitNode: String = "",
    val ipv4: NetBirdActiveExitNode? = null,
    val ipv6: NetBirdActiveExitNode? = null,
    val error: String = "",
)

data class NetBirdNetworkRoute(
    val prefix: String = "",
    val domains: List<String> = emptyList(),
    val addresses: List<String> = emptyList(),
    val peers: List<String> = emptyList(),
    val activePeer: String = "",
)

data class NetBirdNetwork(
    val id: String = "",
    val enabled: Boolean = false,
    val routes: List<NetBirdNetworkRoute> = emptyList(),
)

data class NetBirdEndpointStatus(
    val status: VpnEndpointStatus? = null,
    val self: NetBirdPeer? = null,
    val peers: List<NetBirdPeer> = emptyList(),
    val exitNode: NetBirdExitNodeStatus? = null,
    val exitNodes: List<NetBirdNetwork> = emptyList(),
    val networks: List<NetBirdNetwork> = emptyList(),
    val registered: Boolean = false,
) {
    val hasExitNodeOptions: Boolean
        get() {
            val mode = exitNode?.selection?.mode.orEmpty()
            return exitNodes.isNotEmpty() ||
                exitNode?.defaultExitNode.orEmpty().isNotEmpty() ||
                peers.any { it.exitNodeOption } ||
                mode == NETBIRD_EXIT_NODE_NETWORK ||
                mode == NETBIRD_EXIT_NODE_PEER
        }

    fun peerName(publicKey: String): String =
        peers.firstOrNull { it.publicKey == publicKey }?.displayName ?: publicKey

    val exitNodeSelectionName: String
        get() {
            val current = exitNode ?: return ""
            val sel = current.selection
            return when (sel?.mode) {
                NETBIRD_EXIT_NODE_NETWORK -> sel.networkID
                NETBIRD_EXIT_NODE_PEER -> peerName(sel.publicKey)
                else -> current.defaultExitNode
            }
        }

    fun sortedPeers(): List<NetBirdPeer> =
        peers.sortedWith(compareBy({ it.sortOrder }, { it.displayName }))
}

data class NetBirdPingResponse(
    val latencyMs: Double = 0.0,
    val isDirect: Boolean = false,
    val endpoint: String = "",
    val relayServer: String = "",
    val error: String = "",
)

data class VpnEndpointStatus(
    val endpointTag: String = "",
    val endpointType: String = "",
    val protocolName: String = "",
    val state: String = "",
    val stateText: String = "",
    val error: String = "",
    val lastError: String = "",
    val tunnelInfo: VpnTunnelInfo? = null,
    val authChallenge: VpnAuthChallenge? = null,
)

data class STUNTestProgressPayload(
    val phase: Int = 0,
    val externalAddr: String = "",
    val latencyMs: Int = 0,
    val natMapping: Int = 0,
    val natFiltering: Int = 0,
    val isFinal: Boolean = false,
    val error: String = "",
    val natTypeSupported: Boolean = false,
)

data class NetworkQualityProgressPayload(
    val phase: Int = 0,
    val downloadCapacity: Long = 0L,
    val uploadCapacity: Long = 0L,
    val downloadRPM: Int = 0,
    val uploadRPM: Int = 0,
    val idleLatencyMs: Int = 0,
    val elapsedMs: Long = 0L,
    val isFinal: Boolean = false,
    val error: String = "",
    val downloadCapacityAccuracy: Int = 0,
    val uploadCapacityAccuracy: Int = 0,
    val downloadRPMAccuracy: Int = 0,
    val uploadRPMAccuracy: Int = 0,
)

data class DaemonLogEntry(
    val level: Int = 4, // 0=PANIC,1=FATAL,2=ERROR,3=WARN,4=INFO,5=DEBUG,6=TRACE
    val message: String = "",
)

data class DaemonLogBatchPayload(
    val messages: List<DaemonLogEntry> = emptyList(),
    val reset: Boolean = false,
)

data class DaemonProcessInfo(
    val processId: Int = 0,
    val userId: Int = -1,
    val userName: String = "",
    val processPath: String = "",
    val packageNames: List<String> = emptyList(),
)

data class DaemonConnection(
    val id: String = "",
    val inbound: String = "",
    val inboundType: String = "",
    val ipVersion: Int = 0,
    val network: String = "",
    val source: String = "",
    val destination: String = "",
    val domain: String = "",
    val protocol: String = "",
    val user: String = "",
    val fromOutbound: String = "",
    val createdAt: Long = 0L,
    val closedAt: Long = 0L,
    val uplink: Long = 0L,
    val downlink: Long = 0L,
    val uplinkTotal: Long = 0L,
    val downlinkTotal: Long = 0L,
    val rule: String = "",
    val outbound: String = "",
    val outboundType: String = "",
    val chainList: List<String> = emptyList(),
    val processInfo: DaemonProcessInfo? = null,
)

object DaemonConnectionEventType {
    const val NEW = 0
    const val UPDATE = 1
    const val CLOSED = 2
}

data class DaemonConnectionEvent(
    val type: Int = -1,
    val id: String = "",
    val connection: DaemonConnection? = null,
    val uplinkDelta: Long = 0L,
    val downlinkDelta: Long = 0L,
    val closedAt: Long = 0L,
)

data class DaemonConnectionEvents(
    val events: List<DaemonConnectionEvent> = emptyList(),
    val reset: Boolean = false,
)

class ProtoWireReader(private val bytes: ByteArray) {
    var pos = 0

    fun hasMore(): Boolean = pos < bytes.size

    fun readVarint(): Long {
        var result = 0L
        var shift = 0
        while (pos < bytes.size && shift < 64) {
            val b = bytes[pos++].toLong()
            result = result or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0L) break
            shift += 7
        }
        return result
    }

    fun readTag(): Pair<Int, Int>? {
        if (!hasMore()) return null
        val v = readVarint()
        val tag = (v ushr 3).toInt()
        val wireType = (v and 0x07).toInt()
        return tag to wireType
    }

    fun readString(): String {
        val len = readVarint().toInt().coerceAtLeast(0)
        if (pos + len > bytes.size) {
            val avail = (bytes.size - pos).coerceAtLeast(0)
            val s = String(bytes, pos, avail, Charsets.UTF_8)
            pos = bytes.size
            return s
        }
        val s = String(bytes, pos, len, Charsets.UTF_8)
        pos += len
        return s
    }

    fun readBytes(): ByteArray {
        val len = readVarint().toInt().coerceAtLeast(0)
        if (pos + len > bytes.size) {
            val b = bytes.copyOfRange(pos, bytes.size)
            pos = bytes.size
            return b
        }
        val b = bytes.copyOfRange(pos, pos + len)
        pos += len
        return b
    }

    fun readFixed64(): Long {
        if (pos + 8 > bytes.size) {
            pos = bytes.size
            return 0L
        }
        var result = 0L
        for (i in 0 until 8) {
            result = result or ((bytes[pos++].toLong() and 0xFFL) shl (i * 8))
        }
        return result
    }

    fun readDouble(): Double = java.lang.Double.longBitsToDouble(readFixed64())

    fun skip(wireType: Int) {
        when (wireType) {
            0 -> readVarint()
            1 -> pos = (pos + 8).coerceAtMost(bytes.size)
            2 -> {
                val len = readVarint().toInt().coerceAtLeast(0)
                pos = (pos + len).coerceAtMost(bytes.size)
            }
            5 -> pos = (pos + 4).coerceAtMost(bytes.size)
            else -> pos = bytes.size
        }
    }
}

object DaemonProto {
    val EMPTY_GRPC_WEB_FRAME = byteArrayOf(0, 0, 0, 0, 0)

    fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while (true) {
            if ((v and 0x7FL.inv()) == 0L) {
                out.write(v.toInt())
                return
            } else {
                out.write(((v and 0x7FL) or 0x80L).toInt())
                v = v ushr 7
            }
        }
    }

    fun wrapGrpcWebFrame(payload: ByteArray): ByteArray {
        val buffer = ByteBuffer.allocate(5 + payload.size)
        buffer.put(0.toByte())
        buffer.putInt(payload.size)
        buffer.put(payload)
        return buffer.array()
    }

    fun buildStringFieldRequest(fieldNumber: Int, value: String): ByteArray {
        val valueBytes = value.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        writeVarint(out, ((fieldNumber shl 3) or 2).toLong())
        writeVarint(out, valueBytes.size.toLong())
        out.write(valueBytes)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** ClashMode { string mode = 3; } */
    fun buildSetClashModeRequest(mode: String): ByteArray = buildStringFieldRequest(3, mode)

    /** CloseConnectionRequest { string id = 1; } */
    fun buildCloseConnectionRequest(id: String): ByteArray = buildStringFieldRequest(1, id)

    /** SubscribeConnectionsRequest { int64 interval = 1; } */
    fun buildSubscribeConnectionsRequest(intervalMs: Long): ByteArray {
        val out = ByteArrayOutputStream()
        writeVarint(out, ((1 shl 3) or 0).toLong())
        writeVarint(out, intervalMs)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** SubscribeStatusRequest { int64 interval = 1; } */
    fun buildSubscribeStatusRequest(intervalMs: Long): ByteArray =
        buildSubscribeConnectionsRequest(intervalMs)

    /** URLTestRequest { string outboundTag = 1; } */
    fun buildURLTestRequest(outboundTag: String): ByteArray =
        buildStringFieldRequest(1, outboundTag)

    /** SelectOutboundRequest { string groupTag = 1; string outboundTag = 2; } */
    fun buildSelectOutboundRequest(groupTag: String, outboundTag: String): ByteArray {
        val groupBytes = groupTag.toByteArray(Charsets.UTF_8)
        val outboundBytes = outboundTag.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        out.write((1 shl 3) or 2)
        writeVarint(out, groupBytes.size.toLong())
        out.write(groupBytes)
        out.write((2 shl 3) or 2)
        writeVarint(out, outboundBytes.size.toLong())
        out.write(outboundBytes)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** Status { uint64 memory = 1; int32 goroutines = 2; int32 connectionsIn = 3; int32 connectionsOut = 4; bool trafficAvailable = 5; int64 uplink = 6; int64 downlink = 7; int64 uplinkTotal = 8; int64 downlinkTotal = 9; } */
    fun parseStatus(bytes: ByteArray): DaemonStatusPayload {
        val reader = ProtoWireReader(bytes)
        var memory = 0L
        var goroutines = 0
        var connectionsIn = 0
        var connectionsOut = 0
        var trafficAvailable = false
        var uplink = 0L
        var downlink = 0L
        var uplinkTotal = 0L
        var downlinkTotal = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 0) memory = reader.readVarint() else reader.skip(wire)
                2 -> if (wire == 0) goroutines = reader.readVarint().toInt() else reader.skip(wire)
                3 -> if (wire == 0) connectionsIn = reader.readVarint().toInt() else reader.skip(wire)
                4 -> if (wire == 0) connectionsOut = reader.readVarint().toInt() else reader.skip(wire)
                5 -> if (wire == 0) trafficAvailable = reader.readVarint() != 0L else reader.skip(wire)
                6 -> if (wire == 0) uplink = reader.readVarint() else reader.skip(wire)
                7 -> if (wire == 0) downlink = reader.readVarint() else reader.skip(wire)
                8 -> if (wire == 0) uplinkTotal = reader.readVarint() else reader.skip(wire)
                9 -> if (wire == 0) downlinkTotal = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonStatusPayload(
            memory = memory,
            goroutines = goroutines,
            connectionsIn = connectionsIn,
            connectionsOut = connectionsOut,
            trafficAvailable = trafficAvailable,
            uplink = uplink,
            downlink = downlink,
            uplinkTotal = uplinkTotal,
            downlinkTotal = downlinkTotal,
        )
    }

    private fun parseGroupItem(bytes: ByteArray): DaemonGroupItemPayload {
        val reader = ProtoWireReader(bytes)
        var tagStr = ""
        var typeStr = ""
        var urlTestTime = 0L
        var urlTestDelay = 0
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) tagStr = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) typeStr = reader.readString() else reader.skip(wire)
                3 -> if (wire == 0) urlTestTime = reader.readVarint() else reader.skip(wire)
                4 -> if (wire == 0) urlTestDelay = reader.readVarint().toInt() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonGroupItemPayload(
            tag = tagStr,
            type = typeStr,
            urlTestTime = urlTestTime,
            urlTestDelay = urlTestDelay,
        )
    }

    private fun parseGroup(bytes: ByteArray): DaemonGroupPayload {
        val reader = ProtoWireReader(bytes)
        var tagStr = ""
        var typeStr = ""
        var selectable = false
        var selected = ""
        var isExpand = false
        val items = mutableListOf<DaemonGroupItemPayload>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) tagStr = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) typeStr = reader.readString() else reader.skip(wire)
                3 -> if (wire == 0) selectable = reader.readVarint() != 0L else reader.skip(wire)
                4 -> if (wire == 2) selected = reader.readString() else reader.skip(wire)
                5 -> if (wire == 0) isExpand = reader.readVarint() != 0L else reader.skip(wire)
                6 -> if (wire == 2) items.add(parseGroupItem(reader.readBytes())) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonGroupPayload(
            tag = tagStr,
            type = typeStr,
            selectable = selectable,
            selected = selected,
            isExpand = isExpand,
            items = items,
        )
    }

    /** Groups { repeated Group group = 1; } */
    fun parseGroups(bytes: ByteArray): List<DaemonGroupPayload> {
        val reader = ProtoWireReader(bytes)
        val groups = mutableListOf<DaemonGroupPayload>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                groups.add(parseGroup(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return groups
    }

    /** OutboundList { repeated GroupItem outbounds = 1; } */
    fun parseOutboundList(bytes: ByteArray): List<DaemonGroupItemPayload> {
        val reader = ProtoWireReader(bytes)
        val list = mutableListOf<DaemonGroupItemPayload>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                list.add(parseGroupItem(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return list
    }

    private fun writeStringField(out: ByteArrayOutputStream, fieldNumber: Int, value: String) {
        if (value.isEmpty()) return
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeVarint(out, ((fieldNumber shl 3) or 2).toLong())
        writeVarint(out, bytes.size.toLong())
        out.write(bytes)
    }

    private fun writeBytesField(out: ByteArrayOutputStream, fieldNumber: Int, payload: ByteArray) {
        writeVarint(out, ((fieldNumber shl 3) or 2).toLong())
        writeVarint(out, payload.size.toLong())
        out.write(payload)
    }

    /** SubscribeTaildropInboxRequest / MarkTaildropInboxReadRequest { string endpointTag = 1; } */
    fun buildTaildropEndpointRequest(endpointTag: String): ByteArray =
        buildStringFieldRequest(1, endpointTag)

    /** DownloadTaildropFileRequest / DeleteTaildropFileRequest { string endpointTag = 1; string name = 2; } */
    fun buildTaildropFileRequest(endpointTag: String, name: String): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, name)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** CancelTaildropReceivingRequest { string endpointTag = 1; string senderID = 2; string name = 3; } */
    fun buildCancelTaildropReceivingRequest(endpointTag: String, senderID: String, name: String): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, senderID)
        writeStringField(out, 3, name)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    fun parseTaildropInbox(bytes: ByteArray): TaildropInboxPayload {
        val reader = ProtoWireReader(bytes)
        var endpointTag = ""
        val files = mutableListOf<TaildropFile>()
        val receiving = mutableListOf<TaildropReceivingFile>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) endpointTag = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) files.add(parseTaildropFile(reader.readBytes())) else reader.skip(wire)
                3 -> if (wire == 2) receiving.add(parseTaildropReceivingFile(reader.readBytes())) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TaildropInboxPayload(endpointTag, files, receiving)
    }

    private fun parseTaildropFile(bytes: ByteArray): TaildropFile {
        val reader = ProtoWireReader(bytes)
        var name = ""
        var size = 0L
        var senderName = ""
        var modifiedAt = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) name = reader.readString() else reader.skip(wire)
                2 -> if (wire == 0) size = reader.readVarint() else reader.skip(wire)
                3 -> if (wire == 2) senderName = reader.readString() else reader.skip(wire)
                4 -> if (wire == 0) modifiedAt = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TaildropFile(name, size, senderName, modifiedAt)
    }

    private fun parseTaildropReceivingFile(bytes: ByteArray): TaildropReceivingFile {
        val reader = ProtoWireReader(bytes)
        var name = ""
        var size = 0L
        var receivedBytes = 0L
        var senderID = ""
        var senderName = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) name = reader.readString() else reader.skip(wire)
                2 -> if (wire == 0) size = reader.readVarint() else reader.skip(wire)
                3 -> if (wire == 0) receivedBytes = reader.readVarint() else reader.skip(wire)
                4 -> if (wire == 2) senderID = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) senderName = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TaildropReceivingFile(name, size, receivedBytes, senderID, senderName)
    }

    fun parseDownloadTaildropFileChunk(bytes: ByteArray): TaildropDownloadChunkPayload {
        val reader = ProtoWireReader(bytes)
        var size = 0L
        var data = ByteArray(0)
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 0) size = reader.readVarint() else reader.skip(wire)
                2 -> if (wire == 2) data = reader.readBytes() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TaildropDownloadChunkPayload(size, data)
    }

    /**
     * TaildropSendClientMessage { oneof { TaildropSendStart start = 1; } }
     * TaildropSendStart { string endpointTag = 1; string peerStableID = 2; repeated TaildropOutgoingFile files = 3; }
     * TaildropOutgoingFile { string name = 1; int64 size = 2; }
     */
    fun buildTaildropSendStartFrame(
        endpointTag: String,
        peerStableID: String,
        files: List<TaildropOutgoingFileMeta>,
    ): ByteArray {
        val startOut = ByteArrayOutputStream()
        writeStringField(startOut, 1, endpointTag)
        writeStringField(startOut, 2, peerStableID)
        for (file in files) {
            val fOut = ByteArrayOutputStream()
            writeStringField(fOut, 1, file.name)
            if (file.size != 0L) {
                writeVarint(fOut, ((2 shl 3) or 0).toLong())
                writeVarint(fOut, file.size)
            }
            writeBytesField(startOut, 3, fOut.toByteArray())
        }
        val msgOut = ByteArrayOutputStream()
        writeBytesField(msgOut, 1, startOut.toByteArray())
        return wrapGrpcWebFrame(msgOut.toByteArray())
    }

    /** TaildropSendClientMessage { oneof { TaildropFileChunk chunk = 2; } } where TaildropFileChunk { bytes data = 1; } */
    fun buildTaildropFileChunkFrame(
        data: ByteArray,
        offset: Int = 0,
        length: Int = data.size,
    ): ByteArray {
        val slice = if (offset == 0 && length == data.size) data else data.copyOfRange(offset, offset + length)
        val chunkOut = ByteArrayOutputStream(slice.size + 8)
        writeBytesField(chunkOut, 1, slice)
        val msgOut = ByteArrayOutputStream(chunkOut.size() + 8)
        writeBytesField(msgOut, 2, chunkOut.toByteArray())
        return wrapGrpcWebFrame(msgOut.toByteArray())
    }

    /** TaildropSendClientMessage { oneof { TaildropFileDone fileDone = 3; } } */
    fun buildTaildropFileDoneFrame(): ByteArray {
        val msgOut = ByteArrayOutputStream(4)
        // field 3, wire type 2 (empty length-delimited TaildropFileDone)
        msgOut.write((3 shl 3) or 2)
        msgOut.write(0)
        return wrapGrpcWebFrame(msgOut.toByteArray())
    }

    /** TaildropSendServerMessage { oneof { TaildropSendProgress progress = 1; int64 receivedBytes = 2; } } */
    fun parseTaildropSendServerMessage(bytes: ByteArray): TaildropSendProgressPayload {
        val reader = ProtoWireReader(bytes)
        var fileIndex = -1
        var sentBytes = 0L
        var fileCompleted = false
        var receivedBytes = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) {
                    val pr = ProtoWireReader(reader.readBytes())
                    fileIndex = 0
                    while (pr.hasMore()) {
                        val (pTag, pWire) = pr.readTag() ?: break
                        when (pTag) {
                            1 -> if (pWire == 0) fileIndex = pr.readVarint().toInt() else pr.skip(pWire)
                            2 -> if (pWire == 0) sentBytes = pr.readVarint() else pr.skip(pWire)
                            3 -> if (pWire == 0) fileCompleted = pr.readVarint() != 0L else pr.skip(pWire)
                            else -> pr.skip(pWire)
                        }
                    }
                } else reader.skip(wire)
                2 -> if (wire == 0) receivedBytes = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TaildropSendProgressPayload(
            fileIndex = fileIndex,
            sentBytes = sentBytes,
            fileCompleted = fileCompleted,
            receivedBytes = receivedBytes,
        )
    }

    fun parseOpenConnectAuthChallenge(bytes: ByteArray): OpenConnectAuthChallenge {
        val reader = ProtoWireReader(bytes)
        var id = ""
        var banner = ""
        var message = ""
        var error = ""
        var form: OpenConnectAuthForm? = null
        var browser: OpenConnectBrowserRequest? = null
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) id = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) banner = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) message = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) form = parseOpenConnectAuthForm(reader.readBytes()) else reader.skip(wire)
                6 -> if (wire == 2) browser = parseOpenConnectBrowserRequest(reader.readBytes()) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenConnectAuthChallenge(id, banner, message, error, form, browser)
    }

    private fun parseOpenConnectAuthForm(bytes: ByteArray): OpenConnectAuthForm {
        val reader = ProtoWireReader(bytes)
        val fields = mutableListOf<OpenConnectAuthFormField>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                fields.add(parseOpenConnectAuthFormField(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return OpenConnectAuthForm(fields)
    }

    private fun parseOpenConnectAuthFormField(bytes: ByteArray): OpenConnectAuthFormField {
        val reader = ProtoWireReader(bytes)
        var submissionKey = ""
        var name = ""
        var label = ""
        var kind = ""
        var value = ""
        val options = mutableListOf<OpenConnectAuthFormChoice>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) submissionKey = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) name = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) label = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) kind = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) value = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) options.add(parseOpenConnectAuthFormChoice(reader.readBytes())) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenConnectAuthFormField(submissionKey, name, label, kind, value, options)
    }

    private fun parseOpenConnectAuthFormChoice(bytes: ByteArray): OpenConnectAuthFormChoice {
        val reader = ProtoWireReader(bytes)
        var value = ""
        var label = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) value = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) label = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenConnectAuthFormChoice(value, label)
    }

    private fun parseOpenConnectBrowserRequest(bytes: ByteArray): OpenConnectBrowserRequest {
        val reader = ProtoWireReader(bytes)
        var url = ""
        var finalURL = ""
        val cookieNames = mutableListOf<String>()
        val headerNames = mutableListOf<String>()
        val callbackURLPrefixes = mutableListOf<String>()
        val earlyCookieNames = mutableListOf<String>()
        var cacheID = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) url = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) finalURL = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) cookieNames.add(reader.readString()) else reader.skip(wire)
                4 -> if (wire == 2) headerNames.add(reader.readString()) else reader.skip(wire)
                5 -> if (wire == 2) callbackURLPrefixes.add(reader.readString()) else reader.skip(wire)
                6 -> if (wire == 2) earlyCookieNames.add(reader.readString()) else reader.skip(wire)
                7 -> if (wire == 2) cacheID = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenConnectBrowserRequest(url, finalURL, cookieNames, headerNames, callbackURLPrefixes, earlyCookieNames, cacheID)
    }

    /** OpenConnectAuthResponseSubmission { string endpointTag = 1; string challengeID = 2; OpenConnectAuthFormResponse form = 3; } */
    fun buildOpenConnectFormResponseSubmission(
        endpointTag: String,
        challengeID: String,
        values: Map<String, String>,
    ): ByteArray {
        val formOut = ByteArrayOutputStream()
        for ((k, v) in values) {
            val entryOut = ByteArrayOutputStream()
            writeStringField(entryOut, 1, k)
            writeStringField(entryOut, 2, v)
            writeBytesField(formOut, 1, entryOut.toByteArray())
        }
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        writeBytesField(out, 3, formOut.toByteArray())
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** OpenConnectAuthResponseSubmission { string endpointTag = 1; string challengeID = 2; OpenConnectBrowserResult browser = 4; } */
    fun buildOpenConnectBrowserResponseSubmission(
        endpointTag: String,
        challengeID: String,
        finalURL: String,
        cookies: List<Pair<String, String>>,
    ): ByteArray {
        val browserOut = ByteArrayOutputStream()
        writeStringField(browserOut, 1, finalURL)
        for ((name, value) in cookies) {
            val cOut = ByteArrayOutputStream()
            writeStringField(cOut, 1, name)
            writeStringField(cOut, 2, value)
            writeBytesField(browserOut, 2, cOut.toByteArray())
        }
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        writeBytesField(out, 4, browserOut.toByteArray())
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** OpenConnectAuthChallengeCancel { string endpointTag = 1; string challengeID = 2; } */
    fun buildOpenConnectAuthChallengeCancel(endpointTag: String, challengeID: String): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    fun parseOpenVPNChallenge(bytes: ByteArray): OpenVPNChallenge {
        val reader = ProtoWireReader(bytes)
        var id = ""
        var kind = ""
        var username = ""
        var message = ""
        var url = ""
        var secretMessage = ""
        var echo = false
        var previousError = ""
        var deadline = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) id = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) kind = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) username = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) message = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) url = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) secretMessage = reader.readString() else reader.skip(wire)
                7 -> if (wire == 0) echo = reader.readVarint() != 0L else reader.skip(wire)
                8 -> if (wire == 2) previousError = reader.readString() else reader.skip(wire)
                9 -> if (wire == 0) deadline = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return OpenVPNChallenge(id, kind, username, message, url, secretMessage, echo, previousError, deadline)
    }

    /** OpenVPNChallengeSubmission { string endpointTag = 1; string challengeID = 2; string username = 3; string password = 4; string secret = 5; } */
    fun buildOpenVPNChallengeSubmission(
        endpointTag: String,
        challengeID: String,
        username: String = "",
        password: String = "",
        secret: String = "",
    ): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        writeStringField(out, 3, username)
        writeStringField(out, 4, password)
        writeStringField(out, 5, secret)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** OpenVPNChallengeCancel { string endpointTag = 1; string challengeID = 2; } */
    fun buildOpenVPNChallengeCancel(endpointTag: String, challengeID: String): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** VPNStatusUpdate { repeated VPNEndpointStatus endpoints = 1; } */
    fun parseVpnStatusUpdate(bytes: ByteArray): List<VpnEndpointStatus> {
        val reader = ProtoWireReader(bytes)
        val endpoints = mutableListOf<VpnEndpointStatus>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                endpoints.add(parseVpnEndpointStatus(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return endpoints
    }

    fun parseVpnEndpointStatus(bytes: ByteArray): VpnEndpointStatus {
        val reader = ProtoWireReader(bytes)
        var endpointTag = ""
        var endpointType = ""
        var protocolName = ""
        var state = ""
        var stateText = ""
        var error = ""
        var lastError = ""
        var tunnelInfo: VpnTunnelInfo? = null
        var authChallenge: VpnAuthChallenge? = null
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) endpointTag = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) endpointType = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) protocolName = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) state = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) stateText = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                7 -> if (wire == 2) lastError = reader.readString() else reader.skip(wire)
                8 -> if (wire == 2) tunnelInfo = parseVpnTunnelInfo(reader.readBytes()) else reader.skip(wire)
                9 -> if (wire == 2) authChallenge = parseVpnAuthChallenge(reader.readBytes()) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnEndpointStatus(
            endpointTag = endpointTag,
            endpointType = endpointType,
            protocolName = protocolName,
            state = state,
            stateText = stateText,
            error = error,
            lastError = lastError,
            tunnelInfo = tunnelInfo,
            authChallenge = authChallenge,
        )
    }

    fun parseVpnTunnelInfo(bytes: ByteArray): VpnTunnelInfo {
        val reader = ProtoWireReader(bytes)
        var server = ""
        var transport = ""
        var network = ""
        var flavor = ""
        var cipher = ""
        var authMethod = ""
        var localAddress = ""
        var remoteAddress = ""
        val ipv4 = mutableListOf<String>()
        val ipv6 = mutableListOf<String>()
        val dns = mutableListOf<String>()
        var mtu = 0
        var connectedSince = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) server = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) transport = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) network = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) flavor = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) cipher = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) authMethod = reader.readString() else reader.skip(wire)
                7 -> if (wire == 2) localAddress = reader.readString() else reader.skip(wire)
                8 -> if (wire == 2) remoteAddress = reader.readString() else reader.skip(wire)
                9 -> if (wire == 2) ipv4.add(reader.readString()) else reader.skip(wire)
                10 -> if (wire == 2) ipv6.add(reader.readString()) else reader.skip(wire)
                11 -> if (wire == 2) dns.add(reader.readString()) else reader.skip(wire)
                12 -> if (wire == 0) mtu = reader.readVarint().toInt() else reader.skip(wire)
                13 -> if (wire == 0) connectedSince = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnTunnelInfo(
            server = server,
            transport = transport,
            network = network,
            flavor = flavor,
            cipher = cipher,
            authMethod = authMethod,
            localAddress = localAddress,
            remoteAddress = remoteAddress,
            ipv4 = ipv4,
            ipv6 = ipv6,
            dns = dns,
            mtu = mtu,
            connectedSince = connectedSince,
        )
    }

    fun parseVpnAuthChallenge(bytes: ByteArray): VpnAuthChallenge {
        val reader = ProtoWireReader(bytes)
        var id = ""
        var banner = ""
        var message = ""
        var error = ""
        var form: VpnAuthForm? = null
        var browser: VpnBrowserRequest? = null
        var openURL = ""
        var deadline = 0L
        var username = ""
        var links: VpnAuthLinks? = null
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) id = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) banner = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) message = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) form = parseVpnAuthForm(reader.readBytes()) else reader.skip(wire)
                6 -> if (wire == 2) browser = parseVpnBrowserRequest(reader.readBytes()) else reader.skip(wire)
                7 -> if (wire == 2) openURL = reader.readString() else reader.skip(wire)
                8 -> if (wire == 0) deadline = reader.readVarint() else reader.skip(wire)
                9 -> if (wire == 2) username = reader.readString() else reader.skip(wire)
                13 -> if (wire == 2) links = parseVpnAuthLinks(reader.readBytes()) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnAuthChallenge(
            id = id,
            banner = banner,
            message = message,
            error = error,
            form = form,
            browser = browser,
            openURL = openURL,
            deadline = deadline,
            username = username,
            links = links,
        )
    }

    private fun parseVpnAuthLinks(bytes: ByteArray): VpnAuthLinks {
        val reader = ProtoWireReader(bytes)
        val urls = mutableListOf<VpnAuthUrl>()
        var canRequestDeviceCode = false
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) urls.add(parseVpnAuthUrl(reader.readBytes())) else reader.skip(wire)
                2 -> if (wire == 0) canRequestDeviceCode = reader.readVarint() != 0L else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnAuthLinks(urls = urls, canRequestDeviceCode = canRequestDeviceCode)
    }

    private fun parseVpnAuthUrl(bytes: ByteArray): VpnAuthUrl {
        val reader = ProtoWireReader(bytes)
        var url = ""
        var local = false
        var code = ""
        var deadline = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) url = reader.readString() else reader.skip(wire)
                2 -> if (wire == 0) local = reader.readVarint() != 0L else reader.skip(wire)
                3 -> if (wire == 2) code = reader.readString() else reader.skip(wire)
                4 -> if (wire == 0) deadline = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnAuthUrl(url = url, local = local, code = code, deadline = deadline)
    }

    private fun parseVpnAuthForm(bytes: ByteArray): VpnAuthForm {
        val reader = ProtoWireReader(bytes)
        val fields = mutableListOf<VpnAuthFormField>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 1 && wire == 2) {
                fields.add(parseVpnAuthFormField(reader.readBytes()))
            } else {
                reader.skip(wire)
            }
        }
        return VpnAuthForm(fields)
    }

    private fun parseVpnAuthFormField(bytes: ByteArray): VpnAuthFormField {
        val reader = ProtoWireReader(bytes)
        var submissionKey = ""
        var name = ""
        var label = ""
        var kind = ""
        var value = ""
        val options = mutableListOf<VpnAuthFormChoice>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) submissionKey = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) name = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) label = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) kind = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) value = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) options.add(parseVpnAuthFormChoice(reader.readBytes())) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnAuthFormField(submissionKey, name, label, kind, value, options)
    }

    private fun parseVpnAuthFormChoice(bytes: ByteArray): VpnAuthFormChoice {
        val reader = ProtoWireReader(bytes)
        var value = ""
        var label = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) value = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) label = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnAuthFormChoice(value, label)
    }

    fun parseVpnBrowserRequest(bytes: ByteArray): VpnBrowserRequest {
        val reader = ProtoWireReader(bytes)
        var url = ""
        var storageID = ""
        var mode: VpnBrowserMode = VpnBrowserMode.Invalid
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) url = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) storageID = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) {
                    val prefixes = mutableListOf<String>()
                    val r = ProtoWireReader(reader.readBytes())
                    while (r.hasMore()) {
                        val (t, w) = r.readTag() ?: break
                        if (t == 1 && w == 2) prefixes.add(r.readString()) else r.skip(w)
                    }
                    mode = if (prefixes.any { it.isNotBlank() }) {
                        VpnBrowserMode.Callback(prefixes.filter { it.isNotBlank() })
                    } else {
                        VpnBrowserMode.Invalid
                    }
                } else reader.skip(wire)
                4 -> if (wire == 2) {
                    var finalURL = ""
                    val names = mutableListOf<String>()
                    val earlyNames = mutableListOf<String>()
                    val r = ProtoWireReader(reader.readBytes())
                    while (r.hasMore()) {
                        val (t, w) = r.readTag() ?: break
                        when (t) {
                            1 -> if (w == 2) finalURL = r.readString() else r.skip(w)
                            2 -> if (w == 2) names.add(r.readString()) else r.skip(w)
                            3 -> if (w == 2) earlyNames.add(r.readString()) else r.skip(w)
                            else -> r.skip(w)
                        }
                    }
                    // Allow empty finalURL for F5 SAML cookie completion (sing-box 6cb468d2a9)
                    val cleanNames = names.filter { it.isNotBlank() }
                    val cleanEarly = earlyNames.filter { it.isNotBlank() }
                    mode = if (cleanNames.isNotEmpty() || cleanEarly.isNotEmpty()) {
                        VpnBrowserMode.Cookie(finalURL, cleanNames, cleanEarly)
                    } else {
                        VpnBrowserMode.Invalid
                    }
                } else reader.skip(wire)
                5 -> if (wire == 2) {
                    val required = mutableListOf<String>()
                    val alternatives = mutableListOf<String>()
                    val r = ProtoWireReader(reader.readBytes())
                    while (r.hasMore()) {
                        val (t, w) = r.readTag() ?: break
                        when (t) {
                            1 -> if (w == 2) required.add(r.readString()) else r.skip(w)
                            2 -> if (w == 2) alternatives.add(r.readString()) else r.skip(w)
                            else -> r.skip(w)
                        }
                    }
                    val cleanReq = required.filter { it.isNotBlank() }
                    val cleanAlt = alternatives.filter { it.isNotBlank() }
                    mode = if (cleanReq.isNotEmpty() || cleanAlt.isNotEmpty()) {
                        VpnBrowserMode.Header(cleanReq, cleanAlt)
                    } else {
                        VpnBrowserMode.Invalid
                    }
                } else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return VpnBrowserRequest(url = url, storageID = storageID, mode = mode)
    }

    /** VPNAuthResponseSubmission { string endpointTag = 1; string challengeID = 2; VPNAuthFormResponse form = 3; } */
    fun buildVpnFormResponseSubmission(
        endpointTag: String,
        challengeID: String,
        values: Map<String, String>,
    ): ByteArray {
        val formOut = ByteArrayOutputStream()
        for ((k, v) in values) {
            val entryOut = ByteArrayOutputStream()
            writeStringField(entryOut, 1, k)
            writeStringField(entryOut, 2, v)
            writeBytesField(formOut, 1, entryOut.toByteArray())
        }
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        writeBytesField(out, 3, formOut.toByteArray())
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** VPNAuthResponseSubmission { string endpointTag = 1; string challengeID = 2; VPNBrowserResult browser = 4; } */
    fun buildVpnBrowserResponseSubmission(
        endpointTag: String,
        challengeID: String,
        finalURL: String,
        cookies: List<Pair<String, String>> = emptyList(),
        headers: List<VpnBrowserHeader> = emptyList(),
    ): ByteArray {
        val browserOut = ByteArrayOutputStream()
        writeStringField(browserOut, 1, finalURL)
        for ((name, value) in cookies) {
            val cOut = ByteArrayOutputStream()
            writeStringField(cOut, 1, name)
            writeStringField(cOut, 2, value)
            writeBytesField(browserOut, 2, cOut.toByteArray())
        }
        for (hdr in headers) {
            val hOut = ByteArrayOutputStream()
            writeStringField(hOut, 1, hdr.name)
            for (v in hdr.values) {
                writeStringField(hOut, 2, v)
            }
            writeBytesField(browserOut, 3, hOut.toByteArray())
        }
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        writeBytesField(out, 4, browserOut.toByteArray())
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** VPNAuthTarget { string endpointTag = 1; string challengeID = 2; } */
    fun buildVpnAuthTarget(endpointTag: String, challengeID: String): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, challengeID)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** Alias for CancelVPNAuthChallenge (VPNAuthTarget wire format). */
    fun buildVpnAuthChallengeCancel(endpointTag: String, challengeID: String): ByteArray =
        buildVpnAuthTarget(endpointTag, challengeID)

    /** NetBirdStatusRequest / NetBirdLoginRequest / NetBirdLogoutRequest { string endpointTag = 1; } */
    fun buildNetBirdEndpointRequest(endpointTag: String): ByteArray = buildStringFieldRequest(1, endpointTag)

    /** NetBirdPingRequest { string endpointTag = 1; string publicKey = 2; } */
    fun buildNetBirdPingRequest(endpointTag: String, publicKey: String): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeStringField(out, 2, publicKey)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** SetNetBirdExitNodeRequest { string endpointTag = 1; NetBirdExitNodeSelection selection = 2; } */
    fun buildSetNetBirdExitNodeRequest(endpointTag: String, selection: NetBirdExitNodeSelection): ByteArray {
        val selOut = ByteArrayOutputStream()
        writeStringField(selOut, 1, selection.mode)
        writeStringField(selOut, 2, selection.networkID)
        writeStringField(selOut, 3, selection.publicKey)
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        writeBytesField(out, 2, selOut.toByteArray())
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** SetNetBirdNetworksRequest { string endpointTag = 1; repeated string networkIDs = 2; bool enabled = 3; } */
    fun buildSetNetBirdNetworksRequest(
        endpointTag: String,
        networkIDs: List<String>,
        enabled: Boolean,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, endpointTag)
        for (id in networkIDs) {
            writeStringField(out, 2, id)
        }
        if (enabled) {
            writeVarint(out, ((3 shl 3) or 0).toLong())
            writeVarint(out, 1L)
        }
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** NetBirdEndpointStatus { VPNEndpointStatus status=1; NetBirdPeer self=2; repeated NetBirdPeer peers=3; NetBirdExitNodeStatus exitNode=4; repeated NetBirdNetwork exitNodes=5; repeated NetBirdNetwork networks=6; bool registered=7; } */
    fun parseNetBirdEndpointStatus(bytes: ByteArray): NetBirdEndpointStatus {
        val reader = ProtoWireReader(bytes)
        var status: VpnEndpointStatus? = null
        var self: NetBirdPeer? = null
        val peers = mutableListOf<NetBirdPeer>()
        var exitNode: NetBirdExitNodeStatus? = null
        val exitNodes = mutableListOf<NetBirdNetwork>()
        val networks = mutableListOf<NetBirdNetwork>()
        var registered = false
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) status = parseVpnEndpointStatus(reader.readBytes()) else reader.skip(wire)
                2 -> if (wire == 2) self = parseNetBirdPeer(reader.readBytes()) else reader.skip(wire)
                3 -> if (wire == 2) peers.add(parseNetBirdPeer(reader.readBytes())) else reader.skip(wire)
                4 -> if (wire == 2) exitNode = parseNetBirdExitNodeStatus(reader.readBytes()) else reader.skip(wire)
                5 -> if (wire == 2) exitNodes.add(parseNetBirdNetwork(reader.readBytes())) else reader.skip(wire)
                6 -> if (wire == 2) networks.add(parseNetBirdNetwork(reader.readBytes())) else reader.skip(wire)
                7 -> if (wire == 0) registered = reader.readVarint() != 0L else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdEndpointStatus(
            status = status,
            self = self,
            peers = peers,
            exitNode = exitNode,
            exitNodes = exitNodes,
            networks = networks,
            registered = registered,
        )
    }

    private fun parseNetBirdPeer(bytes: ByteArray): NetBirdPeer {
        val reader = ProtoWireReader(bytes)
        var publicKey = ""
        var hostName = ""
        var fqdn = ""
        var agentVersion = ""
        val netBirdIPs = mutableListOf<String>()
        var connection = ""
        var relayed = false
        var endpoint = ""
        var relayServer = ""
        var expired = false
        var exitNode = false
        var exitNodeOption = false
        var rxBytes = 0L
        var txBytes = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) publicKey = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) hostName = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) fqdn = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) agentVersion = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) netBirdIPs.add(reader.readString()) else reader.skip(wire)
                6 -> if (wire == 2) connection = reader.readString() else reader.skip(wire)
                7 -> if (wire == 0) relayed = reader.readVarint() != 0L else reader.skip(wire)
                8 -> if (wire == 2) endpoint = reader.readString() else reader.skip(wire)
                9 -> if (wire == 2) relayServer = reader.readString() else reader.skip(wire)
                10 -> if (wire == 0) expired = reader.readVarint() != 0L else reader.skip(wire)
                11 -> if (wire == 0) exitNode = reader.readVarint() != 0L else reader.skip(wire)
                12 -> if (wire == 0) exitNodeOption = reader.readVarint() != 0L else reader.skip(wire)
                13 -> if (wire == 0) rxBytes = reader.readVarint() else reader.skip(wire)
                14 -> if (wire == 0) txBytes = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdPeer(
            publicKey = publicKey,
            hostName = hostName,
            fqdn = fqdn,
            agentVersion = agentVersion,
            netBirdIPs = netBirdIPs,
            connection = connection,
            relayed = relayed,
            endpoint = endpoint,
            relayServer = relayServer,
            expired = expired,
            exitNode = exitNode,
            exitNodeOption = exitNodeOption,
            rxBytes = rxBytes,
            txBytes = txBytes,
        )
    }

    private fun parseNetBirdExitNodeStatus(bytes: ByteArray): NetBirdExitNodeStatus {
        val reader = ProtoWireReader(bytes)
        var selection: NetBirdExitNodeSelection? = null
        var defaultExitNode = ""
        var ipv4: NetBirdActiveExitNode? = null
        var ipv6: NetBirdActiveExitNode? = null
        var error = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) selection = parseNetBirdExitNodeSelection(reader.readBytes()) else reader.skip(wire)
                2 -> if (wire == 2) defaultExitNode = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) ipv4 = parseNetBirdActiveExitNode(reader.readBytes()) else reader.skip(wire)
                4 -> if (wire == 2) ipv6 = parseNetBirdActiveExitNode(reader.readBytes()) else reader.skip(wire)
                5 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdExitNodeStatus(
            selection = selection,
            defaultExitNode = defaultExitNode,
            ipv4 = ipv4,
            ipv6 = ipv6,
            error = error,
        )
    }

    private fun parseNetBirdExitNodeSelection(bytes: ByteArray): NetBirdExitNodeSelection {
        val reader = ProtoWireReader(bytes)
        var mode = ""
        var networkID = ""
        var publicKey = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) mode = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) networkID = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) publicKey = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdExitNodeSelection(mode = mode, networkID = networkID, publicKey = publicKey)
    }

    private fun parseNetBirdActiveExitNode(bytes: ByteArray): NetBirdActiveExitNode {
        val reader = ProtoWireReader(bytes)
        var networkID = ""
        var publicKey = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) networkID = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) publicKey = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdActiveExitNode(networkID = networkID, publicKey = publicKey)
    }

    private fun parseNetBirdNetwork(bytes: ByteArray): NetBirdNetwork {
        val reader = ProtoWireReader(bytes)
        var id = ""
        var enabled = false
        val routes = mutableListOf<NetBirdNetworkRoute>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) id = reader.readString() else reader.skip(wire)
                2 -> if (wire == 0) enabled = reader.readVarint() != 0L else reader.skip(wire)
                3 -> if (wire == 2) routes.add(parseNetBirdNetworkRoute(reader.readBytes())) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdNetwork(id = id, enabled = enabled, routes = routes)
    }

    private fun parseNetBirdNetworkRoute(bytes: ByteArray): NetBirdNetworkRoute {
        val reader = ProtoWireReader(bytes)
        var prefix = ""
        val domains = mutableListOf<String>()
        val addresses = mutableListOf<String>()
        val peers = mutableListOf<String>()
        var activePeer = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) prefix = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) domains.add(reader.readString()) else reader.skip(wire)
                3 -> if (wire == 2) addresses.add(reader.readString()) else reader.skip(wire)
                4 -> if (wire == 2) peers.add(reader.readString()) else reader.skip(wire)
                5 -> if (wire == 2) activePeer = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdNetworkRoute(
            prefix = prefix,
            domains = domains,
            addresses = addresses,
            peers = peers,
            activePeer = activePeer,
        )
    }

    /** NetBirdPingResponse { double latencyMs = 1; bool isDirect = 2; string endpoint = 3; string relayServer = 4; string error = 5; } */
    fun parseNetBirdPingResponse(bytes: ByteArray): NetBirdPingResponse {
        val reader = ProtoWireReader(bytes)
        var latencyMs = 0.0
        var isDirect = false
        var endpoint = ""
        var relayServer = ""
        var error = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 1) latencyMs = reader.readDouble() else reader.skip(wire)
                2 -> if (wire == 0) isDirect = reader.readVarint() != 0L else reader.skip(wire)
                3 -> if (wire == 2) endpoint = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) relayServer = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetBirdPingResponse(
            latencyMs = latencyMs,
            isDirect = isDirect,
            endpoint = endpoint,
            relayServer = relayServer,
            error = error,
        )
    }

    /** STUNTestRequest { string server = 1; string outboundTag = 2; } */
    fun buildSTUNTestRequest(server: String, outboundTag: String = ""): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, server)
        writeStringField(out, 2, outboundTag)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** STUNTestProgress */
    fun parseSTUNTestProgress(bytes: ByteArray): STUNTestProgressPayload {
        val reader = ProtoWireReader(bytes)
        var phase = 0
        var externalAddr = ""
        var latencyMs = 0
        var natMapping = 0
        var natFiltering = 0
        var isFinal = false
        var error = ""
        var natTypeSupported = false
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 0) phase = reader.readVarint().toInt() else reader.skip(wire)
                2 -> if (wire == 2) externalAddr = reader.readString() else reader.skip(wire)
                3 -> if (wire == 0) latencyMs = reader.readVarint().toInt() else reader.skip(wire)
                4 -> if (wire == 0) natMapping = reader.readVarint().toInt() else reader.skip(wire)
                5 -> if (wire == 0) natFiltering = reader.readVarint().toInt() else reader.skip(wire)
                6 -> if (wire == 0) isFinal = reader.readVarint() != 0L else reader.skip(wire)
                7 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                8 -> if (wire == 0) natTypeSupported = reader.readVarint() != 0L else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return STUNTestProgressPayload(
            phase = phase,
            externalAddr = externalAddr,
            latencyMs = latencyMs,
            natMapping = natMapping,
            natFiltering = natFiltering,
            isFinal = isFinal,
            error = error,
            natTypeSupported = natTypeSupported,
        )
    }

    /** NetworkQualityTestRequest { string configURL = 1; string outboundTag = 2; bool serial = 3; int32 maxRuntimeSeconds = 4; bool http3 = 5; } */
    fun buildNetworkQualityTestRequest(
        configURL: String,
        outboundTag: String = "",
        serial: Boolean = false,
        maxRuntimeSeconds: Int = 20,
        http3: Boolean = false,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        writeStringField(out, 1, configURL)
        writeStringField(out, 2, outboundTag)
        if (serial) {
            writeVarint(out, ((3 shl 3) or 0).toLong())
            writeVarint(out, 1L)
        }
        if (maxRuntimeSeconds > 0) {
            writeVarint(out, ((4 shl 3) or 0).toLong())
            writeVarint(out, maxRuntimeSeconds.toLong())
        }
        if (http3) {
            writeVarint(out, ((5 shl 3) or 0).toLong())
            writeVarint(out, 1L)
        }
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** NetworkQualityTestProgress */
    fun parseNetworkQualityProgress(bytes: ByteArray): NetworkQualityProgressPayload {
        val reader = ProtoWireReader(bytes)
        var phase = 0
        var downloadCapacity = 0L
        var uploadCapacity = 0L
        var downloadRPM = 0
        var uploadRPM = 0
        var idleLatencyMs = 0
        var elapsedMs = 0L
        var isFinal = false
        var error = ""
        var downloadCapacityAccuracy = 0
        var uploadCapacityAccuracy = 0
        var downloadRPMAccuracy = 0
        var uploadRPMAccuracy = 0
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 0) phase = reader.readVarint().toInt() else reader.skip(wire)
                2 -> if (wire == 0) downloadCapacity = reader.readVarint() else reader.skip(wire)
                3 -> if (wire == 0) uploadCapacity = reader.readVarint() else reader.skip(wire)
                4 -> if (wire == 0) downloadRPM = reader.readVarint().toInt() else reader.skip(wire)
                5 -> if (wire == 0) uploadRPM = reader.readVarint().toInt() else reader.skip(wire)
                6 -> if (wire == 0) idleLatencyMs = reader.readVarint().toInt() else reader.skip(wire)
                7 -> if (wire == 0) elapsedMs = reader.readVarint() else reader.skip(wire)
                8 -> if (wire == 0) isFinal = reader.readVarint() != 0L else reader.skip(wire)
                9 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                10 -> if (wire == 0) downloadCapacityAccuracy = reader.readVarint().toInt() else reader.skip(wire)
                11 -> if (wire == 0) uploadCapacityAccuracy = reader.readVarint().toInt() else reader.skip(wire)
                12 -> if (wire == 0) downloadRPMAccuracy = reader.readVarint().toInt() else reader.skip(wire)
                13 -> if (wire == 0) uploadRPMAccuracy = reader.readVarint().toInt() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return NetworkQualityProgressPayload(
            phase = phase,
            downloadCapacity = downloadCapacity,
            uploadCapacity = uploadCapacity,
            downloadRPM = downloadRPM,
            uploadRPM = uploadRPM,
            idleLatencyMs = idleLatencyMs,
            elapsedMs = elapsedMs,
            isFinal = isFinal,
            error = error,
            downloadCapacityAccuracy = downloadCapacityAccuracy,
            uploadCapacityAccuracy = uploadCapacityAccuracy,
            downloadRPMAccuracy = downloadRPMAccuracy,
            uploadRPMAccuracy = uploadRPMAccuracy,
        )
    }

    /** Log { repeated Message messages = 1; bool reset = 2; message Message { LogLevel level = 1; string message = 2; } } */
    fun parseLogBatch(bytes: ByteArray): DaemonLogBatchPayload {
        val reader = ProtoWireReader(bytes)
        val list = mutableListOf<DaemonLogEntry>()
        var reset = false
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) {
                    val msgReader = ProtoWireReader(reader.readBytes())
                    var level = 4
                    var message = ""
                    while (msgReader.hasMore()) {
                        val (mTag, mWire) = msgReader.readTag() ?: break
                        when (mTag) {
                            1 -> if (mWire == 0) level = msgReader.readVarint().toInt() else msgReader.skip(mWire)
                            2 -> if (mWire == 2) message = msgReader.readString() else msgReader.skip(mWire)
                            else -> msgReader.skip(mWire)
                        }
                    }
                    list.add(DaemonLogEntry(level = level, message = message))
                } else reader.skip(wire)
                2 -> if (wire == 0) reset = reader.readVarint() != 0L else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonLogBatchPayload(messages = list, reset = reset)
    }

    /** SetTailscaleExitNodeRequest { string endpointTag = 1; string stableID = 2; } */
    fun buildSetTailscaleExitNodeRequest(tag: String, exitNode: String): ByteArray {
        val tagBytes = tag.toByteArray(Charsets.UTF_8)
        val exitNodeBytes = exitNode.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        out.write((1 shl 3) or 2)
        writeVarint(out, tagBytes.size.toLong())
        out.write(tagBytes)
        out.write((2 shl 3) or 2)
        writeVarint(out, exitNodeBytes.size.toLong())
        out.write(exitNodeBytes)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** TailscaleLogoutRequest { string endpointTag = 1; } */
    fun buildTailscaleLogoutRequest(tag: String): ByteArray = buildStringFieldRequest(1, tag)

    /** TailscaleReauthenticateRequest { string endpointTag = 1; } */
    fun buildTailscaleReauthenticateRequest(tag: String): ByteArray = buildStringFieldRequest(1, tag)

    /** TailscalePingRequest { string endpointTag = 1; string peerIP = 2; } */
    fun buildTailscalePingRequest(tag: String, peerIP: String): ByteArray {
        val tagBytes = tag.toByteArray(Charsets.UTF_8)
        val ipBytes = peerIP.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        out.write((1 shl 3) or 2)
        writeVarint(out, tagBytes.size.toLong())
        out.write(tagBytes)
        out.write((2 shl 3) or 2)
        writeVarint(out, ipBytes.size.toLong())
        out.write(ipBytes)
        return wrapGrpcWebFrame(out.toByteArray())
    }

    /** TailscalePingResponse { double latencyMs = 1; bool isDirect = 2; string endpoint = 3; int32 derpRegionID = 4; string derpRegionCode = 5; string error = 6; string peerRelay = 7; } */
    fun parseTailscalePingResponse(bytes: ByteArray): TailscalePingResponsePayload {
        val reader = ProtoWireReader(bytes)
        var latencyMs = 0.0
        var isDirect = false
        var endpoint = ""
        var derpRegionID = 0
        var derpRegionCode = ""
        var error = ""
        var peerRelay = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 1) latencyMs = reader.readDouble() else reader.skip(wire)
                2 -> if (wire == 0) isDirect = reader.readVarint() != 0L else reader.skip(wire)
                3 -> if (wire == 2) endpoint = reader.readString() else reader.skip(wire)
                4 -> if (wire == 0) derpRegionID = reader.readVarint().toInt() else reader.skip(wire)
                5 -> if (wire == 2) derpRegionCode = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) error = reader.readString() else reader.skip(wire)
                7 -> if (wire == 2) peerRelay = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return TailscalePingResponsePayload(
            latencyMs = latencyMs,
            isDirect = isDirect,
            endpoint = endpoint,
            derpRegionID = derpRegionID,
            derpRegionCode = derpRegionCode,
            error = error,
            peerRelay = peerRelay,
        )
    }

    /** ClashModeStatus { repeated string modeList = 1; string currentMode = 2; } */
    fun parseClashModeStatus(bytes: ByteArray): ClashModeStatusPayload {
        val reader = ProtoWireReader(bytes)
        val modes = mutableListOf<String>()
        var current = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) modes.add(reader.readString()) else reader.skip(wire)
                2 -> if (wire == 2) current = reader.readString() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return ClashModeStatusPayload(modeList = modes, currentMode = current)
    }

    /** ClashMode { string mode = 3; } */
    fun parseClashMode(bytes: ByteArray): String {
        val reader = ProtoWireReader(bytes)
        var mode = ""
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            if (tag == 3 && wire == 2) {
                mode = reader.readString()
            } else {
                reader.skip(wire)
            }
        }
        return mode
    }

    fun parseConnectionEvents(bytes: ByteArray): DaemonConnectionEvents {
        val reader = ProtoWireReader(bytes)
        val events = mutableListOf<DaemonConnectionEvent>()
        var reset = false
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) events.add(parseConnectionEvent(reader.readBytes())) else reader.skip(wire)
                2 -> if (wire == 0) reset = reader.readVarint() != 0L else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonConnectionEvents(events = events, reset = reset)
    }

    fun parseConnectionEvent(bytes: ByteArray): DaemonConnectionEvent {
        val reader = ProtoWireReader(bytes)
        var type = 0
        var id = ""
        var connection: DaemonConnection? = null
        var uplinkDelta = 0L
        var downlinkDelta = 0L
        var closedAt = 0L
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 0) type = reader.readVarint().toInt() else reader.skip(wire)
                2 -> if (wire == 2) id = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) connection = parseConnection(reader.readBytes()) else reader.skip(wire)
                4 -> if (wire == 0) uplinkDelta = reader.readVarint() else reader.skip(wire)
                5 -> if (wire == 0) downlinkDelta = reader.readVarint() else reader.skip(wire)
                6 -> if (wire == 0) closedAt = reader.readVarint() else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonConnectionEvent(
            type = type,
            id = id,
            connection = connection,
            uplinkDelta = uplinkDelta,
            downlinkDelta = downlinkDelta,
            closedAt = closedAt,
        )
    }

    fun parseConnection(bytes: ByteArray): DaemonConnection {
        val reader = ProtoWireReader(bytes)
        var id = ""
        var inbound = ""
        var inboundType = ""
        var ipVersion = 0
        var network = ""
        var source = ""
        var destination = ""
        var domain = ""
        var protocol = ""
        var user = ""
        var fromOutbound = ""
        var createdAt = 0L
        var closedAt = 0L
        var uplink = 0L
        var downlink = 0L
        var uplinkTotal = 0L
        var downlinkTotal = 0L
        var rule = ""
        var outbound = ""
        var outboundType = ""
        val chainList = mutableListOf<String>()
        var processInfo: DaemonProcessInfo? = null
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 2) id = reader.readString() else reader.skip(wire)
                2 -> if (wire == 2) inbound = reader.readString() else reader.skip(wire)
                3 -> if (wire == 2) inboundType = reader.readString() else reader.skip(wire)
                4 -> if (wire == 0) ipVersion = reader.readVarint().toInt() else reader.skip(wire)
                5 -> if (wire == 2) network = reader.readString() else reader.skip(wire)
                6 -> if (wire == 2) source = reader.readString() else reader.skip(wire)
                7 -> if (wire == 2) destination = reader.readString() else reader.skip(wire)
                8 -> if (wire == 2) domain = reader.readString() else reader.skip(wire)
                9 -> if (wire == 2) protocol = reader.readString() else reader.skip(wire)
                10 -> if (wire == 2) user = reader.readString() else reader.skip(wire)
                11 -> if (wire == 2) fromOutbound = reader.readString() else reader.skip(wire)
                12 -> if (wire == 0) createdAt = reader.readVarint() else reader.skip(wire)
                13 -> if (wire == 0) closedAt = reader.readVarint() else reader.skip(wire)
                14 -> if (wire == 0) uplink = reader.readVarint() else reader.skip(wire)
                15 -> if (wire == 0) downlink = reader.readVarint() else reader.skip(wire)
                16 -> if (wire == 0) uplinkTotal = reader.readVarint() else reader.skip(wire)
                17 -> if (wire == 0) downlinkTotal = reader.readVarint() else reader.skip(wire)
                18 -> if (wire == 2) rule = reader.readString() else reader.skip(wire)
                19 -> if (wire == 2) outbound = reader.readString() else reader.skip(wire)
                20 -> if (wire == 2) outboundType = reader.readString() else reader.skip(wire)
                21 -> if (wire == 2) chainList.add(reader.readString()) else reader.skip(wire)
                22 -> if (wire == 2) processInfo = parseProcessInfo(reader.readBytes()) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonConnection(
            id = id,
            inbound = inbound,
            inboundType = inboundType,
            ipVersion = ipVersion,
            network = network,
            source = source,
            destination = destination,
            domain = domain,
            protocol = protocol,
            user = user,
            fromOutbound = fromOutbound,
            createdAt = createdAt,
            closedAt = closedAt,
            uplink = uplink,
            downlink = downlink,
            uplinkTotal = uplinkTotal,
            downlinkTotal = downlinkTotal,
            rule = rule,
            outbound = outbound,
            outboundType = outboundType,
            chainList = chainList,
            processInfo = processInfo,
        )
    }

    fun parseProcessInfo(bytes: ByteArray): DaemonProcessInfo {
        val reader = ProtoWireReader(bytes)
        var processId = 0
        var userId = 0
        var userName = ""
        var processPath = ""
        val packageNames = mutableListOf<String>()
        while (reader.hasMore()) {
            val (tag, wire) = reader.readTag() ?: break
            when (tag) {
                1 -> if (wire == 0) processId = reader.readVarint().toInt() else reader.skip(wire)
                2 -> if (wire == 0) userId = reader.readVarint().toInt() else reader.skip(wire)
                3 -> if (wire == 2) userName = reader.readString() else reader.skip(wire)
                4 -> if (wire == 2) processPath = reader.readString() else reader.skip(wire)
                5 -> if (wire == 2) packageNames.add(reader.readString()) else reader.skip(wire)
                else -> reader.skip(wire)
            }
        }
        return DaemonProcessInfo(
            processId = processId,
            userId = userId,
            userName = userName,
            processPath = processPath,
            packageNames = packageNames,
        )
    }
}

fun formatBound(name: String, type: String): String {
    if (name.isEmpty()) return type
    if (type.isEmpty()) return name
    return "$name/$type"
}

fun formatConnectionTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(epochMillis))
}

fun DaemonConnection.processNames(): List<String>? {
    val info = processInfo ?: return null
    if (info.packageNames.isNotEmpty()) return info.packageNames
    return info.processPath.takeIf { it.isNotEmpty() }?.let(::listOf)
}

fun DaemonConnection.processUid(): Int {
    val info = processInfo ?: return -1
    return if (info.packageNames.isNotEmpty()) info.userId else info.processId
}

fun DaemonConnection.toConnectionItem(): ConnectionItem {
    val (srcIp, srcPort) = splitAddress(source) ?: (source to "")
    val (dstIp, dstPort) = splitAddress(destination) ?: (destination to "")
    val procs = processNames().orEmpty()
    val hops = chainList.asReversed()
    val closedFormatted = formatConnectionTime(closedAt)
    return ConnectionItem(
        id = id,
        host = domain,
        destinationPort = dstPort,
        network = network,
        type = inboundType,
        rule = rule.ifEmpty { "final" },
        rulePayload = "",
        chains = hops,
        upload = uplinkTotal,
        download = downlinkTotal,
        start = formatConnectionTime(createdAt),
        uploadSpeed = uplink,
        downloadSpeed = downlink,
        sourceIP = srcIp,
        sourcePort = srcPort,
        destinationIP = dstIp,
        process = procs.firstOrNull().orEmpty(),
        processPath = processInfo?.processPath.orEmpty(),
        uid = processUid(),
        isClosed = closedFormatted.isNotEmpty(),
        closedAt = closedFormatted,
        inbound = inbound,
        inboundType = inboundType,
        ipVersion = ipVersion.takeIf { it > 0 },
        protocol = protocol,
        outbound = outbound,
        outboundType = outboundType,
        src = source,
        dst = destination,
        processes = procs,
        createdAtMillis = createdAt,
        closedAtMillis = closedAt,
    )
}

class DaemonConnectionTracker(
    private val intervalSeconds: Double = 1.0,
    private val maxClosedConnections: Int = 1000,
) {
    private val connections = LinkedHashMap<String, ConnectionItem>()
    private val closedOrder = ArrayDeque<String>()

    @Synchronized
    fun clear(): List<ConnectionItem> {
        connections.clear()
        closedOrder.clear()
        return emptyList()
    }

    @Synchronized
    fun apply(events: DaemonConnectionEvents): List<ConnectionItem>? {
        if (events.reset) {
            connections.clear()
            closedOrder.clear()
            for (event in events.events) {
                if (event.type != DaemonConnectionEventType.NEW) continue
                val conn = event.connection ?: continue
                putConnection(event.id, conn.toConnectionItem())
            }
            evictClosed()
            return snapshot()
        }

        var changed = false
        for (event in events.events) {
            when (event.type) {
                DaemonConnectionEventType.NEW -> {
                    val conn = event.connection ?: continue
                    putConnection(event.id, conn.toConnectionItem())
                    changed = true
                }

                DaemonConnectionEventType.UPDATE -> {
                    val current = connections[event.id] ?: continue
                    val hasTraffic = event.uplinkDelta > 0L || event.downlinkDelta > 0L
                    val wasIdle = current.uploadSpeed == 0L && current.downloadSpeed == 0L
                    if (!hasTraffic && wasIdle) continue
                    connections[event.id] = current.copy(
                        upload = current.upload + event.uplinkDelta,
                        download = current.download + event.downlinkDelta,
                        uploadSpeed = (event.uplinkDelta / intervalSeconds).toLong(),
                        downloadSpeed = (event.downlinkDelta / intervalSeconds).toLong(),
                    )
                    changed = true
                }

                DaemonConnectionEventType.CLOSED -> {
                    val closedStr = formatConnectionTime(event.closedAt)
                    if (closedStr.isBlank()) continue
                    val current = connections[event.id] ?: continue
                    if (current.closedAt == closedStr) continue
                    putConnection(
                        event.id,
                        current.copy(
                            isClosed = true,
                            closedAt = closedStr,
                            closedAtMillis = event.closedAt,
                            uploadSpeed = 0L,
                            downloadSpeed = 0L,
                        ),
                    )
                    changed = true
                }
            }
        }
        if (!changed) return null
        evictClosed()
        return snapshot()
    }

    private fun putConnection(id: String, item: ConnectionItem) {
        connections[id] = item
        if (item.isClosed) {
            closedOrder.addLast(id)
        }
    }

    private fun evictClosed() {
        while (closedOrder.size > maxClosedConnections) {
            val id = closedOrder.removeFirst()
            if (connections[id]?.isClosed == true) {
                connections.remove(id)
            }
        }
    }

    @Synchronized
    fun snapshot(): List<ConnectionItem> = connections.values.toList()
}
