package io.nekohasekai.sagernet

import io.nekohasekai.sagernet.api.ConnectionItem
import io.nekohasekai.sagernet.api.DaemonConnectionEventType
import io.nekohasekai.sagernet.api.DaemonConnectionTracker
import io.nekohasekai.sagernet.api.DaemonProto
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.OpenConnectEndpointStatus
import io.nekohasekai.sagernet.api.OpenVPNEndpointStatus
import io.nekohasekai.sagernet.api.ProtoWireReader
import io.nekohasekai.sagernet.api.ProxyGroupItem
import io.nekohasekai.sagernet.api.TaildropOutgoingFileMeta
import io.nekohasekai.sagernet.api.TailscaleEndpointStatus
import io.nekohasekai.sagernet.api.TailscalePeer
import io.nekohasekai.sagernet.api.VpnBrowserHeader
import io.nekohasekai.sagernet.api.VpnBrowserMode
import io.nekohasekai.sagernet.api.VpnEndpointStatus
import io.nekohasekai.sagernet.ui.sortProxyGroupNodes
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.isLocalTcpPortAvailable
import io.nekohasekai.sagernet.fmt.mieru.MieruBean
import io.nekohasekai.sagernet.fmt.openvpn.OpenVPNBean
import io.nekohasekai.sagernet.fmt.openvpn.buildSingBoxEndpointOpenVPNBean
import io.nekohasekai.sagernet.fmt.pickAvailableLocalTcpPort
import io.nekohasekai.sagernet.fmt.shadowquic.ShadowQUICBean
import io.nekohasekai.sagernet.fmt.shadowsocks.ShadowsocksBean
import io.nekohasekai.sagernet.fmt.shadowsocksr.ShadowsocksRBean
import io.nekohasekai.sagernet.fmt.snell.SnellBean
import io.nekohasekai.sagernet.fmt.tailscale.TailscaleBean
import io.nekohasekai.sagernet.fmt.tailscale.buildSingBoxEndpointTailscaleBean
import io.nekohasekai.sagernet.fmt.tailscale.formatAndroidDeviceHostname
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelBean
import io.nekohasekai.sagernet.fmt.v2ray.VMessBean
import java.net.InetSocketAddress
import java.net.ServerSocket
import io.nekohasekai.sagernet.ui.ConnectionField
import io.nekohasekai.sagernet.ui.createRouteDraft
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.checkEmpty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DashboardParityTest {

    private fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        DaemonProto.writeVarint(out, value)
    }

    private fun writeTag(out: ByteArrayOutputStream, fieldNumber: Int, wireType: Int) {
        writeVarint(out, ((fieldNumber shl 3) or wireType).toLong())
    }

    private fun writeString(out: ByteArrayOutputStream, fieldNumber: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeTag(out, fieldNumber, 2)
        writeVarint(out, bytes.size.toLong())
        out.write(bytes)
    }

    private fun writeBytes(out: ByteArrayOutputStream, fieldNumber: Int, value: ByteArray) {
        writeTag(out, fieldNumber, 2)
        writeVarint(out, value.size.toLong())
        out.write(value)
    }

    private fun writeInt(out: ByteArrayOutputStream, fieldNumber: Int, value: Long) {
        writeTag(out, fieldNumber, 0)
        writeVarint(out, value)
    }

    @Test
    fun clashModeProto_encodesAndDecodesTag3AndModeList() {
        val frame = DaemonProto.buildSetClashModeRequest("global")
        assertEquals(0.toByte(), frame[0])
        val payload = frame.copyOfRange(5, frame.size)
        // Tag 3, wire type 2 => (3 << 3) | 2 = 0x1A
        assertEquals(0x1A.toByte(), payload[0])
        assertEquals("global", DaemonProto.parseClashMode(payload))

        val statusOut = ByteArrayOutputStream()
        writeString(statusOut, 1, "Rule")
        writeString(statusOut, 1, "global")
        writeString(statusOut, 1, "direct")
        writeString(statusOut, 2, "global")
        val status = DaemonProto.parseClashModeStatus(statusOut.toByteArray())
        assertEquals(listOf("Rule", "global", "direct"), status.modeList)
        assertEquals("global", status.currentMode)
    }

    @Test
    fun connectionEvents_decodeFullFieldsTrackUpdatesAndEvictClosed() {
        val procOut = ByteArrayOutputStream()
        writeInt(procOut, 1, 4242)
        writeInt(procOut, 2, 10234)
        writeString(procOut, 4, "/data/app/chrome")
        writeString(procOut, 5, "com.android.chrome")

        val connOut = ByteArrayOutputStream()
        writeString(connOut, 1, "uuid-1")
        writeString(connOut, 2, "tun-in")
        writeString(connOut, 3, "tun")
        writeInt(connOut, 4, 6)
        writeString(connOut, 5, "tcp")
        writeString(connOut, 6, "[fd00::1]:54321")
        writeString(connOut, 7, "142.250.190.46:443")
        writeString(connOut, 8, "www.google.com")
        writeString(connOut, 9, "tls")
        writeInt(connOut, 12, 1_700_000_000_000L)
        writeInt(connOut, 14, 128L)
        writeInt(connOut, 15, 512L)
        writeInt(connOut, 16, 1024L)
        writeInt(connOut, 17, 2048L)
        writeString(connOut, 18, "geosite-google")
        writeString(connOut, 19, "proxy-main")
        writeString(connOut, 20, "vless")
        writeString(connOut, 21, "node-hk")
        writeString(connOut, 21, "proxy-group")
        writeBytes(connOut, 22, procOut.toByteArray())

        val newEventOut = ByteArrayOutputStream()
        writeInt(newEventOut, 1, DaemonConnectionEventType.NEW.toLong())
        writeString(newEventOut, 2, "uuid-1")
        writeBytes(newEventOut, 3, connOut.toByteArray())

        val eventsOut = ByteArrayOutputStream()
        writeBytes(eventsOut, 1, newEventOut.toByteArray())
        writeInt(eventsOut, 2, 1L) // reset = true

        val parsed = DaemonProto.parseConnectionEvents(eventsOut.toByteArray())
        assertTrue(parsed.reset)
        assertEquals(1, parsed.events.size)

        val tracker = DaemonConnectionTracker(intervalSeconds = 1.0, maxClosedConnections = 1)
        val initialList = tracker.apply(parsed)
        assertNotNull(initialList)
        val item = initialList!!.single()
        assertEquals("uuid-1", item.id)
        assertEquals("tun-in/tun", item.inboundLabel)
        assertEquals(6, item.ipVersion)
        assertEquals("tcp", item.network)
        assertEquals("tls", item.protocol)
        assertEquals("fd00::1", item.sourceIP)
        assertEquals("54321", item.sourcePort)
        assertEquals("142.250.190.46", item.destinationIP)
        assertEquals("443", item.destinationPort)
        assertEquals("www.google.com", item.host)
        assertEquals("geosite-google", item.matchedRuleOrFinal)
        assertEquals("proxy-main/vless", item.outboundLabel)
        // chainList in dialing->matched order gets reversed to traffic order
        assertEquals(listOf("proxy-group", "node-hk"), item.chains)
        assertEquals(10234, item.uid)
        assertEquals(listOf("com.android.chrome"), item.processes)
        assertFalse(item.isClosed)

        // UPDATE event
        val updateEventOut = ByteArrayOutputStream()
        writeInt(updateEventOut, 1, DaemonConnectionEventType.UPDATE.toLong())
        writeString(updateEventOut, 2, "uuid-1")
        writeInt(updateEventOut, 4, 250L)
        writeInt(updateEventOut, 5, 750L)
        val updBatchOut = ByteArrayOutputStream()
        writeBytes(updBatchOut, 1, updateEventOut.toByteArray())
        val updated = tracker.apply(DaemonProto.parseConnectionEvents(updBatchOut.toByteArray()))!!.single()
        assertEquals(1274L, updated.upload)
        assertEquals(2798L, updated.download)
        assertEquals(250L, updated.uploadSpeed)
        assertEquals(750L, updated.downloadSpeed)

        // CLOSED event
        val closeEventOut = ByteArrayOutputStream()
        writeInt(closeEventOut, 1, DaemonConnectionEventType.CLOSED.toLong())
        writeString(closeEventOut, 2, "uuid-1")
        writeInt(closeEventOut, 6, 1_700_000_060_000L)
        val closeBatchOut = ByteArrayOutputStream()
        writeBytes(closeBatchOut, 1, closeEventOut.toByteArray())
        val closed = tracker.apply(DaemonProto.parseConnectionEvents(closeBatchOut.toByteArray()))!!.single()
        assertTrue(closed.isClosed)
        assertTrue(closed.closedAt.isNotEmpty())
        assertEquals(0L, closed.uploadSpeed)
        assertEquals(0L, closed.downloadSpeed)
    }

    @Test
    fun processInfo_omittedUserIdZeroStillMapsToRootUidWhenPackagePresent() {
        val procOut = ByteArrayOutputStream()
        writeString(procOut, 5, "android") // userId=0 omitted by proto3
        val proc = DaemonProto.parseProcessInfo(procOut.toByteArray())
        assertEquals(0, proc.userId)
        assertEquals(listOf("android"), proc.packageNames)
    }

    @Test
    fun createRouteDraft_populatesOnlySelectedFields() {
        val item = ConnectionItem(
            id = "conn-123",
            host = "example.com",
            destinationPort = "443",
            network = "TCP",
            type = "tun",
            rule = "",
            chains = listOf("selector", "node"),
            upload = 100,
            download = 200,
            start = "2026-11-27 12:00:00",
            sourceIP = "::1",
            sourcePort = "50000",
            destinationIP = "2001:db8::1",
            protocol = "tls",
            src = "[::1]:50000",
            dst = "[2001:db8::1]:443",
            processes = listOf("org.example.app"),
        )

        val draft = createRouteDraft(
            setOf(
                ConnectionField.HOST,
                ConnectionField.DESTINATION,
                ConnectionField.SOURCE,
                ConnectionField.NETWORK,
                ConnectionField.PROTOCOL,
                ConnectionField.PROCESS,
            ),
            item,
        )

        assertEquals("conn-123", draft.name)
        assertEquals("full:example.com", draft.domains)
        assertEquals("2001:db8::1", draft.ip)
        assertEquals("443", draft.port)
        assertEquals("::1", draft.source)
        assertEquals("50000", draft.sourcePort)
        assertEquals("tcp", draft.network)
        assertEquals("tls", draft.protocol)
        assertEquals(setOf("org.example.app"), draft.packages)

        val hostOnly = createRouteDraft(setOf(ConnectionField.HOST), item)
        assertEquals("full:example.com", hostOnly.domains)
        assertEquals("", hostOnly.ip)
        assertEquals("", hostOnly.network)
        assertTrue(hostOnly.packages.isEmpty())
    }

    @Test
    fun singBoxOptions_clashModeAndProtocolRulesAreNotTreatedAsEmpty() {
        val routeRule = SingBoxOptions.Rule_DefaultOptions().apply {
            clash_mode = "global"
        }
        assertFalse(routeRule.checkEmpty())

        val protoRule = SingBoxOptions.Rule_DefaultOptions().apply {
            protocol = listOf("tls")
        }
        assertFalse(protoRule.checkEmpty())

        val dnsRule = SingBoxOptions.DNSRule_DefaultOptions().apply {
            clash_mode = "direct"
        }
        assertFalse(dnsRule.checkEmpty())
    }

    @Test
    fun tailscaleReauthenticate_protoAndVisibilityRulesMatchHusi() {
        val frame = DaemonProto.buildTailscaleReauthenticateRequest("ts-ep")
        assertEquals(0.toByte(), frame[0])
        val payload = frame.copyOfRange(5, frame.size)
        // field 1, wire type 2 => 0x0A, len=5, "ts-ep"
        assertEquals(0x0A.toByte(), payload[0])
        assertEquals(5.toByte(), payload[1])
        assertEquals("ts-ep", String(payload, 2, 5, Charsets.UTF_8))

        val epOut = ByteArrayOutputStream()
        writeString(epOut, 1, "ts-ep")
        writeString(epOut, 2, "NeedsLogin")
        writeInt(epOut, 10, 0L) // keyAuth = false
        val updateOut = ByteArrayOutputStream()
        writeBytes(updateOut, 1, epOut.toByteArray())
        val parsed = DashboardDaemonClient.parseTailscaleStatusUpdate(updateOut.toByteArray()).single()
        assertFalse(parsed.keyAuth)
        assertTrue(parsed.canReauthenticate)
        assertFalse(parsed.canLogout)

        // NeedsLogin with authUrl present -> no reauthenticate button (authUrl buttons shown instead)
        assertFalse(parsed.copy(authUrl = "https://login.tailscale.com/a/123").canReauthenticate)
        // keyAuth = true -> neither reauthenticate nor logout
        assertFalse(parsed.copy(keyAuth = true).canReauthenticate)
        assertFalse(TailscaleEndpointStatus(backendState = "Running", keyAuth = true).canReauthenticate)
        assertFalse(TailscaleEndpointStatus(backendState = "Running", keyAuth = true).canLogout)
        // Running + interactive auth -> both reauthenticate and logout (on self peer detail)
        assertTrue(TailscaleEndpointStatus(backendState = "Running", keyAuth = false).canReauthenticate)
        assertTrue(TailscaleEndpointStatus(backendState = "Running", keyAuth = false).canLogout)
        assertTrue(TailscaleEndpointStatus(backendState = "Running", keyAuth = false).canInteractiveAuthOnSelf)
        assertFalse(TailscaleEndpointStatus(backendState = "Running", keyAuth = false).canReauthenticateOnEndpoint)
        assertTrue(TailscaleEndpointStatus(backendState = "NeedsLogin", keyAuth = false, authUrl = "").canReauthenticateOnEndpoint)
        assertFalse(TailscaleEndpointStatus(backendState = "NeedsLogin", keyAuth = false, authUrl = "https://login.tailscale.com/a/123").canReauthenticateOnEndpoint)
    }

    @Test
    fun tailscaleDisconnect_clearsEndpointStates() {
        DashboardDaemonClient.tailscaleEndpoints.value = listOf(
            TailscaleEndpointStatus(tag = "g-65", backendState = "Running"),
        )
        DashboardDaemonClient.vpnEndpoints.value = listOf(
            VpnEndpointStatus(endpointTag = "g-68", protocolName = "SSTP", state = "connected"),
        )
        DashboardDaemonClient.openConnectEndpoints.value = listOf(
            OpenConnectEndpointStatus(tag = "g-66", state = "connected"),
        )
        DashboardDaemonClient.openVPNEndpoints.value = listOf(
            OpenVPNEndpointStatus(tag = "g-67", state = "connected"),
        )

        DashboardDaemonClient.onServiceStateChanged(false)

        assertTrue(DashboardDaemonClient.tailscaleEndpoints.value.isEmpty())
        assertTrue(DashboardDaemonClient.vpnEndpoints.value.isEmpty())
        assertTrue(DashboardDaemonClient.openConnectEndpoints.value.isEmpty())
        assertTrue(DashboardDaemonClient.openVPNEndpoints.value.isEmpty())
    }

    @Test
    fun tailscaleHostname_usesAndroidDeviceModelWhenUnset() {
        assertEquals(
            "OnePlus PGP110",
            formatAndroidDeviceHostname(deviceName = null, manufacturer = "OnePlus", model = "OnePlus PGP110"),
        )
        assertEquals(
            "My Phone",
            formatAndroidDeviceHostname(deviceName = "My Phone", manufacturer = "OnePlus", model = "PGP110"),
        )
        assertEquals(
            "OnePlus PGP110",
            formatAndroidDeviceHostname(deviceName = "localhost", manufacturer = "OnePlus", model = "PGP110"),
        )

        val defaultBean = TailscaleBean().apply { initializeDefaultValues() }
        val builtDefault = buildSingBoxEndpointTailscaleBean(
            bean = defaultBean,
            fallbackHostname = "OnePlus PGP110",
        )
        assertEquals("OnePlus PGP110", builtDefault.hostname)

        val customBean = TailscaleBean().apply {
            initializeDefaultValues()
            hostname = "custom-host"
        }
        val builtCustom = buildSingBoxEndpointTailscaleBean(
            bean = customBean,
            fallbackHostname = "OnePlus PGP110",
        )
        assertEquals("custom-host", builtCustom.hostname)
    }

    @Test
    fun tailscalePeerAndPingProto_matchHusiParity() {
        val selfOut = ByteArrayOutputStream()
        writeString(selfOut, 1, "localhost")
        writeString(selfOut, 2, "oneplus-pgp110.tail123.ts.net.")
        writeString(selfOut, 3, "android")
        writeString(selfOut, 4, "100.64.0.1")
        writeInt(selfOut, 5, 1L)
        writeString(selfOut, 12, "stable-self")
        writeInt(selfOut, 15, 1L) // shareeNode = true

        val epOut = ByteArrayOutputStream()
        writeString(epOut, 1, "g-65")
        writeString(epOut, 2, "Running")
        writeString(epOut, 5, "example.com")
        writeBytes(epOut, 7, selfOut.toByteArray())

        val updateOut = ByteArrayOutputStream()
        writeBytes(updateOut, 1, epOut.toByteArray())

        val parsed = DashboardDaemonClient.parseTailscaleStatusUpdate(updateOut.toByteArray()).single()
        val selfPeer = parsed.self!!
        assertEquals("oneplus-pgp110.tail123.ts.net", selfPeer.magicDnsName)
        assertEquals("oneplus-pgp110", selfPeer.displayName)
        assertEquals("oneplus-pgp110.tail123.ts.net", selfPeer.peerId)
        assertTrue(selfPeer.shareeNode)
        assertEquals(selfPeer, parsed.findPeer(selfPeer.peerId))

        // Ping request & response
        val pingReq = DaemonProto.buildTailscalePingRequest("g-65", "100.64.0.2")
        assertEquals(0.toByte(), pingReq[0])
        val pingRespOut = ByteArrayOutputStream()
        writeTag(pingRespOut, 1, 1) // double latencyMs
        val bits = java.lang.Double.doubleToRawLongBits(23.5)
        for (i in 0 until 8) pingRespOut.write(((bits ushr (i * 8)) and 0xFFL).toInt())
        writeInt(pingRespOut, 2, 1L) // isDirect = true
        writeString(pingRespOut, 3, "198.51.100.10:41641")
        writeString(pingRespOut, 5, "tok")
        val pingResp = DaemonProto.parseTailscalePingResponse(pingRespOut.toByteArray())
        assertEquals(23.5, pingResp.latencyMs, 0.001)
        assertTrue(pingResp.isDirect)
        assertEquals("198.51.100.10:41641", pingResp.endpoint)
        assertEquals("tok", pingResp.derpRegionCode)
    }

    @Test
    fun daemonStatusAndGroupsProto_decodesAndPopulatesStateWithoutClashApi() {
        val statusOut = ByteArrayOutputStream()
        writeInt(statusOut, 1, 64L * 1024 * 1024) // memory
        writeInt(statusOut, 2, 128L) // real goroutines
        writeInt(statusOut, 3, 5L)
        writeInt(statusOut, 4, 7L)
        writeInt(statusOut, 5, 1L) // trafficAvailable
        writeInt(statusOut, 6, 1500L) // uplink
        writeInt(statusOut, 7, 4500L) // downlink
        writeInt(statusOut, 8, 10000L) // uplinkTotal
        writeInt(statusOut, 9, 50000L) // downlinkTotal

        val parsedStatus = DaemonProto.parseStatus(statusOut.toByteArray())
        assertEquals(64L * 1024 * 1024, parsedStatus.memory)
        assertEquals(128, parsedStatus.goroutines)
        assertTrue(parsedStatus.trafficAvailable)
        assertEquals(1500L, parsedStatus.uplink)
        assertEquals(4500L, parsedStatus.downlink)

        DashboardDaemonClient.applyDaemonStatus(parsedStatus)
        assertEquals(64L * 1024 * 1024, DashboardDaemonClient.memoryInUse.value)
        assertEquals(128, DashboardDaemonClient.goroutinesCount.value)
        assertEquals(1500L, DashboardDaemonClient.liveUploadSpeed.value)
        assertEquals(4500L, DashboardDaemonClient.liveDownloadSpeed.value)

        // Groups & OutboundList proto decoding + SelectOutbound & URLTest requests
        val item1 = ByteArrayOutputStream()
        writeString(item1, 1, "hk-1")
        writeString(item1, 2, "vless")
        writeInt(item1, 4, 85L)

        val item2 = ByteArrayOutputStream()
        writeString(item2, 1, "jp-1")
        writeString(item2, 2, "hysteria2")
        writeInt(item2, 4, 42L)

        val groupOut = ByteArrayOutputStream()
        writeString(groupOut, 1, "proxy")
        writeString(groupOut, 2, "selector")
        writeInt(groupOut, 3, 1L) // selectable = true
        writeString(groupOut, 4, "hk-1")
        writeBytes(groupOut, 6, item1.toByteArray())
        writeBytes(groupOut, 6, item2.toByteArray())

        val groupsOut = ByteArrayOutputStream()
        writeBytes(groupsOut, 1, groupOut.toByteArray())
        val groups = DaemonProto.parseGroups(groupsOut.toByteArray())
        assertEquals(1, groups.size)
        assertTrue(groups[0].selectable)
        assertEquals("hk-1", groups[0].selected)

        val delayCache = mutableMapOf<String, Int>()
        val mapped = DashboardDaemonClient.buildProxyGroupsFromDaemon(groups, emptyList(), delayCache)
        assertEquals(1, mapped.size)
        assertEquals(85, mapped[0].delayMap["hk-1"])
        assertEquals(42, mapped[0].delayMap["jp-1"])
        assertEquals("vless", mapped[0].itemTypes["hk-1"])
        assertTrue(mapped[0].selectable)

        // Sorting orders nodes INSIDE group (not group list)
        val sortedByDelay = sortProxyGroupNodes(mapped[0], 2) { it }
        assertEquals(listOf("jp-1", "hk-1"), sortedByDelay.all)
        val sortedByName = sortProxyGroupNodes(mapped[0], 1) { if (it == "hk-1") "Alpha" else "Beta" }
        assertEquals(listOf("hk-1", "jp-1"), sortedByName.all)

        // Virtual "All proxies" group fallback when no selector groups exist
        val obListOut = ByteArrayOutputStream()
        writeBytes(obListOut, 1, item2.toByteArray())
        val outbounds = DaemonProto.parseOutboundList(obListOut.toByteArray())
        val virtual = DashboardDaemonClient.buildProxyGroupsFromDaemon(emptyList(), outbounds, mutableMapOf())
        assertEquals(1, virtual.size)
        assertEquals("All proxies", virtual[0].name)
        assertFalse(virtual[0].selectable)
        assertEquals(listOf("jp-1"), virtual[0].all)

        // SelectOutbound & URLTest frame encoding
        val selFrame = DaemonProto.buildSelectOutboundRequest("proxy", "jp-1")
        assertEquals(0.toByte(), selFrame[0])
        val urlTestFrame = DaemonProto.buildURLTestRequest("proxy")
        assertEquals(0.toByte(), urlTestFrame[0])

        // Full disconnect cleanup resets memoryOS, histories, delay cache
        DashboardDaemonClient.memoryOS.value = 1234L
        DashboardDaemonClient.proxyDelayCache["hk-1"] = 85
        DashboardDaemonClient.onServiceStateChanged(false)
        assertEquals(0L, DashboardDaemonClient.memoryOS.value)
        assertEquals(0L, DashboardDaemonClient.memoryInUse.value)
        assertEquals(0, DashboardDaemonClient.goroutinesCount.value)
        assertTrue(DashboardDaemonClient.proxyDelayCache.isEmpty())
        assertTrue(DashboardDaemonClient.proxySpeedHistory.value.isEmpty())
    }

    @Test
    fun batch3_openConnectOpenVpnAuthChallenges_taildropInbox_andUserGroups() {
        // 1. OpenConnect AuthChallenge (field 4 with form + select options)
        val choiceOut = ByteArrayOutputStream()
        writeString(choiceOut, 1, "corp")
        writeString(choiceOut, 2, "Corp Group")
        val fieldOut = ByteArrayOutputStream()
        writeString(fieldOut, 1, "group_list")
        writeString(fieldOut, 2, "group")
        writeString(fieldOut, 3, "Group")
        writeString(fieldOut, 4, "select")
        writeString(fieldOut, 5, "corp")
        writeBytes(fieldOut, 6, choiceOut.toByteArray())
        val formOut = ByteArrayOutputStream()
        writeBytes(formOut, 1, fieldOut.toByteArray())
        val ocChallengeOut = ByteArrayOutputStream()
        writeString(ocChallengeOut, 1, "chal-1")
        writeString(ocChallengeOut, 2, "Welcome")
        writeString(ocChallengeOut, 3, "Enter 2FA")
        writeBytes(ocChallengeOut, 5, formOut.toByteArray())
        val ocEpOut = ByteArrayOutputStream()
        writeString(ocEpOut, 1, "g-70")
        writeString(ocEpOut, 2, "auth_pending")
        writeBytes(ocEpOut, 4, ocChallengeOut.toByteArray())
        val ocUpdateOut = ByteArrayOutputStream()
        writeBytes(ocUpdateOut, 1, ocEpOut.toByteArray())

        val ocEp = DashboardDaemonClient.parseOpenConnectStatusUpdate(ocUpdateOut.toByteArray()).single()
        assertNotNull(ocEp.authChallenge)
        assertEquals("chal-1", ocEp.authChallenge!!.id)
        assertEquals("Enter 2FA", ocEp.authChallenge!!.message)
        assertEquals(1, ocEp.authChallenge!!.form!!.fields.size)
        assertEquals("corp", ocEp.authChallenge!!.form!!.fields[0].options[0].value)

        val ocSubmitFrame = DaemonProto.buildOpenConnectFormResponseSubmission("g-70", "chal-1", mapOf("group_list" to "corp"))
        assertEquals(0.toByte(), ocSubmitFrame[0])

        // 2. OpenVPN Challenge (field 4)
        val ovpnChalOut = ByteArrayOutputStream()
        writeString(ovpnChalOut, 1, "ovpn-1")
        writeString(ovpnChalOut, 2, "crv1")
        writeString(ovpnChalOut, 3, "alice")
        writeString(ovpnChalOut, 4, "Enter OTP")
        writeInt(ovpnChalOut, 7, 1L) // echo = true
        val ovpnEpOut = ByteArrayOutputStream()
        writeString(ovpnEpOut, 1, "g-71")
        writeString(ovpnEpOut, 2, "auth_pending")
        writeBytes(ovpnEpOut, 4, ovpnChalOut.toByteArray())
        val ovpnUpdateOut = ByteArrayOutputStream()
        writeBytes(ovpnUpdateOut, 1, ovpnEpOut.toByteArray())

        val ovpnEp = DashboardDaemonClient.parseOpenVPNStatusUpdate(ovpnUpdateOut.toByteArray()).single()
        assertNotNull(ovpnEp.challenge)
        assertEquals("ovpn-1", ovpnEp.challenge!!.id)
        assertEquals("alice", ovpnEp.challenge!!.username)
        assertTrue(ovpnEp.challenge!!.echo)

        // 3. Taildrop Inbox parsing
        val tdFileOut = ByteArrayOutputStream()
        writeString(tdFileOut, 1, "report.pdf")
        writeInt(tdFileOut, 2, 4096L)
        writeString(tdFileOut, 3, "MacBook")
        val tdInboxOut = ByteArrayOutputStream()
        writeString(tdInboxOut, 1, "g-65")
        writeBytes(tdInboxOut, 2, tdFileOut.toByteArray())
        val inbox = DaemonProto.parseTaildropInbox(tdInboxOut.toByteArray())
        assertEquals("g-65", inbox.endpointTag)
        assertEquals(1, inbox.files.size)
        assertEquals("report.pdf", inbox.files[0].name)
        assertEquals(4096L, inbox.files[0].size)

        // 4. Tailscale UserGroup parsing
        val peerOut = ByteArrayOutputStream()
        writeString(peerOut, 1, "macbook")
        writeString(peerOut, 2, "macbook.ts.net.")
        val ugOut = ByteArrayOutputStream()
        writeInt(ugOut, 1, 42L)
        writeString(ugOut, 2, "alice@example.com")
        writeString(ugOut, 3, "Alice")
        writeBytes(ugOut, 5, peerOut.toByteArray())
        val tsEpOut = ByteArrayOutputStream()
        writeString(tsEpOut, 1, "g-65")
        writeString(tsEpOut, 2, "Running")
        writeBytes(tsEpOut, 8, ugOut.toByteArray())
        val tsUpdateOut = ByteArrayOutputStream()
        writeBytes(tsUpdateOut, 1, tsEpOut.toByteArray())
        val tsEp = DashboardDaemonClient.parseTailscaleStatusUpdate(tsUpdateOut.toByteArray()).single()
        assertEquals(1, tsEp.userGroups.size)
        assertEquals("Alice", tsEp.userGroups[0].displayName)
        assertEquals("macbook", tsEp.userGroups[0].peers[0].displayName)

        // 5. OpenVPN remote-cert-tls maps to remote_certificate_tls
        val ovpnBean = OpenVPNBean().apply {
            initializeDefaultValues()
            serverAddress = "vpn.example.com"
            serverPort = 1194
            remoteCertificateEKU = "server"
        }
        val builtOvpn = buildSingBoxEndpointOpenVPNBean(ovpnBean)
        assertEquals("server", builtOvpn.tls.remote_certificate_tls)
    }

    @Test
    fun localTcpPortFallback_skipsOccupiedAndExcludedPorts() {
        ServerSocket().use { occupied ->
            occupied.reuseAddress = true
            occupied.bind(InetSocketAddress("127.0.0.1", 0))
            val busyPort = occupied.localPort

            assertFalse(isLocalTcpPortAvailable(busyPort))
            val fallback = pickAvailableLocalTcpPort(busyPort)
            assertTrue(fallback > 0)
            assertTrue(fallback != busyPort)
            assertTrue(isLocalTcpPortAvailable(fallback))

            val excludedFallback = pickAvailableLocalTcpPort(
                preferredPort = busyPort,
                excludePorts = setOf(fallback),
            )
            assertTrue(excludedFallback > 0)
            assertTrue(excludedFallback != busyPort)
            assertTrue(excludedFallback != fallback)
        }
    }

    @Test
    fun proxyEntityDisplayType_includesConfiguredTransportAndSecurity() {
        val vlessWsTls = ProxyEntity(
            type = ProxyEntity.TYPE_VMESS,
            vmessBean = VMessBean().apply {
                alterId = -1
                type = "ws"
                security = "tls"
            },
        )
        assertEquals("VLESS", vlessWsTls.displayType())
        assertEquals("VLESS/WS/TLS", vlessWsTls.displayDetailedType())

        val vlessRealityVision = ProxyEntity(
            type = ProxyEntity.TYPE_VMESS,
            vmessBean = VMessBean().apply {
                alterId = -1
                type = "tcp"
                security = "tls"
                realityPubKey = "pubkey123"
                encryption = "xtls-rprx-vision"
            },
        )
        assertEquals("VLESS/TCP/REALITY/Vision", vlessRealityVision.displayDetailedType())

        val vlessXhttp = ProxyEntity(
            type = ProxyEntity.TYPE_VMESS,
            vmessBean = VMessBean().apply {
                alterId = -1
                type = "xhttp"
                xhttpMode = "stream-up"
                security = "tls"
            },
        )
        assertEquals("VLESS/XHTTP(stream-up)/TLS", vlessXhttp.displayDetailedType())

        val ssr = ProxyEntity(
            type = ProxyEntity.TYPE_SSR,
            ssrBean = ShadowsocksRBean().apply {
                method = "aes-256-cfb"
                protocol = "auth_aes128_md5"
                obfs = "tls1.2_ticket_auth"
            },
        )
        assertEquals("ShadowsocksR", ssr.displayType())
        assertEquals("ShadowsocksR/TLS", ssr.displayDetailedType())

        val ss = ProxyEntity(
            type = ProxyEntity.TYPE_SS,
            ssBean = ShadowsocksBean().apply {
                method = "2022-blake3-aes-128-gcm"
                plugin = "shadow-tls;host=example.com"
                sUoT = true
            },
        )
        assertEquals("Shadowsocks", ss.displayType())
        assertEquals("Shadowsocks/ShadowTLS/UoT", ss.displayDetailedType())

        val mieru = ProxyEntity(
            type = ProxyEntity.TYPE_MIERU,
            mieruBean = MieruBean().apply { protocol = "udp" },
        )
        assertEquals("Mieru/UDP", mieru.displayDetailedType())

        val snell = ProxyEntity(
            type = ProxyEntity.TYPE_SNELL,
            snellBean = SnellBean().apply { version = 6; obfsMode = "tls"; network = "udp" },
        )
        assertEquals("Snell v6/TLS/UDP", snell.displayDetailedType())

        val tt = ProxyEntity(
            type = ProxyEntity.TYPE_TRUST_TUNNEL,
            trustTunnelBean = TrustTunnelBean().apply { quic = true },
        )
        assertEquals("TrustTunnel/QUIC", tt.displayDetailedType())

        val sq = ProxyEntity(
            type = ProxyEntity.TYPE_SHADOWQUIC,
            shadowquicBean = ShadowQUICBean().apply { congestionControl = "bbr"; udpOverStream = true },
        )
        assertEquals("ShadowQUIC/QUIC/BBR/UoS", sq.displayDetailedType())

        val hy2 = ProxyEntity(
            type = ProxyEntity.TYPE_HYSTERIA,
            hysteriaBean = HysteriaBean().apply { protocolVersion = 2; obfuscation = "secret"; enableRealm = true },
        )
        assertEquals("Hysteria2/UDP/Obfs/Realm", hy2.displayDetailedType())
    }

    @Test
    fun unifiedVpnEndpointsProto_f5SamlCookieValidation_andTaildropUnknownSize() {
        // 1. Unified VPNStatusUpdate with tunnel info + F5 SAML empty-finalURL cookie challenge
        val cookiesOut = ByteArrayOutputStream()
        // finalURL intentionally omitted ("") for F5 SAML (sing-box 6cb468d2a9)
        writeString(cookiesOut, 2, "MRHSession")
        val browserOut = ByteArrayOutputStream()
        writeString(browserOut, 1, "https://f5.corp.example/my.policy")
        writeString(browserOut, 2, "f5-storage")
        writeBytes(browserOut, 4, cookiesOut.toByteArray())

        val chalOut = ByteArrayOutputStream()
        writeString(chalOut, 1, "chal-f5")
        writeString(chalOut, 3, "Sign in with F5 SAML")
        writeBytes(chalOut, 6, browserOut.toByteArray())
        writeInt(chalOut, 8, 1700000100L)
        writeString(chalOut, 9, "alice")

        val tunnelOut = ByteArrayOutputStream()
        writeString(tunnelOut, 1, "sstp.example.com:443")
        writeString(tunnelOut, 2, "TLS")
        writeString(tunnelOut, 4, "f5")
        writeString(tunnelOut, 6, "peap")
        writeString(tunnelOut, 7, "10.0.0.2")
        writeString(tunnelOut, 8, "10.0.0.1")
        writeString(tunnelOut, 9, "10.0.0.2/32")
        writeInt(tunnelOut, 12, 1400L)

        val epOut = ByteArrayOutputStream()
        writeString(epOut, 1, "g-80")
        writeString(epOut, 2, "openconnect")
        writeString(epOut, 3, "OpenConnect")
        writeString(epOut, 4, "auth-pending")
        writeString(epOut, 7, "previous timeout")
        writeBytes(epOut, 8, tunnelOut.toByteArray())
        writeBytes(epOut, 9, chalOut.toByteArray())

        val updateOut = ByteArrayOutputStream()
        writeBytes(updateOut, 1, epOut.toByteArray())

        val parsed = DaemonProto.parseVpnStatusUpdate(updateOut.toByteArray()).single()
        assertEquals("g-80", parsed.endpointTag)
        assertEquals("OpenConnect", parsed.protocolName)
        assertEquals("auth-pending", parsed.state)
        assertEquals("previous timeout", parsed.lastError)
        assertEquals("peap", parsed.tunnelInfo?.authMethod)
        assertEquals("10.0.0.2", parsed.tunnelInfo?.localAddress)
        assertEquals("10.0.0.1", parsed.tunnelInfo?.remoteAddress)
        assertEquals(1400, parsed.tunnelInfo?.mtu)

        val browser = parsed.authChallenge?.browser
        assertNotNull(browser)
        assertTrue(browser!!.isValid)
        val cookieMode = browser.mode as VpnBrowserMode.Cookie
        assertEquals("", cookieMode.finalURL)
        assertEquals(listOf("MRHSession"), cookieMode.names)

        // Notification watcher triggers on new auth-pending and deduplicates same challenge ID
        val notices1 = io.nekohasekai.sagernet.bg.VpnAuthNotificationWatcher.computeNotices(emptyMap(), listOf(parsed))
        assertEquals(1, notices1.size)
        assertEquals("chal-f5", notices1[0].challengeId)
        val notices2 = io.nekohasekai.sagernet.bg.VpnAuthNotificationWatcher.computeNotices(mapOf("g-80" to "chal-f5"), listOf(parsed))
        assertTrue(notices2.isEmpty())

        // 2. Unified browser response submission with headers + cookies
        val respFrame = DaemonProto.buildVpnBrowserResponseSubmission(
            endpointTag = "g-80",
            challengeID = "chal-f5",
            finalURL = "https://f5.corp.example/done",
            cookies = listOf("MRHSession" to "abc123"),
            headers = listOf(VpnBrowserHeader("X-Token", listOf("t1"))),
        )
        assertEquals(0.toByte(), respFrame[0])

        // 3. Taildrop SendStart encodes unknown size (-1L) properly as proto3 varint
        val startFrame = DaemonProto.buildTaildropSendStartFrame(
            endpointTag = "ts-ep",
            peerStableID = "peer-1",
            files = listOf(TaildropOutgoingFileMeta("stream.bin", -1L)),
        )
        assertEquals(0.toByte(), startFrame[0])
        val msgReader = ProtoWireReader(startFrame.copyOfRange(5, startFrame.size))
        val (msgTag, msgWire) = msgReader.readTag()!!
        assertEquals(1, msgTag)
        assertEquals(2, msgWire)
        val startReader = ProtoWireReader(msgReader.readBytes())
        var decodedSize = 0L
        while (startReader.hasMore()) {
            val (t, w) = startReader.readTag() ?: break
            if (t == 3 && w == 2) {
                val fReader = ProtoWireReader(startReader.readBytes())
                while (fReader.hasMore()) {
                    val (ft, fw) = fReader.readTag() ?: break
                    if (ft == 2 && fw == 0) decodedSize = fReader.readVarint() else fReader.skip(fw)
                }
            } else {
                startReader.skip(w)
            }
        }
        assertEquals(-1L, decodedSize)
    }
}
