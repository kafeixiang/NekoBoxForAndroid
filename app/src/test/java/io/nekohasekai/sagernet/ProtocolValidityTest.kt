package io.nekohasekai.sagernet

import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.buildSingBoxOutboundHysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.canUseSingBox
import io.nekohasekai.sagernet.fmt.hysteria.parseHysteria1
import io.nekohasekai.sagernet.fmt.hysteria.parseHysteria2
import io.nekohasekai.sagernet.fmt.hysteria.toUri
import io.nekohasekai.sagernet.fmt.juicity.JuicityBean
import io.nekohasekai.sagernet.fmt.juicity.buildSingBoxOutboundJuicityBean
import io.nekohasekai.sagernet.fmt.juicity.parseJuicity
import io.nekohasekai.sagernet.fmt.juicity.toUri
import io.nekohasekai.sagernet.fmt.ikev2.IKEv2Bean
import io.nekohasekai.sagernet.fmt.ikev2.buildSingBoxEndpointIKEv2Bean
import io.nekohasekai.sagernet.fmt.ikev2.parseIKEv2Endpoint
import io.nekohasekai.sagernet.fmt.masque.MASQUEBean
import io.nekohasekai.sagernet.fmt.masque.buildSingBoxEndpointMASQUEBean
import io.nekohasekai.sagernet.fmt.masque.parseMASQUE
import io.nekohasekai.sagernet.fmt.masque.parseMASQUEEndpoint
import io.nekohasekai.sagernet.fmt.masque.toUri
import io.nekohasekai.sagernet.fmt.shadowquic.ShadowQUICBean
import io.nekohasekai.sagernet.fmt.shadowquic.buildSingBoxOutboundShadowQUICBean
import io.nekohasekai.sagernet.fmt.shadowquic.parseShadowQUIC
import io.nekohasekai.sagernet.fmt.shadowquic.toUri
import io.nekohasekai.sagernet.fmt.shadowsocks.ShadowsocksBean
import io.nekohasekai.sagernet.fmt.shadowsocks.buildSingBoxOutboundShadowsocksBean
import io.nekohasekai.sagernet.fmt.shadowsocks.parseShadowsocks
import io.nekohasekai.sagernet.fmt.snell.SnellBean
import io.nekohasekai.sagernet.fmt.snell.buildSingBoxOutboundSnellBean
import io.nekohasekai.sagernet.fmt.snell.parseSnell
import io.nekohasekai.sagernet.fmt.snell.toUri
import io.nekohasekai.sagernet.fmt.ssh.SSHBean
import io.nekohasekai.sagernet.fmt.ssh.buildSingBoxOutboundSSHBean
import io.nekohasekai.sagernet.fmt.trojan.TrojanBean
import io.nekohasekai.sagernet.fmt.trojan.parseTrojan
import io.nekohasekai.sagernet.fmt.tuic.TuicBean
import io.nekohasekai.sagernet.fmt.tuic.buildSingBoxOutboundTuicBean
import io.nekohasekai.sagernet.fmt.tuic.parseTuic
import io.nekohasekai.sagernet.fmt.v2ray.VMessBean
import io.nekohasekai.sagernet.fmt.v2ray.buildSingBoxOutboundStandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.parseV2Ray
import io.nekohasekai.sagernet.fmt.v2ray.toUriVMessVLESSTrojan
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.fmt.wireguard.buildSingBoxOutboundWireguardBean
import io.nekohasekai.sagernet.fmt.wireguard.parseWireGuardLink
import io.nekohasekai.sagernet.fmt.wireguard.toUri
import io.nekohasekai.sagernet.group.RawUpdater
import kotlinx.coroutines.runBlocking
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.proxy.anytls.AnyTLSBean
import moe.matsuri.nb4a.proxy.anytls.buildSingBoxOutboundAnyTLSBean
import moe.matsuri.nb4a.proxy.anytls.parseAnytls
import moe.matsuri.nb4a.proxy.anytls.toUri
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSBean
import moe.matsuri.nb4a.proxy.shadowtls.buildSingBoxOutboundShadowTLSBean
import moe.matsuri.nb4a.proxy.shadowtls.parseShadowTLSLink
import moe.matsuri.nb4a.proxy.shadowtls.toUri
import com.github.shadowsocks.plugin.PluginOptions
import io.nekohasekai.sagernet.fmt.juicity.canUseSingBox
import io.nekohasekai.sagernet.fmt.mieru.MieruBean
import io.nekohasekai.sagernet.fmt.mieru.buildSingBoxOutboundMieruBean
import io.nekohasekai.sagernet.fmt.mieru.canUseSingBox
import io.nekohasekai.sagernet.fmt.naive.NaiveBean
import io.nekohasekai.sagernet.fmt.naive.buildSingBoxOutboundNaiveBean
import io.nekohasekai.sagernet.fmt.naive.canUseSingBox
import io.nekohasekai.sagernet.fmt.naive.parseNaive
import io.nekohasekai.sagernet.fmt.naive.toUri
import io.nekohasekai.sagernet.fmt.openconnect.OpenConnectBean
import io.nekohasekai.sagernet.fmt.openconnect.buildSingBoxEndpointOpenConnectBean
import io.nekohasekai.sagernet.fmt.openconnect.parseOpenConnect
import io.nekohasekai.sagernet.fmt.openconnect.parseOpenConnectConfig
import io.nekohasekai.sagernet.fmt.openconnect.toUri
import io.nekohasekai.sagernet.fmt.openvpn.OpenVPNBean
import io.nekohasekai.sagernet.fmt.openvpn.buildSingBoxEndpointOpenVPNBean
import io.nekohasekai.sagernet.fmt.openvpn.parseOpenVPNConfig
import io.nekohasekai.sagernet.fmt.shadowsocksr.ShadowsocksRBean
import io.nekohasekai.sagernet.fmt.shadowsocksr.buildSingBoxOutboundShadowsocksRBean
import io.nekohasekai.sagernet.fmt.shadowsocksr.parseShadowsocksR
import io.nekohasekai.sagernet.fmt.shadowsocksr.toUri
import io.nekohasekai.sagernet.fmt.sstp.SSTPBean
import io.nekohasekai.sagernet.fmt.sstp.buildSingBoxEndpointSSTPBean
import io.nekohasekai.sagernet.fmt.sstp.parseSSTPEndpoint
import io.nekohasekai.sagernet.fmt.netbird.NetBirdBean
import io.nekohasekai.sagernet.fmt.netbird.buildSingBoxEndpointNetBirdBean
import io.nekohasekai.sagernet.fmt.netbird.parseNetBird
import io.nekohasekai.sagernet.fmt.netbird.parseNetBirdEndpoint
import io.nekohasekai.sagernet.fmt.netbird.toUri
import io.nekohasekai.sagernet.fmt.tailscale.TailcatBean
import io.nekohasekai.sagernet.fmt.tailscale.TailscaleBean
import io.nekohasekai.sagernet.fmt.tailscale.buildSingBoxEndpointTailscaleBean
import io.nekohasekai.sagernet.fmt.tailscale.buildSingBoxOutboundTailcatBean
import io.nekohasekai.sagernet.fmt.tailscale.parseTailcat
import io.nekohasekai.sagernet.fmt.tailscale.parseTailcatOutbound
import io.nekohasekai.sagernet.fmt.tailscale.parseTailscale
import io.nekohasekai.sagernet.fmt.tailscale.toUri
import io.nekohasekai.sagernet.fmt.tor.TorBean
import io.nekohasekai.sagernet.fmt.tor.buildSingBoxOutboundTorBean
import io.nekohasekai.sagernet.fmt.tor.parseTor
import io.nekohasekai.sagernet.fmt.tor.parseTorOutbound
import io.nekohasekai.sagernet.fmt.tor.toUri
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelBean
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelLink
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelTlsProfile
import io.nekohasekai.sagernet.fmt.trusttunnel.buildSingBoxOutboundTrustTunnelBean
import io.nekohasekai.sagernet.fmt.trusttunnel.parseTrustTunnel
import io.nekohasekai.sagernet.fmt.trusttunnel.toUri
import io.nekohasekai.sagernet.fmt.KryoConverters
import io.nekohasekai.sagernet.fmt.internal.ProxySetBean
import io.nekohasekai.sagernet.fmt.internal.buildSingBoxOutboundProxySetBean
import org.junit.Assert.*
import org.junit.Test

class ProtocolValidityTest {

    @Test
    fun testWireGuardParsingAndBuilding() {
        val link = "wireguard://J+qTi6nj6NRm9ncQ8vUn99YDnzvwifvxlTVSaOFXXe4=@1.2.3.4:51820?publickey=VNCR8uuNIIsW2+PpzeN2DwQmuz+ZirlLMoAIM1CulS0=&presharedkey=yD3a8mvUoKN4qEO3icjpYVECbFlaIpR2Updf7AEmK3I=&address=10.0.0.2/32,fd00::2/128&mtu=1420&reserved=1,2,3&workers=2&keepalive=25&system=1#test-wg"
        val bean = parseWireGuardLink(link)

        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals(51820, bean.serverPort)
        assertEquals("J+qTi6nj6NRm9ncQ8vUn99YDnzvwifvxlTVSaOFXXe4=", bean.privateKey)
        assertEquals("VNCR8uuNIIsW2+PpzeN2DwQmuz+ZirlLMoAIM1CulS0=", bean.peerPublicKey)
        assertEquals("yD3a8mvUoKN4qEO3icjpYVECbFlaIpR2Updf7AEmK3I=", bean.peerPreSharedKey)
        assertTrue(bean.localAddress.contains("10.0.0.2/32"))
        assertTrue(bean.localAddress.contains("fd00::2/128"))
        assertEquals(1420, bean.mtu)
        assertEquals("1,2,3", bean.reserved)
        assertEquals(2, bean.workers)
        assertEquals(25, bean.persistentKeepalive)
        assertEquals(true, bean.systemInterface)
        assertEquals("test-wg", bean.name)

        val outbound = buildSingBoxOutboundWireguardBean(bean)
        assertEquals("wireguard", outbound.type)
        assertEquals(true, outbound.system)
        assertEquals(1420, outbound.mtu)
        assertEquals(2, outbound.workers)
        assertEquals(1, outbound.peers.size)
        assertEquals("1.2.3.4", outbound.peers[0].address)
        assertEquals(51820, outbound.peers[0].port)
        assertEquals(listOf(1, 2, 3), outbound.peers[0].reserved)
        assertEquals(25, outbound.peers[0].persistent_keepalive_interval)

        // Test toUri roundtrip
        val uri = bean.toUri()
        val reBean = parseWireGuardLink(uri)
        assertEquals(bean.serverAddress, reBean.serverAddress)
        assertEquals(bean.serverPort, reBean.serverPort)
        assertEquals(bean.privateKey, reBean.privateKey)
        assertEquals(bean.peerPublicKey, reBean.peerPublicKey)
        assertEquals(bean.peerPreSharedKey, reBean.peerPreSharedKey)
        assertEquals(bean.reserved, reBean.reserved)

        // Test base64 reserved bytes
        val base64ReservedLink = "wireguard://privkey@1.2.3.4:51820?publickey=pubkey&reserved=AQID"
        val base64ReservedBean = parseWireGuardLink(base64ReservedLink)
        val base64Outbound = buildSingBoxOutboundWireguardBean(base64ReservedBean)
        assertEquals(listOf(1, 2, 3), base64Outbound.peers[0].reserved)

        // Test native .conf parsing
        val wgConf = """
            [Interface]
            PrivateKey = aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa=
            Address = 10.0.0.2/32, fd00::2/128
            DNS = 1.1.1.1
            MTU = 1360

            [Peer]
            PublicKey = bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb=
            PresharedKey = ccccccccccccccccccccccccccccccccccccccccccc=
            Endpoint = 198.51.100.1:51820
            AllowedIPs = 0.0.0.0/0, ::/0
            PersistentKeepalive = 21
            Reserved = 1, 2, 3
        """.trimIndent()
        val parsedConfBeans = RawUpdater.parseWireGuard(wgConf)
        assertEquals(1, parsedConfBeans.size)
        val confBean = parsedConfBeans[0]
        assertEquals("198.51.100.1", confBean.serverAddress)
        assertEquals(51820, confBean.serverPort)
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa=", confBean.privateKey)
        assertEquals("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb=", confBean.peerPublicKey)
        assertEquals("ccccccccccccccccccccccccccccccccccccccccccc=", confBean.peerPreSharedKey)
        assertEquals(1360, confBean.mtu)
        assertEquals(21, confBean.persistentKeepalive)
        assertEquals("1, 2, 3", confBean.reserved)

        // Test RawUpdater with .conf filename
        val fileProxies = runBlocking { RawUpdater.parseRaw(wgConf, "wg0.conf") }
        assertNotNull(fileProxies)
        assertEquals(1, fileProxies!!.size)
        val fileBean = fileProxies[0] as WireGuardBean
        assertEquals("198.51.100.1", fileBean.serverAddress)
        assertEquals(51820, fileBean.serverPort)
    }

    @Test
    fun testShadowsocksUoTParsingAndBuilding() {
        val link = "ss://YWVzLTI1Ni1nY206cGFzc3dvcmQ=@1.2.3.4:8388?uot=1&uot_version=2#test-ss"
        val bean = parseShadowsocks(link)

        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals(8388, bean.serverPort)
        assertEquals("aes-256-gcm", bean.method)
        assertEquals("password", bean.password)
        assertEquals(true, bean.sUoT)
        assertEquals(2, bean.sUoTVersion)
        assertEquals("test-ss", bean.name)

        val outbound = buildSingBoxOutboundShadowsocksBean(bean)
        assertEquals("shadowsocks", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(8388, outbound.server_port)
        assertNotNull(outbound.udp_over_tcp)
        assertEquals(true, outbound.udp_over_tcp.enabled)
        assertEquals(2, outbound.udp_over_tcp.version)
    }

    @Test
    fun testHysteria2ParsingAndBuilding() {
        val link = "hy2://testpass@1.2.3.4:443?sni=example.com&hop_interval=10&hop_interval_max=30&pinSHA256=abcdef123456&bbr_profile=standard&obfs=salamander&obfs-password=obfspass#test-hy2"
        val bean = parseHysteria2(link)

        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals("443", bean.serverPorts)
        assertEquals("testpass", bean.authPayload)
        assertEquals("example.com", bean.sni)
        assertEquals(10, bean.hopInterval)
        assertEquals(30, bean.hopIntervalMax)
        assertEquals("abcdef123456", bean.pinSHA256)
        assertEquals("standard", bean.bbrProfile)
        assertEquals("salamander", bean.obfsType)
        assertEquals("obfspass", bean.obfuscation)
        assertEquals("test-hy2", bean.name)

        val outbound = buildSingBoxOutboundHysteriaBean(bean) as SingBoxOptions.Outbound_Hysteria2Options
        assertEquals("hysteria2", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(443, outbound.server_port)
        // Single-port Hysteria2 omits hop_interval/hop_interval_max; verify multi-port emits them.
        assertNull(outbound.hop_interval)
        assertNull(outbound.hop_interval_max)
        assertEquals("standard", outbound.bbr_profile)
        assertNotNull(outbound.obfs)
        assertEquals("salamander", outbound.obfs.type)
        assertEquals("obfspass", outbound.obfs.password)

        val hopBean = parseHysteria2("hy2://testpass@1.2.3.4:443?mport=443,10000-20000&hop_interval=10&hop_interval_max=30#test-hy2-hop")
        val hopOutbound = buildSingBoxOutboundHysteriaBean(hopBean) as SingBoxOptions.Outbound_Hysteria2Options
        assertEquals(listOf("443:443", "10000:20000"), hopOutbound.server_ports)
        assertEquals("10s", hopOutbound.hop_interval)
        assertEquals("30s", hopOutbound.hop_interval_max)
    }

    @Test
    fun testHysteria2RealmParsingAndBuilding() {
        val link = "hy2://testpass@1.2.3.4:443?realm=1&realm_server=https://realm.example.com&realm_id=slot123&realm_token=mytoken&realm_stun=stun.l.google.com:19302,stun.cloudflare.com&realm_ip_version=4&realm_port_mapping=1&realm_port_mapping_timeout=15&realm_port_mapping_lifetime=900#test-hy2-realm"
        val bean = parseHysteria2(link)

        assertEquals(true, bean.enableRealm)
        assertEquals("https://realm.example.com", bean.realmServerURL)
        assertEquals("slot123", bean.realmId)
        assertEquals("mytoken", bean.realmToken)
        assertTrue(bean.realmStunServers.contains("stun.l.google.com:19302"))
        assertEquals(4, bean.realmIPVersion)
        assertEquals(true, bean.realmPortMapping)
        assertEquals(15, bean.realmPortMappingTimeout)
        assertEquals(900, bean.realmPortMappingLifetime)

        // Test outbound config generation
        val outbound = buildSingBoxOutboundHysteriaBean(bean) as SingBoxOptions.Outbound_Hysteria2Options
        assertEquals("hysteria2", outbound.type)
        // With realm, server and server_ports MUST be empty/omitted
        assertNull(outbound.server_port)
        assertTrue(outbound.server.isNullOrEmpty())
        assertNull(outbound.server_ports)

        assertNotNull(outbound.realm)
        assertEquals("https://realm.example.com", outbound.realm.server_url)
        assertEquals("slot123", outbound.realm.realm_id)
        assertEquals("mytoken", outbound.realm.token)
        assertEquals(2, outbound.realm.stun_servers.size)
        assertEquals(4, outbound.realm.ip_version)
        assertNotNull(outbound.realm.port_mapping)
        assertEquals(true, outbound.realm.port_mapping.enabled)
        assertEquals("15s", outbound.realm.port_mapping.timeout)
        assertEquals("900s", outbound.realm.port_mapping.lifetime)
        assertEquals("realm.example.com", outbound.tls.server_name)

        // Test clone & Kryo roundtrip
        val cloned = bean.clone()
        assertEquals(true, cloned.enableRealm)
        assertEquals("https://realm.example.com", cloned.realmServerURL)
        assertEquals("slot123", cloned.realmId)
        assertEquals("mytoken", cloned.realmToken)
        assertEquals(4, cloned.realmIPVersion)
        assertEquals(true, cloned.realmPortMapping)
        assertEquals(15, cloned.realmPortMappingTimeout)
        assertEquals(900, cloned.realmPortMappingLifetime)

        // Test URI serialization and re-parsing
        val uri = bean.toUri()
        assertTrue(uri.contains("realm=1"))
        assertTrue(uri.contains("realm_id=slot123"))
        val reParsed = parseHysteria2(uri)
        assertEquals(true, reParsed.enableRealm)
        assertEquals("https://realm.example.com", reParsed.realmServerURL)
        assertEquals("slot123", reParsed.realmId)
        assertEquals("mytoken", reParsed.realmToken)
    }

    @Test
    fun testTuicParsingAndBuilding() {
        val link = "tuic://a5d09f63-0797-4b77-a859-96843440be54:token123@1.2.3.4:8443?congestion_control=bbr&udp_relay_mode=quic&udp_over_stream=1&heartbeat=15s&sni=example.com#test-tuic"
        val bean = parseTuic(link)

        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals(8443, bean.serverPort)
        assertEquals("a5d09f63-0797-4b77-a859-96843440be54", bean.uuid)
        assertEquals("token123", bean.token)
        assertEquals("bbr", bean.congestionController)
        assertEquals("quic", bean.udpRelayMode)
        assertEquals(true, bean.udpOverStream)
        assertEquals(15, bean.heartbeat)
        assertEquals("example.com", bean.sni)
        assertEquals("test-tuic", bean.name)

        val outbound = buildSingBoxOutboundTuicBean(bean)
        assertEquals("tuic", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(8443, outbound.server_port)
        assertEquals("bbr", outbound.congestion_control)
        // sing-box rejects udp_over_stream + udp_relay_mode together; udp_over_stream takes precedence.
        assertNull(outbound.udp_relay_mode)
        assertEquals(true, outbound.udp_over_stream)
        assertEquals("15s", outbound._hack_config_map["heartbeat"])

        bean.udpOverStream = false
        val relayOutbound = buildSingBoxOutboundTuicBean(bean)
        assertEquals("quic", relayOutbound.udp_relay_mode)
        assertNull(relayOutbound.udp_over_stream)
    }

    @Test
    fun testShadowQUICParsingAndBuilding() {
        val link = "sq://user1:pass1@1.2.3.4:443?sni=sq.example.com&udp_mode=stream&congestion=bbr&zero_rtt=1&alpn=h3&sunny_quic=1#test-sq"
        val bean = parseShadowQUIC(link)

        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals(443, bean.serverPort)
        assertEquals("user1", bean.username)
        assertEquals("pass1", bean.password)
        assertEquals("sq.example.com", bean.sni)
        assertEquals(true, bean.udpOverStream)
        assertEquals("bbr", bean.congestionControl)
        assertEquals(true, bean.zeroRttHandshake)
        assertEquals("h3", bean.alpn)
        assertEquals(true, bean.sunnyQuic)
        assertEquals("test-sq", bean.name)

        val exportedUri = bean.toUri()
        assertTrue(exportedUri.startsWith("sq://"))
        assertTrue(exportedUri.contains("udp_mode=stream"))
        assertTrue(exportedUri.contains("sunny_quic=true"))

        val outbound = buildSingBoxOutboundShadowQUICBean(bean)
        assertEquals("shadowquic", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(443, outbound.server_port)
        assertEquals("user1", outbound.username)
        assertEquals("pass1", outbound.password)
        assertEquals("sq.example.com", outbound.server_name)
        assertEquals(true, outbound.udp_over_stream)
        assertEquals(true, outbound.zero_rtt_handshake)
        assertEquals(true, outbound.sunny_quic)
        assertEquals("bbr", outbound.congestion_control)
        assertEquals(listOf("h3"), outbound.alpn)
    }

    @Test
    fun testJuicityParsingAndBuilding() {
        val link = "juicity://test-uuid:test-pass@1.2.3.4:443?sni=jui.example.com&pinned_certchain_sha256=1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef&allow_insecure=1#test-jui"
        val bean = parseJuicity(link)

        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals(443, bean.serverPort)
        assertEquals("test-uuid", bean.uuid)
        assertEquals("test-pass", bean.password)
        assertEquals("jui.example.com", bean.sni)
        assertEquals(true, bean.allowInsecure)
        assertEquals("test-jui", bean.name)

        val exportedUri = bean.toUri()
        assertTrue(exportedUri.startsWith("juicity://"))
        assertTrue(exportedUri.contains("allow_insecure=1"))

        val outbound = buildSingBoxOutboundJuicityBean(bean)
        assertEquals("juicity", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(443, outbound.server_port)
        assertEquals("test-uuid", outbound.uuid)
        assertEquals("test-pass", outbound.password)
        assertNotNull(outbound.tls)
        assertEquals("jui.example.com", outbound.tls.server_name)
        assertEquals(true, outbound.tls.insecure)
    }

    @Test
    fun testVLESSRealityAndXHTTPParsingAndBuilding() {
        val link = "vless://a5d09f63-0797-4b77-a859-96843440be54@1.2.3.4:443?security=reality&sni=vless.example.com&pbk=1111111111111111111111111111111111111111111&sid=1234&fp=chrome&type=xhttp&mode=auto&path=/test-xhttp&encryption=none&flow=xtls-rprx-vision&spoof=apple.com&spoof_method=wrong-sequence#test-vless"
        val bean = parseV2Ray(link)

        assertTrue(bean is VMessBean && bean.isVLESS)
        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals(443, bean.serverPort)
        assertEquals("a5d09f63-0797-4b77-a859-96843440be54", (bean as VMessBean).uuid)
        assertEquals("xhttp", bean.type)
        assertEquals("auto", bean.xhttpMode)
        assertEquals("/test-xhttp", bean.path)
        assertEquals("1111111111111111111111111111111111111111111", bean.realityPubKey)
        assertEquals("1234", bean.realityShortId)
        assertEquals("chrome", bean.utlsFingerprint)
        assertEquals("apple.com", bean.tlsSpoof)
        assertEquals("wrong-sequence", bean.tlsSpoofMethod)
        assertEquals("test-vless", bean.name)

        val exportedUri = bean.toUriVMessVLESSTrojan(false)
        assertTrue(exportedUri.startsWith("vless://"))
        assertTrue(exportedUri.contains("type=xhttp"))
        assertTrue(exportedUri.contains("pbk="))

        val outbound = buildSingBoxOutboundStandardV2RayBean(bean) as SingBoxOptions.Outbound_VLESSOptions
        assertEquals("vless", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(443, outbound.server_port)
        assertEquals("a5d09f63-0797-4b77-a859-96843440be54", outbound.uuid)
        assertNotNull(outbound.tls)
        assertNotNull(outbound.tls.reality)
        assertEquals(true, outbound.tls.reality.enabled)
        assertEquals("1111111111111111111111111111111111111111111", outbound.tls.reality.public_key)
        assertEquals("1234", outbound.tls.reality.short_id)
        assertEquals("apple.com", outbound.tls.spoof)
        assertEquals("wrong-sequence", outbound.tls.spoof_method)
        assertNotNull(outbound.transport)
        assertEquals("xhttp", outbound.transport.type)
        assertEquals("auto", (outbound.transport as SingBoxOptions.V2RayTransportOptions_XHTTPOptions).mode)
        assertEquals("/test-xhttp", (outbound.transport as SingBoxOptions.V2RayTransportOptions_XHTTPOptions).path)
    }

    @Test
    fun testTrojanAndShadowTLSParsingAndBuilding() {
        val trojanLink = "trojan://trojanpassword@1.2.3.4:443?sni=trojan.example.com&allowInsecure=1#test-trojan"
        val trojanBean = parseTrojan(trojanLink)
        assertEquals("1.2.3.4", trojanBean.serverAddress)
        assertEquals(443, trojanBean.serverPort)
        assertEquals("trojanpassword", trojanBean.password)
        assertEquals("trojan.example.com", trojanBean.sni)
        assertEquals(true, trojanBean.allowInsecure)
        assertEquals("test-trojan", trojanBean.name)

        val trojanOutbound = buildSingBoxOutboundStandardV2RayBean(trojanBean) as SingBoxOptions.Outbound_TrojanOptions
        assertEquals("trojan", trojanOutbound.type)
        assertEquals("1.2.3.4", trojanOutbound.server)
        assertEquals(443, trojanOutbound.server_port)
        assertEquals("trojanpassword", trojanOutbound.password)
        assertNotNull(trojanOutbound.tls)
        assertEquals(true, trojanOutbound.tls.insecure)
        assertEquals("trojan.example.com", trojanOutbound.tls.server_name)

        val shadowTLSBean = ShadowTLSBean().apply {
            serverAddress = "1.2.3.4"
            serverPort = 443
            password = "stlspassword"
            version = 3
            sni = "stls.example.com"
            security = "tls"
        }
        val stlsOutbound = buildSingBoxOutboundShadowTLSBean(shadowTLSBean)
        assertEquals("shadowtls", stlsOutbound.type)
        assertEquals("1.2.3.4", stlsOutbound.server)
        assertEquals(443, stlsOutbound.server_port)
        assertEquals("stlspassword", stlsOutbound.password)
        assertEquals(3, stlsOutbound.version)
        assertNotNull(stlsOutbound.tls)
        assertEquals("stls.example.com", stlsOutbound.tls.server_name)
    }

    @Test
    fun testAnyTLSParsingAndBuilding() {
        val anytlsLink = "anytls://anypass@1.2.3.4:443?sni=anytls.example.com&insecure=1&fp=chrome&pbk=1111111111111111111111111111111111111111111&sid=abcd#test-anytls"
        val anytlsBean = parseAnytls(anytlsLink)
        assertEquals("1.2.3.4", anytlsBean.serverAddress)
        assertEquals(443, anytlsBean.serverPort)
        assertEquals("anypass", anytlsBean.password)
        assertEquals("anytls.example.com", anytlsBean.sni)
        assertEquals(true, anytlsBean.allowInsecure)
        assertEquals("chrome", anytlsBean.utlsFingerprint)
        assertEquals("1111111111111111111111111111111111111111111", anytlsBean.realityPubKey)
        assertEquals("abcd", anytlsBean.realityShortId)
        assertEquals("test-anytls", anytlsBean.name)

        val anytlsOutbound = buildSingBoxOutboundAnyTLSBean(anytlsBean)
        assertEquals("anytls", anytlsOutbound.type)
        assertEquals("1.2.3.4", anytlsOutbound.server)
        assertEquals(443, anytlsOutbound.server_port)
        assertEquals("anypass", anytlsOutbound.password)
        assertNotNull(anytlsOutbound.tls)
        assertEquals("anytls.example.com", anytlsOutbound.tls.server_name)
        assertEquals(true, anytlsOutbound.tls.insecure)
        assertNotNull(anytlsOutbound.tls.reality)
        assertEquals("1111111111111111111111111111111111111111111", anytlsOutbound.tls.reality.public_key)
        assertEquals("abcd", anytlsOutbound.tls.reality.short_id)
    }

    @Test
    fun testHysteria1ParsingAndBuilding() {
        val hy1Link = "hysteria://1.2.3.4:443?peer=hy1.example.com&auth=myauth&upmbps=50&downmbps=100&obfsParam=hy1obfs&mport=443,10000-20000&hop_interval=15&disable_mtu_discovery=1&alpn=h3#test-hy1"
        val hy1Bean = parseHysteria1(hy1Link)
        assertEquals("1.2.3.4", hy1Bean.serverAddress)
        assertEquals("443,10000-20000", hy1Bean.serverPorts)
        assertEquals("myauth", hy1Bean.authPayload)
        assertEquals("hy1.example.com", hy1Bean.sni)
        assertEquals(50, hy1Bean.uploadMbps)
        assertEquals(100, hy1Bean.downloadMbps)
        assertEquals("hy1obfs", hy1Bean.obfuscation)
        assertEquals(15, hy1Bean.hopInterval)
        assertTrue(hy1Bean.disableMtuDiscovery)
        assertEquals("h3", hy1Bean.alpn)
        assertEquals("test-hy1", hy1Bean.name)
        assertTrue(hy1Bean.canUseSingBox())

        val hy1Outbound = buildSingBoxOutboundHysteriaBean(hy1Bean) as SingBoxOptions.Outbound_HysteriaOptions
        assertEquals("hysteria", hy1Outbound.type)
        assertEquals("1.2.3.4", hy1Outbound.server)
        assertEquals(443, hy1Outbound.server_port)
        assertEquals(listOf("443:443", "10000:20000"), hy1Outbound.server_ports)
        assertEquals("15s", hy1Outbound.hop_interval)
        assertEquals("myauth", hy1Outbound.auth_str)
        assertEquals(50, hy1Outbound.up_mbps)
        assertEquals(100, hy1Outbound.down_mbps)
        assertEquals("hy1obfs", hy1Outbound.obfs)
        assertTrue(hy1Outbound.disable_mtu_discovery)
        assertNotNull(hy1Outbound.tls)
        assertEquals("hy1.example.com", hy1Outbound.tls.server_name)
        assertEquals(listOf("h3"), hy1Outbound.tls.alpn)

        // Test Clash YAML parsing
        val clashYaml = """
            proxies:
              - name: clash-hy1
                type: hysteria
                server: 5.6.7.8
                port: 8443
                ports: 8443,20000-30000
                auth-str: clash-secret
                obfs: clash-obfs
                sni: clash-hy1.example.org
                up: 60 Mbps
                down: 120 Mbps
                hop-interval: 25
                recv-window-conn: 65536
                recv-window: 131072
                disable-mtu-discovery: true
                skip-cert-verify: true
                alpn:
                  - h3
        """.trimIndent()
        val proxies = runBlocking { RawUpdater.parseRaw(clashYaml) }
        assertNotNull(proxies)
        assertEquals(1, proxies!!.size)
        val parsedClash = proxies[0] as HysteriaBean
        assertEquals(1, parsedClash.protocolVersion)
        assertEquals("clash-hy1", parsedClash.name)
        assertEquals("5.6.7.8", parsedClash.serverAddress)
        assertEquals("8443,20000-30000", parsedClash.serverPorts)
        assertEquals("clash-secret", parsedClash.authPayload)
        assertEquals("clash-obfs", parsedClash.obfuscation)
        assertEquals("clash-hy1.example.org", parsedClash.sni)
        assertEquals(60, parsedClash.uploadMbps)
        assertEquals(120, parsedClash.downloadMbps)
        assertEquals(25, parsedClash.hopInterval)
        assertTrue(parsedClash.disableMtuDiscovery)
        assertTrue(parsedClash.allowInsecure)

        val clashOutbound = buildSingBoxOutboundHysteriaBean(parsedClash) as SingBoxOptions.Outbound_HysteriaOptions
        assertEquals("hysteria", clashOutbound.type)
        assertEquals("5.6.7.8", clashOutbound.server)
        assertEquals(8443, clashOutbound.server_port)
        assertEquals(listOf("8443:8443", "20000:30000"), clashOutbound.server_ports)
        assertEquals("25s", clashOutbound.hop_interval)
        assertEquals("clash-secret", clashOutbound.auth_str)
        assertEquals(60, clashOutbound.up_mbps)
        assertEquals(120, clashOutbound.down_mbps)
        assertTrue(clashOutbound.tls.insecure)

        // Test Base64 Auth
        val hy1Base64Bean = HysteriaBean().apply {
            initializeDefaultValues()
            protocolVersion = 1
            serverAddress = "9.10.11.12"
            serverPort = 443
            serverPorts = "443"
            authPayloadType = HysteriaBean.TYPE_BASE64
            authPayload = "base64payload=="
        }
        val base64Outbound = buildSingBoxOutboundHysteriaBean(hy1Base64Bean) as SingBoxOptions.Outbound_HysteriaOptions
        assertEquals("base64payload==", base64Outbound.auth)
        assertNull(base64Outbound.auth_str)
    }

    @Test
    fun testSnellAndSSHParsingAndBuilding() {
        val snellBean = SnellBean().apply {
            serverAddress = "1.2.3.4"
            serverPort = 8000
            psk = "snellpsk"
            version = 4
            obfsMode = "http"
            obfsHost = "snell.example.com"
            reuse = true
        }
        val snellOutbound = buildSingBoxOutboundSnellBean(snellBean)
        assertEquals("snell", snellOutbound.type)
        assertEquals("1.2.3.4", snellOutbound.server)
        assertEquals(8000, snellOutbound.server_port)
        assertEquals("snellpsk", snellOutbound.psk)
        assertEquals(4, snellOutbound.version)
        assertEquals("http", snellOutbound.obfs_mode)
        assertEquals("snell.example.com", snellOutbound.obfs_host)
        assertEquals(true, snellOutbound.reuse)

        // Test Snell v6 building
        val snell6Bean = SnellBean().apply {
            serverAddress = "127.0.0.1"
            serverPort = 18260
            psk = "test-snell-psk-123456"
            version = 6
            mode = "unshaped"
            userKey = "user123"
            reuse = true
        }
        val snell6Outbound = buildSingBoxOutboundSnellBean(snell6Bean)
        assertEquals("snell", snell6Outbound.type)
        assertEquals("127.0.0.1", snell6Outbound.server)
        assertEquals(18260, snell6Outbound.server_port)
        assertEquals("test-snell-psk-123456", snell6Outbound.psk)
        assertEquals(6, snell6Outbound.version)
        assertEquals("unshaped", snell6Outbound.mode)
        assertEquals("user123", snell6Outbound.userkey)
        assertEquals(true, snell6Outbound.reuse)

        // Test Snell URI roundtrip
        val uri = snell6Bean.toUri()
        val parsed = parseSnell(uri)
        assertEquals("127.0.0.1", parsed.serverAddress)
        assertEquals(18260, parsed.serverPort)
        assertEquals("test-snell-psk-123456", parsed.psk)
        assertEquals(6, parsed.version)
        assertEquals("unshaped", parsed.mode)
        assertEquals("user123", parsed.userKey)
        assertEquals(true, parsed.reuse)

        val sshBean = SSHBean().apply {
            serverAddress = "1.2.3.4"
            serverPort = 22
            username = "root"
            password = "sshpassword"
            authType = SSHBean.AUTH_TYPE_PASSWORD
        }
        val sshOutbound = buildSingBoxOutboundSSHBean(sshBean)
        assertEquals("ssh", sshOutbound.type)
        assertEquals("1.2.3.4", sshOutbound.server)
        assertEquals(22, sshOutbound.server_port)
        assertEquals("root", sshOutbound.user)
        assertEquals("sshpassword", sshOutbound.password)
    }

    @Test
    fun testNaiveParsingAndBuilding() {
        val link = "naive+https://testuser:testpassword@naive.example.com:443?sni=sni.example.com&cert=mycert&insecure-concurrency=4#test-naive"
        val bean = parseNaive(link)

        assertEquals("https", bean.proto)
        assertEquals("naive.example.com", bean.serverAddress)
        assertEquals(443, bean.serverPort)
        assertEquals("testuser", bean.username)
        assertEquals("testpassword", bean.password)
        assertEquals("sni.example.com", bean.sni)
        assertEquals("mycert", bean.certificates)
        assertEquals(4, bean.insecureConcurrency)
        assertEquals("test-naive", bean.name)

        val outbound = buildSingBoxOutboundNaiveBean(bean)
        assertEquals("naive", outbound.type)
        assertEquals("naive.example.com", outbound.server)
        assertEquals(443, outbound.server_port)
        assertEquals("testuser", outbound.username)
        assertEquals("testpassword", outbound.password)
        assertEquals(4, outbound.insecure_concurrency)
        assertNotNull(outbound.tls)
        assertEquals(true, outbound.tls.enabled)
        assertEquals("sni.example.com", outbound.tls.server_name)
        assertEquals("mycert", outbound.tls.certificate)
        assertNull(outbound.tls.fragment)
        assertNull(outbound.tls.record_fragment)

        // Test clone & Kryo round-trip
        val cloned = bean.clone()
        assertEquals("https", cloned.proto)
        assertEquals("naive.example.com", cloned.serverAddress)
        assertEquals(443, cloned.serverPort)
        assertEquals("testuser", cloned.username)
        assertEquals("testpassword", cloned.password)
        assertEquals("sni.example.com", cloned.sni)
        assertEquals("mycert", cloned.certificates)
        assertEquals(4, cloned.insecureConcurrency)

        // Test URI roundtrip
        val uri = bean.toUri()
        val reParsed = parseNaive(uri)
        assertEquals("https", reParsed.proto)
        assertEquals("naive.example.com", reParsed.serverAddress)
        assertEquals(443, reParsed.serverPort)
        assertEquals("testuser", reParsed.username)
        assertEquals("testpassword", reParsed.password)
        assertEquals("sni.example.com", reParsed.sni)
        assertEquals("mycert", reParsed.certificates)
        assertEquals(4, reParsed.insecureConcurrency)
    }

    @Test
    fun testMieruParsingAndBuilding() {
        // Test Mieru with port ranges and multiplexing
        val bean = MieruBean().apply {
            serverAddress = "mieru.example.com"
            serverPorts = "2000-3000, 8443"
            protocol = "tcp"
            username = "testuser"
            password = "testpassword"
            multiplexing = "MULTIPLEXING_MIDDLE"
        }
        val outbound = buildSingBoxOutboundMieruBean(bean)
        assertEquals("mieru", outbound.type)
        assertEquals("mieru.example.com", outbound.server)
        assertEquals("TCP", outbound.transport)
        assertEquals("testuser", outbound.username)
        assertEquals("testpassword", outbound.password)
        assertEquals("MULTIPLEXING_MIDDLE", outbound.multiplexing)
        assertEquals(2, outbound.server_ports.size)
        assertEquals("2000-3000", outbound.server_ports[0])
        assertEquals("8443-8443", outbound.server_ports[1])

        // Test Mieru with single port, UDP MTU, handshakeMode, and v3.41.0 TCP fragment JSON trafficPattern
        val singlePortBean = MieruBean().apply {
            serverAddress = "1.2.3.4"
            serverPorts = "8443"
            protocol = "UDP"
            username = "u"
            password = "p"
            mtu = 1350
            multiplexing = "MULTIPLEXING_OFF"
            handshakeMode = "HANDSHAKE_NO_WAIT"
            trafficPattern = """{"tcpFragment":{"enable":true,"maxSleepMs":10,"target":"TCP_FRAGMENT_TARGET_FIRST_WRITE","minLen":8,"maxLen":16,"maxFragments":2}}"""
        }
        val singleOutbound = buildSingBoxOutboundMieruBean(singlePortBean)
        assertEquals(8443, singleOutbound.server_port)
        assertNull(singleOutbound.server_ports)
        assertEquals("UDP", singleOutbound.transport)
        assertEquals(1350, singleOutbound.mtu)
        assertEquals("MULTIPLEXING_OFF", singleOutbound.multiplexing)
        assertEquals("HANDSHAKE_NO_WAIT", singleOutbound.handshake_mode)
        assertTrue(singleOutbound.traffic_pattern.contains("TCP_FRAGMENT_TARGET_FIRST_WRITE"))

        // Test clone & Kryo roundtrip
        val cloned = singlePortBean.clone()
        assertEquals("1.2.3.4", cloned.serverAddress)
        assertEquals("8443", cloned.serverPorts)
        assertEquals("UDP", cloned.protocol)
        assertEquals("u", cloned.username)
        assertEquals("p", cloned.password)
        assertEquals(1350, cloned.mtu)
        assertEquals("MULTIPLEXING_OFF", cloned.multiplexing)
        assertEquals("HANDSHAKE_NO_WAIT", cloned.handshakeMode)
        assertEquals(singlePortBean.trafficPattern, cloned.trafficPattern)
    }

    @Test
    fun testMASQUEParsingAndBuilding() {
        val link = "masque://testuser:testpass@masque.example.com:8443?path=%2Fmasque&version=3&disable_version_fallback=true&sni=masque.example.com&alpn=h3&allowInsecure=true&disableSNI=false&mtu=1350#test-masque"
        val bean = parseMASQUE(link)

        assertEquals("masque.example.com", bean.serverAddress)
        assertEquals(8443, bean.serverPort)
        assertEquals("testuser", bean.username)
        assertEquals("testpass", bean.password)
        assertEquals("/masque", bean.path)
        assertEquals(3, bean.httpVersion)
        assertEquals(true, bean.disableVersionFallback)
        assertEquals("masque.example.com", bean.serverName)
        assertEquals("h3", bean.alpn)
        assertEquals(true, bean.allowInsecure)
        assertEquals(false, bean.disableSNI)
        assertEquals(1350, bean.mtu)
        assertEquals("test-masque", bean.name)

        val endpoint = buildSingBoxEndpointMASQUEBean(bean)
        assertEquals("masque-client", endpoint.type)
        assertEquals("masque.example.com", endpoint.server)
        assertEquals(8443, endpoint.server_port)
        assertEquals("testuser", endpoint.username)
        assertEquals("testpass", endpoint.password)
        assertEquals("/masque", endpoint.path)
        assertEquals(3, endpoint.version)
        assertEquals(true, endpoint.disable_version_fallback)
        assertEquals(1350, endpoint.mtu)
        assertNotNull(endpoint.tls)
        assertEquals(true, endpoint.tls.enabled)
        assertEquals("masque.example.com", endpoint.tls.server_name)
        assertEquals(listOf("h3"), endpoint.tls.alpn)
        assertEquals(true, endpoint.tls.insecure)

        // Test clone & Kryo round-trip
        val cloned = bean.clone()
        assertEquals("masque.example.com", cloned.serverAddress)
        assertEquals(8443, cloned.serverPort)
        assertEquals("testuser", cloned.username)
        assertEquals("testpass", cloned.password)
        assertEquals("/masque", cloned.path)
        assertEquals(3, cloned.httpVersion)
        assertEquals(true, cloned.disableVersionFallback)
        assertEquals(1350, cloned.mtu)

        // Test URI roundtrip
        val uri = bean.toUri()
        val reParsed = parseMASQUE(uri)
        assertEquals("masque.example.com", reParsed.serverAddress)
        assertEquals(8443, reParsed.serverPort)
        assertEquals("testuser", reParsed.username)
        assertEquals("testpass", reParsed.password)
        assertEquals("/masque", reParsed.path)
        assertEquals(3, reParsed.httpVersion)
        assertEquals(true, reParsed.disableVersionFallback)
        assertEquals(1350, reParsed.mtu)
        assertEquals("test-masque", reParsed.name)

        // Test global Formats.parseProxies
        val entities = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(uri) }
        assertEquals(1, entities.size)
        assertTrue(entities[0] is MASQUEBean)
        val fromFormat = entities[0] as MASQUEBean
        assertEquals("masque.example.com", fromFormat.serverAddress)
        assertEquals(8443, fromFormat.serverPort)
    }

    @Test
    fun testMASQUEWarpModeAndEndpointParsing() {
        val link = "masque://engage.cloudflareclient.com:443?version=2&warp=1&address=172.16.0.2%2F32%2C2606%3A4700%3A110%3A%3A2%2F128#warp-masque"
        val bean = parseMASQUE(link)

        assertEquals(2, bean.httpVersion)
        assertEquals(true, bean.warp)
        assertEquals("172.16.0.2/32,2606:4700:110::2/128", bean.localAddress)

        val endpoint = buildSingBoxEndpointMASQUEBean(bean)
        assertEquals("masque-client", endpoint.type)
        assertEquals("cf-connect-ip", endpoint.protocol)
        assertEquals("/", endpoint.path)
        assertEquals("plain", endpoint.http2_connect_mode)
        assertEquals(true, endpoint.disable_capsule_context_id)
        assertEquals(listOf("172.16.0.2/32", "2606:4700:110::2/128"), endpoint.address)
        assertEquals(listOf("cloudflareaccess.com"), endpoint.headers["Host"])
        assertEquals(listOf("cf-connect-ip"), endpoint.headers["cf-connect-proto"])
        assertEquals(listOf("false"), endpoint.headers["pq-enabled"])
        assertNotNull(endpoint.tls)
        assertEquals("consumer-masque.cloudflareclient.com", endpoint.tls.server_name)

        // Custom headers / SNI / path override WARP defaults
        val customWarp = bean.clone().apply {
            path = "/custom"
            serverName = "custom.sni.example"
            headers = "host: custom.host.example\nX-Extra: val"
        }
        val customEp = buildSingBoxEndpointMASQUEBean(customWarp)
        assertEquals("/custom", customEp.path)
        assertEquals("custom.sni.example", customEp.tls.server_name)
        assertEquals(listOf("custom.host.example"), customEp.headers["host"])
        assertNull(customEp.headers["Host"])
        assertEquals(listOf("val"), customEp.headers["X-Extra"])
        assertEquals(listOf("cf-connect-ip"), customEp.headers["cf-connect-proto"])

        // Kryo v1 round-trip
        val cloned = bean.clone()
        assertEquals(true, cloned.warp)
        assertEquals("172.16.0.2/32,2606:4700:110::2/128", cloned.localAddress)

        // URI round-trip
        val uri = bean.toUri()
        assertTrue(uri.contains("warp=1"))
        val reParsed = parseMASQUE(uri)
        assertEquals(true, reParsed.warp)
        assertEquals("172.16.0.2/32,2606:4700:110::2/128", reParsed.localAddress)
        assertEquals("warp-masque", reParsed.name)

        // parseMASQUEEndpoint strips WARP default path, SNI, and default headers
        val jsonMap = mapOf(
            "type" to "masque-client",
            "tag" to "cf-warp",
            "server" to "162.159.198.1",
            "server_port" to 443,
            "protocol" to "cf-connect-ip",
            "path" to "/",
            "version" to 2,
            "http2_connect_mode" to "plain",
            "disable_capsule_context_id" to true,
            "address" to listOf("172.16.0.2/32", "2606:4700:110::2/128"),
            "headers" to mapOf(
                "Host" to listOf("cloudflareaccess.com"),
                "cf-connect-proto" to listOf("cf-connect-ip"),
                "pq-enabled" to listOf("false"),
                "X-Custom" to listOf("keep"),
            ),
            "tls" to mapOf(
                "enabled" to true,
                "server_name" to "consumer-masque.cloudflareclient.com",
            ),
        )
        val parsedEp = parseMASQUEEndpoint(jsonMap)
        assertEquals("cf-warp", parsedEp.name)
        assertEquals(true, parsedEp.warp)
        assertEquals("", parsedEp.path)
        assertEquals("", parsedEp.serverName)
        assertEquals("X-Custom:keep", parsedEp.headers)
        assertEquals("172.16.0.2/32\n2606:4700:110::2/128", parsedEp.localAddress)

        // initializeDefaultValues disables warp when TLS is disabled
        val noTlsWarp = MASQUEBean().apply {
            enableTLS = false
            httpVersion = 3
            warp = true
            initializeDefaultValues()
        }
        assertEquals(false, noTlsWarp.warp)
        assertEquals(2, noTlsWarp.httpVersion)

        // Card displayDetailedType shows MASQUE/WARP
        val entity = ProxyEntity().putBean(bean)
        assertEquals("MASQUE/WARP", entity.displayDetailedType())
    }

    @Test
    fun testIKEv2ParsingBuildingAndRoundTrip() {
        val original = IKEv2Bean().apply {
            name = "office-ikev2"
            serverAddress = "vpn.example.com"
            serverPort = 500
            localId = "client@example.com"
            remoteId = "vpn.example.com"
            authType = IKEv2Bean.AUTH_EAP_TLS
            preSharedKey = "psk-secret"
            username = "alice"
            password = "secret"
            certificate = "CA-PEM"
            clientCertificate = "CLIENT-PEM"
            clientKey = "KEY-PEM"
            eapTlsIdentity = "eap-alice"
            eapTlsServerName = "radius.example.com"
            eapTlsCertificate = "EAP-CA"
            eapTlsClientCertificate = "EAP-CLIENT"
            eapTlsClientKey = "EAP-KEY"
            transport = IKEv2Bean.TRANSPORT_UDP_ENCAPSULATION
            natTraversalPort = 4501
            tcpFallback = true
            tcpFallbackPort = 443
            mtu = 1380
            postQuantum = IKEv2Bean.POST_QUANTUM_PREFERRED
        }

        // Kryo round-trip
        val restored = original.clone()
        assertEquals(original.name, restored.name)
        assertEquals(original.serverAddress, restored.serverAddress)
        assertEquals(original.serverPort, restored.serverPort)
        assertEquals(original.localId, restored.localId)
        assertEquals(original.remoteId, restored.remoteId)
        assertEquals(original.authType, restored.authType)
        assertEquals(original.preSharedKey, restored.preSharedKey)
        assertEquals(original.eapTlsIdentity, restored.eapTlsIdentity)
        assertEquals(original.eapTlsServerName, restored.eapTlsServerName)
        assertEquals(original.eapTlsCertificate, restored.eapTlsCertificate)
        assertEquals(original.eapTlsClientCertificate, restored.eapTlsClientCertificate)
        assertEquals(original.eapTlsClientKey, restored.eapTlsClientKey)
        assertEquals(original.transport, restored.transport)
        assertEquals(original.natTraversalPort, restored.natTraversalPort)
        assertEquals(original.tcpFallback, restored.tcpFallback)
        assertEquals(original.tcpFallbackPort, restored.tcpFallbackPort)
        assertEquals(original.mtu, restored.mtu)
        assertEquals(original.postQuantum, restored.postQuantum)

        // EAP-TLS endpoint build
        val eapEndpoint = buildSingBoxEndpointIKEv2Bean(original)
        assertEquals("ikev2-client", eapEndpoint.type)
        assertEquals("vpn.example.com", eapEndpoint.server)
        assertEquals(500, eapEndpoint.server_port)
        assertEquals("udp_encapsulation", eapEndpoint.transport)
        assertEquals(4501, eapEndpoint.nat_traversal_port)
        assertEquals(true, eapEndpoint.tcp_fallback)
        assertEquals(443, eapEndpoint.tcp_fallback_port)
        assertEquals(1380, eapEndpoint.mtu)
        assertEquals("preferred", eapEndpoint.post_quantum)
        assertNull(eapEndpoint.pre_shared_key)
        assertNull(eapEndpoint.username)
        assertEquals(listOf("CA-PEM"), eapEndpoint.certificate)
        assertNotNull(eapEndpoint.eap_tls)
        assertEquals("eap-alice", eapEndpoint.eap_tls.identity)
        assertEquals("radius.example.com", eapEndpoint.eap_tls.server_name)
        assertEquals(listOf("EAP-CA"), eapEndpoint.eap_tls.certificate)
        assertEquals(listOf("EAP-CLIENT"), eapEndpoint.eap_tls.client_certificate)
        assertEquals(listOf("EAP-KEY"), eapEndpoint.eap_tls.client_key)

        // TCP transport omits NAT-T and TCP fallback
        val tcpBean = IKEv2Bean().apply {
            initializeDefaultValues()
            serverAddress = "vpn.example.com"
            authType = IKEv2Bean.AUTH_PASSWORD
            username = "alice"
            password = "secret"
            certificate = "CA-PEM"
            transport = IKEv2Bean.TRANSPORT_TCP
            natTraversalPort = 4500
            tcpFallback = true
            tcpFallbackPort = 443
        }
        val tcpEp = buildSingBoxEndpointIKEv2Bean(tcpBean)
        assertEquals("tcp", tcpEp.transport)
        assertNull(tcpEp.nat_traversal_port)
        assertNull(tcpEp.tcp_fallback)
        assertNull(tcpEp.tcp_fallback_port)
        assertEquals("alice", tcpEp.username)
        assertEquals("secret", tcpEp.password)

        // JSON endpoint parsing + authType inference
        val parsedCert = parseIKEv2Endpoint(
            mapOf(
                "type" to "ikev2-client",
                "tag" to "corp",
                "server" to "vpn.corp.example",
                "server_port" to 4500,
                "local_id" to "user@corp.example",
                "remote_id" to "vpn.corp.example",
                "transport" to "udp_encapsulation",
                "post_quantum" to "preferred",
                "mtu" to 1360,
                "certificate" to listOf("CA-PEM"),
                "client_certificate" to listOf("CLIENT-PEM"),
                "client_key" to listOf("KEY-PEM"),
            )
        )
        assertEquals("corp", parsedCert.name)
        assertEquals(IKEv2Bean.AUTH_CERT, parsedCert.authType)
        assertEquals("CLIENT-PEM", parsedCert.clientCertificate)
        assertEquals("KEY-PEM", parsedCert.clientKey)

        // ProxyEntity integration
        val entity = ProxyEntity().putBean(parsedCert)
        assertEquals(ProxyEntity.TYPE_IKEV2, entity.type)
        assertEquals("IKEv2", entity.displayType())
        assertEquals("IKEv2/UDP-Encap", entity.displayDetailedType())
    }

    @Test
    fun testClashMetaYamlParsing() = runBlocking {
        val yaml = """
            proxies:
              - name: "Clash SS UoT"
                type: ss
                server: 1.2.3.4
                port: 8388
                cipher: aes-256-gcm
                password: secret
                udp-over-tcp: true
                uot-version: 2

              - name: "Clash HY2"
                type: hysteria2
                server: 1.2.3.4
                port: 443
                password: hypass
                sni: hy2.example.com
                hop-interval: 15
                hop-interval-max: 45
                pin-sha256: 1234567890abcdef
                bbr: standard

              - name: "Clash TUIC"
                type: tuic
                server: 1.2.3.4
                port: 8443
                uuid: a5d09f63-0797-4b77-a859-96843440be54
                password: tuicpass
                udp-over-stream: true
                heartbeat: 12s

              - name: "Clash WireGuard"
                type: wireguard
                server: 1.2.3.4
                port: 51820
                ip: 10.0.0.2/32
                ipv6: fd00::2/128
                public-key: VNCR8uuNIIsW2+PpzeN2DwQmuz+ZirlLMoAIM1CulS0=
                private-key: J+qTi6nj6NRm9ncQ8vUn99YDnzvwifvxlTVSaOFXXe4=
                preshared-key: yD3a8mvUoKN4qEO3icjpYVECbFlaIpR2Updf7AEmK3I=
                reserved: [1, 2, 3]
                mtu: 1420
                workers: 4
                system-interface: true

              - name: "Clash Juicity"
                type: juicity
                server: 1.2.3.4
                port: 443
                uuid: 12345678-1234-1234-1234-123456789012
                password: juipassword
                sni: jui.example.com
                skip-cert-verify: true

              - name: "Clash ShadowQUIC"
                type: shadowquic
                server: 1.2.3.4
                port: 443
                username: squser
                password: sqpass
                sni: sq.example.com
                udp-mode: stream
                zero-rtt: true
                congestion: bbr

              - name: "Clash VLESS XHTTP Reality"
                type: vless
                server: 1.2.3.4
                port: 443
                uuid: a5d09f63-0797-4b77-a859-96843440be54
                network: xhttp
                xhttp-opts:
                  mode: auto
                  path: /my-xhttp
                  host: xhttp.example.com
                reality-opts:
                  public-key: 1111111111111111111111111111111111111111111
                  short-id: "1234"
                client-fingerprint: chrome

              - name: "Clash Trojan"
                type: trojan
                server: 1.2.3.4
                port: 443
                password: trojanpassword
                sni: trojan.example.com
                skip-cert-verify: true

              - name: "Clash AnyTLS"
                type: anytls
                server: 1.2.3.4
                port: 443
                password: anypassword
                sni: anytls.example.com
                skip-cert-verify: true
        """.trimIndent()

        val proxies = RawUpdater.parseRaw(yaml)
        assertNotNull(proxies)
        assertEquals(9, proxies!!.size)

        val ssBean = proxies[0] as ShadowsocksBean
        assertEquals("Clash SS UoT", ssBean.name)
        assertEquals(true, ssBean.sUoT)
        assertEquals(2, ssBean.sUoTVersion)

        val hy2Bean = proxies[1] as HysteriaBean
        assertEquals("Clash HY2", hy2Bean.name)
        assertEquals(15, hy2Bean.hopInterval)
        assertEquals(45, hy2Bean.hopIntervalMax)
        assertEquals("1234567890abcdef", hy2Bean.pinSHA256)
        assertEquals("standard", hy2Bean.bbrProfile)

        val tuicBean = proxies[2] as TuicBean
        assertEquals("Clash TUIC", tuicBean.name)
        assertEquals(true, tuicBean.udpOverStream)
        assertEquals(12, tuicBean.heartbeat)

        val wgBean = proxies[3] as WireGuardBean
        assertEquals("Clash WireGuard", wgBean.name)
        assertEquals(51820, wgBean.serverPort)
        assertEquals("1,2,3", wgBean.reserved)
        assertEquals(4, wgBean.workers)
        assertEquals(true, wgBean.systemInterface)

        val juiBean = proxies[4] as JuicityBean
        assertEquals("Clash Juicity", juiBean.name)
        assertEquals("12345678-1234-1234-1234-123456789012", juiBean.uuid)
        assertEquals("juipassword", juiBean.password)
        assertEquals("jui.example.com", juiBean.sni)
        assertEquals(true, juiBean.allowInsecure)

        val sqBean = proxies[5] as ShadowQUICBean
        assertEquals("Clash ShadowQUIC", sqBean.name)
        assertEquals("squser", sqBean.username)
        assertEquals("sqpass", sqBean.password)
        assertEquals("sq.example.com", sqBean.sni)
        assertEquals(true, sqBean.udpOverStream)
        assertEquals(true, sqBean.zeroRttHandshake)
        assertEquals("bbr", sqBean.congestionControl)

        val vlessBean = proxies[6] as VMessBean
        assertEquals("Clash VLESS XHTTP Reality", vlessBean.name)
        assertTrue(vlessBean.isVLESS)
        assertEquals("xhttp", vlessBean.type)
        assertEquals("auto", vlessBean.xhttpMode)
        assertEquals("/my-xhttp", vlessBean.path)
        assertEquals("1111111111111111111111111111111111111111111", vlessBean.realityPubKey)
        assertEquals("1234", vlessBean.realityShortId)
        assertEquals("chrome", vlessBean.utlsFingerprint)

        val trojanBean = proxies[7] as TrojanBean
        assertEquals("Clash Trojan", trojanBean.name)
        assertEquals("trojanpassword", trojanBean.password)
        assertEquals("trojan.example.com", trojanBean.sni)
        assertEquals(true, trojanBean.allowInsecure)

        val anyBean = proxies[8] as AnyTLSBean
        assertEquals("Clash AnyTLS", anyBean.name)
        assertEquals("anypassword", anyBean.password)
        assertEquals("anytls.example.com", anyBean.sni)
        assertEquals(true, anyBean.allowInsecure)
    }

    @Test
    fun testShadowsocksWithShadowTLSPlugin() {
        val link = "ss://MjAyMi1ibGFrZTMtYWVzLTEyOC1nY206c3NwYXNzd29yZA==@1.2.3.4:443?plugin=shadow-tls%3Bhost%3Dgateway.icloud.com%3Bpassword%3Dstlspass%3Bversion%3D3%3Bfingerprint%3Dchrome#test-ss-stls"
        val bean = parseShadowsocks(link)

        assertEquals("1.2.3.4", bean.serverAddress)
        assertEquals(443, bean.serverPort)
        assertEquals("2022-blake3-aes-128-gcm", bean.method)
        assertEquals("sspassword", bean.password)
        assertEquals("shadow-tls;host=gateway.icloud.com;password=stlspass;version=3;fingerprint=chrome", bean.plugin)
        assertEquals("test-ss-stls", bean.name)

        val opts = PluginOptions("shadow-tls", bean.plugin.substringAfter(";"))
        assertEquals("gateway.icloud.com", opts["host"])
        assertEquals("stlspass", opts["password"])
        assertEquals("3", opts["version"])
        assertEquals("chrome", opts["fingerprint"])

        val outbound = buildSingBoxOutboundShadowsocksBean(bean)
        assertEquals("shadowsocks", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(443, outbound.server_port)
        assertNull(outbound.plugin)
        assertNull(outbound.plugin_opts)
        assertNotNull(outbound.udp_over_tcp)
        assertEquals(true, outbound.udp_over_tcp.enabled)

        // Test parseShadowsocks with shadowtls alias (without hyphen)
        val aliasLink = "ss://MjAyMi1ibGFrZTMtYWVzLTEyOC1nY206c3NwYXNzd29yZA==@1.2.3.4:443?plugin=shadowtls%3Bhost%3Dgateway.icloud.com%3Bpassword%3Dstlspass%3Bversion%3D3#test-alias"
        val aliasBean = parseShadowsocks(aliasLink)
        assertEquals("shadow-tls;host=gateway.icloud.com;password=stlspass;version=3", aliasBean.plugin)

        // Test parseShadowTLSLink and toUri round-trip
        val stlsLink = "shadow-tls://secretpass@my.shadowtls.net:8443?host=gateway.icloud.com&version=3&fingerprint=chrome#my-stls"
        val parsedStls = parseShadowTLSLink(stlsLink)
        assertEquals("my.shadowtls.net", parsedStls.serverAddress)
        assertEquals(8443, parsedStls.serverPort)
        assertEquals("secretpass", parsedStls.password)
        assertEquals(3, parsedStls.version)
        assertEquals("gateway.icloud.com", parsedStls.sni)
        assertEquals("chrome", parsedStls.utlsFingerprint)
        assertEquals("my-stls", parsedStls.name)

        val exportedUri = parsedStls.toUri()
        val reParsedStls = parseShadowTLSLink(exportedUri)
        assertEquals(parsedStls.serverAddress, reParsedStls.serverAddress)
        assertEquals(parsedStls.serverPort, reParsedStls.serverPort)
        assertEquals(parsedStls.password, reParsedStls.password)
        assertEquals(parsedStls.version, reParsedStls.version)
        assertEquals(parsedStls.sni, reParsedStls.sni)
        assertEquals(parsedStls.utlsFingerprint, reParsedStls.utlsFingerprint)
    }

    @Test
    fun testClashShadowsocksShadowTLS() = runBlocking {
        val yaml = """
            proxies:
              - name: "SS-ShadowTLS"
                type: ss
                server: 1.2.3.4
                port: 443
                cipher: 2022-blake3-aes-128-gcm
                password: "sspassword"
                plugin: shadow-tls
                plugin-opts:
                  host: gateway.icloud.com
                  password: shadowtlspassword
                  version: 3
                  client-fingerprint: chrome
              - name: "Standalone-ShadowTLS"
                type: shadow-tls
                server: 5.6.7.8
                port: 8443
                password: standalonepassword
                version: 3
                sni: gateway.icloud.com
                client-fingerprint: chrome
        """.trimIndent()

        val proxies = RawUpdater.parseRaw(yaml)
        assertNotNull(proxies)
        assertEquals(2, proxies!!.size)

        val ssBean = proxies[0] as ShadowsocksBean
        assertEquals("SS-ShadowTLS", ssBean.name)
        assertEquals("1.2.3.4", ssBean.serverAddress)
        assertEquals(443, ssBean.serverPort)
        assertEquals("2022-blake3-aes-128-gcm", ssBean.method)
        assertEquals("sspassword", ssBean.password)
        assertEquals(true, ssBean.sUoT)
        assertEquals("shadow-tls;host=gateway.icloud.com;password=shadowtlspassword;version=3;fingerprint=chrome", ssBean.plugin)

        val stlsBean = proxies[1] as ShadowTLSBean
        assertEquals("Standalone-ShadowTLS", stlsBean.name)
        assertEquals("5.6.7.8", stlsBean.serverAddress)
        assertEquals(8443, stlsBean.serverPort)
        assertEquals("standalonepassword", stlsBean.password)
        assertEquals(3, stlsBean.version)
        assertEquals("gateway.icloud.com", stlsBean.sni)
        assertEquals("chrome", stlsBean.utlsFingerprint)

        val stlsOutbound = buildSingBoxOutboundShadowTLSBean(stlsBean)
        assertEquals("shadowtls", stlsOutbound.type)
        assertEquals("5.6.7.8", stlsOutbound.server)
        assertEquals(8443, stlsOutbound.server_port)
        assertEquals(3, stlsOutbound.version)
        assertEquals("standalonepassword", stlsOutbound.password)
        assertNotNull(stlsOutbound.tls)
        assertEquals("gateway.icloud.com", stlsOutbound.tls.server_name)

        // Test toUri on parsed Clash standalone ShadowTLS
        val uri = stlsBean.toUri()
        assertTrue(uri.startsWith("shadow-tls://"))
        val fromUri = parseShadowTLSLink(uri)
        assertEquals(stlsBean.serverAddress, fromUri.serverAddress)
        assertEquals(stlsBean.serverPort, fromUri.serverPort)
        assertEquals(stlsBean.password, fromUri.password)

        // Test Formats.parseProxies with shadowtls:// and shadow-tls://
        val proxiesFromLink = io.nekohasekai.sagernet.ktx.parseProxies("shadow-tls://secret@1.1.1.1:443?host=cloudflare.com#cf")
        assertEquals(1, proxiesFromLink.size)
        val linkBean = proxiesFromLink[0] as ShadowTLSBean
        assertEquals("1.1.1.1", linkBean.serverAddress)
        assertEquals("secret", linkBean.password)
        assertEquals("cloudflare.com", linkBean.sni)
    }

    @Test
    fun testHysteriaPluginFallbackToCore() {
        val bean1 = HysteriaBean().apply {
            protocolVersion = 1
            serverAddress = "1.2.3.4"
            serverPort = 443
            authPayload = "testpass"
        }
        val entity1 = ProxyEntity().apply {
            type = ProxyEntity.TYPE_HYSTERIA
            hysteriaBean = bean1
        }
        assertTrue(bean1.canUseSingBox())
        assertFalse(entity1.needExternal())
        assertTrue(entity1.canRunOrInternal())

        val bean2 = HysteriaBean().apply {
            protocolVersion = 2
            serverAddress = "5.6.7.8"
            serverPort = 8443
            authPayload = "testpass"
        }
        val entity2 = ProxyEntity().apply {
            type = ProxyEntity.TYPE_HYSTERIA
            hysteriaBean = bean2
        }
        assertTrue(bean2.canUseSingBox())
        assertFalse(entity2.needExternal())
        assertTrue(entity2.canRunOrInternal())

        // Test Juicity prioritizes sing-box native core
        val juicityBean = JuicityBean().apply {
            serverAddress = "juicity.example.com"
            serverPort = 443
            uuid = "test-uuid"
            password = "test-password"
        }
        val juicityEntity = ProxyEntity().apply {
            type = ProxyEntity.TYPE_JUICITY
            this.juicityBean = juicityBean
        }
        assertTrue(juicityBean.canUseSingBox())
        assertFalse(juicityEntity.needExternal())
        assertTrue(juicityEntity.canRunOrInternal())

        // Test Naive prioritizes sing-box native core
        val naiveBean = NaiveBean().apply {
            serverAddress = "naive.example.com"
            serverPort = 443
            username = "user"
            password = "pwd"
        }
        val naiveEntity = ProxyEntity().apply {
            type = ProxyEntity.TYPE_NAIVE
            this.naiveBean = naiveBean
        }
        assertTrue(naiveBean.canUseSingBox())
        assertFalse(naiveEntity.needExternal())
        assertTrue(naiveEntity.canRunOrInternal())

        // Test Mieru prioritizes sing-box native core
        val mieruBean = MieruBean().apply {
            serverAddress = "mieru.example.com"
            serverPorts = "443-2566"
            username = "2886685"
            password = "pwd"
        }
        val mieruEntity = ProxyEntity().apply {
            type = ProxyEntity.TYPE_MIERU
            this.mieruBean = mieruBean
        }
        assertTrue(mieruBean.canUseSingBox())
        assertFalse(mieruEntity.needExternal())
        assertTrue(mieruEntity.canRunOrInternal())

        // Test Shadowsocks native core
        val ssBean = ShadowsocksBean().apply {
            serverAddress = "1.1.1.1"
            serverPort = 8388
            password = "pwd"
            method = "2022-blake3-aes-128-gcm"
        }
        val ssEntity = ProxyEntity().apply {
            type = ProxyEntity.TYPE_SS
            this.ssBean = ssBean
        }
        assertFalse(ssEntity.needExternal())
        assertTrue(ssEntity.canRunOrInternal())
    }

    @Test
    fun testTrustTunnelParsingAndBuilding() {
        val bean = TrustTunnelBean().apply {
            initializeDefaultValues()
            name = "test-trusttunnel"
            serverAddress = "1.2.3.4"
            serverPort = 443
            username = "ttuser"
            password = "ttpassword"
            sni = "tt.example.com"
            quic = true
            healthCheck = true
            alpn = "h3"
            allowInsecure = false
        }
        val outbound = buildSingBoxOutboundTrustTunnelBean(bean)
        assertEquals("trusttunnel", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(443, outbound.server_port)
        assertEquals("ttuser", outbound.username)
        assertEquals("ttpassword", outbound.password)
        assertEquals(true, outbound.quic)
        assertEquals("tt.example.com", outbound.tls?.server_name)
        assertNull(outbound.tls?.utls)

        // Test Outbound with uTLS
        bean.utlsFingerprint = "chrome"
        val outboundWithUtls = buildSingBoxOutboundTrustTunnelBean(bean)
        assertNotNull(outboundWithUtls.tls?.utls)
        assertEquals(true, outboundWithUtls.tls?.utls?.enabled)
        assertEquals("chrome", outboundWithUtls.tls?.utls?.fingerprint)

        // Test toUri and parse roundtrip
        val testFingerprints = mapOf(
            "chrome" to "chrome",
            "safari" to "safari",
            "firefox" to "firefox",
            "android" to "android",
            "edge" to "",
            "360" to "",
            "qq" to "",
            "random" to "",
            "randomized" to "",
            "" to "",
        )
        for ((fp, expectedParsedFp) in testFingerprints) {
            bean.utlsFingerprint = fp
            val uri = bean.toUri()
            val parsedBean = parseTrustTunnel(uri)
            assertEquals("Testing fingerprint mapping for '$fp'", expectedParsedFp, parsedBean.utlsFingerprint)
            assertEquals(bean.serverAddress, parsedBean.serverAddress)
            assertEquals(bean.serverPort, parsedBean.serverPort)
            assertEquals(bean.username, parsedBean.username)
            assertEquals(bean.password, parsedBean.password)
            assertEquals(bean.sni, parsedBean.sni)
        }

        // Test direct uri with tlsProfile
        val androidUri = bean.apply { utlsFingerprint = "android" }.toUri()
        val parsedAndroid = parseTrustTunnel(androidUri)
        assertEquals("android", parsedAndroid.utlsFingerprint)

        // Test TrustTunnelTlsProfile enum and TrustTunnelLink
        val linkWithCanary = TrustTunnelLink(
            hostname = "vpn.example.com",
            addresses = listOf("1.2.3.4:443"),
            username = "user",
            password = "pass",
            tlsProfile = TrustTunnelTlsProfile.CHROME_CANARY,
        )
        val parsedCanary = TrustTunnelLink.parse(linkWithCanary.build())
        assertEquals(TrustTunnelTlsProfile.CHROME_CANARY, parsedCanary.tlsProfile)
        val beanCanary = parseTrustTunnel(linkWithCanary.build())
        assertEquals("chrome", beanCanary.utlsFingerprint)

        val linkWithSafari = TrustTunnelLink(
            hostname = "vpn.example.com",
            addresses = listOf("1.2.3.4:443"),
            username = "user",
            password = "pass",
            tlsProfile = TrustTunnelTlsProfile.SAFARI,
        )
        val parsedSafari = TrustTunnelLink.parse(linkWithSafari.build())
        assertEquals(TrustTunnelTlsProfile.SAFARI, parsedSafari.tlsProfile)
        assertEquals("safari", parseTrustTunnel(linkWithSafari.build()).utlsFingerprint)

        val linkWithOpenSSL = TrustTunnelLink(
            hostname = "vpn.example.com",
            addresses = listOf("1.2.3.4:443"),
            username = "user",
            password = "pass",
            tlsProfile = TrustTunnelTlsProfile.OPENSSL,
        )
        assertEquals("", parseTrustTunnel(linkWithOpenSSL.build()).utlsFingerprint)

        // Test clone & Kryo roundtrip
        bean.utlsFingerprint = "chrome"
        val cloned = bean.clone()
        assertEquals(bean.name, cloned.name)
        assertEquals(bean.serverAddress, cloned.serverAddress)
        assertEquals(bean.serverPort, cloned.serverPort)
        assertEquals(bean.username, cloned.username)
        assertEquals(bean.password, cloned.password)
        assertEquals(bean.sni, cloned.sni)
        assertEquals(bean.utlsFingerprint, cloned.utlsFingerprint)
        assertEquals(bean, cloned)

        // Test backwards compatibility with Kryo v1 serialized payload
        val v1Output = com.esotericsoftware.kryo.io.ByteBufferOutput(1024)
        v1Output.writeInt(1) // version 1
        v1Output.writeString("1.2.3.4")
        v1Output.writeInt(443)
        v1Output.writeString("ttuser")
        v1Output.writeString("ttpassword")
        v1Output.writeString("tt.example.com")
        v1Output.writeBoolean(true) // quic
        v1Output.writeString("cubic") // quicCongestionControl
        v1Output.writeBoolean(false) // healthCheck
        v1Output.writeBoolean(false) // allowInsecure
        v1Output.writeString("")
        v1Output.writeString("")
        v1Output.writeString("")
        v1Output.writeString("h3")
        // No utlsFingerprint in v1
        v1Output.writeInt(1) // extraVersion
        v1Output.writeString("test-trusttunnel")
        v1Output.writeString("")
        v1Output.writeString("")

        val v1Input = com.esotericsoftware.kryo.io.ByteBufferInput(v1Output.toBytes())
        val restoredV1Bean = TrustTunnelBean()
        restoredV1Bean.deserializeFromBuffer(v1Input)
        assertEquals("test-trusttunnel", restoredV1Bean.name)
        assertEquals("1.2.3.4", restoredV1Bean.serverAddress)
        assertEquals(443, restoredV1Bean.serverPort)
        assertEquals("ttuser", restoredV1Bean.username)
        assertEquals("ttpassword", restoredV1Bean.password)
        assertEquals("", restoredV1Bean.utlsFingerprint)
    }

    @Test
    fun testOpenVPNBuilding() {
        val bean = OpenVPNBean().apply {
            name = "test-openvpn"
            serverAddress = "1.2.3.4"
            serverPort = 1194
            network = "udp"
            username = "vpnuser"
            password = "vpnpassword"
            cipher = "AES-256-GCM"
            auth = "SHA256"
            mtu = 1500
        }
        val endpoint = buildSingBoxEndpointOpenVPNBean(bean)
        assertEquals("openvpn-client", endpoint.type)
        assertEquals("1.2.3.4", endpoint.server)
        assertEquals(1194, endpoint.server_port)
        assertEquals("udp", endpoint.network)
        assertEquals("vpnuser", endpoint.username)
        assertEquals("vpnpassword", endpoint.password)
        assertEquals("AES-256-GCM", endpoint.cipher)
        assertEquals("SHA256", endpoint.auth)
        assertEquals(1500, endpoint.mtu)

        // Test clone & Kryo roundtrip
        val cloned = bean.clone()
        assertEquals("test-openvpn", cloned.name)
        assertEquals("1.2.3.4", cloned.serverAddress)
        assertEquals(1194, cloned.serverPort)
        assertEquals("udp", cloned.network)
        assertEquals("vpnuser", cloned.username)
        assertEquals("vpnpassword", cloned.password)
        assertEquals("AES-256-GCM", cloned.cipher)
        assertEquals("SHA256", cloned.auth)
        assertEquals(1500, cloned.mtu)

        // Test OpenVPN full config parsing
        val ovpnConfig = """
            client
            dev tun
            proto udp
            remote vpn.example.com 1194
            resolv-retry infinite
            nobind
            remote-cert-tls server
            cipher AES-256-GCM
            auth SHA256
            tun-mtu 1420
            redirect-gateway def1
            <ca>
            -----BEGIN CERTIFICATE-----
            MIIB...
            -----END CERTIFICATE-----
            </ca>
            <cert>
            -----BEGIN CERTIFICATE-----
            MIIC...
            -----END CERTIFICATE-----
            </cert>
            <key>
            -----BEGIN RSA PRIVATE KEY-----
            MIIE...
            -----END RSA PRIVATE KEY-----
            </key>
            <auth-user-pass>
            myuser
            mypass
            </auth-user-pass>
        """.trimIndent()

        val parsedBean = parseOpenVPNConfig(ovpnConfig)
        assertEquals("vpn.example.com", parsedBean.serverAddress)
        assertEquals(1194, parsedBean.serverPort)
        assertEquals("udp", parsedBean.network)
        assertEquals("myuser", parsedBean.username)
        assertEquals("mypass", parsedBean.password)
        assertEquals("server", parsedBean.remoteCertificateEKU)
        assertEquals("AES-256-GCM", parsedBean.cipher)
        assertEquals("AES-256-GCM", parsedBean.dataCiphers)
        assertEquals("SHA256", parsedBean.auth)
        assertEquals(1420, parsedBean.mtu)
        assertEquals(true, parsedBean.redirectGateway)
        assertTrue(parsedBean.certificate.contains("BEGIN CERTIFICATE"))
        assertTrue(parsedBean.clientCertificate.contains("BEGIN CERTIFICATE"))
        assertTrue(parsedBean.clientKey.contains("BEGIN RSA PRIVATE KEY"))

        val builtEndpoint = buildSingBoxEndpointOpenVPNBean(parsedBean)
        assertEquals("openvpn-client", builtEndpoint.type)
        assertEquals("vpn.example.com", builtEndpoint.server)
        assertEquals(1194, builtEndpoint.server_port)
        assertEquals("udp", builtEndpoint.network)
        assertEquals("myuser", builtEndpoint.username)
        assertEquals("mypass", builtEndpoint.password)
        assertEquals("AES-256-GCM", builtEndpoint.cipher)
        assertEquals(listOf("AES-256-GCM"), builtEndpoint.data_ciphers)
        assertEquals("SHA256", builtEndpoint.auth)
        assertEquals(1420, builtEndpoint.mtu)
        assertEquals(true, builtEndpoint.redirect_gateway)
        assertNotNull(builtEndpoint.tls)
        assertEquals("server", builtEndpoint.tls.remote_certificate_tls)
        assertNull(builtEndpoint.tls.remote_certificate_eku)
        assertEquals(1, builtEndpoint.tls.certificate.size)
        assertEquals(1, builtEndpoint.tls.client_certificate.size)
        assertEquals(1, builtEndpoint.tls.client_key.size)

        // Test global Formats.parseProxies with OpenVPN config
        val proxies = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(ovpnConfig) }
        assertEquals(1, proxies.size)
        assertTrue(proxies[0] is OpenVPNBean)
        val fromFormat = proxies[0] as OpenVPNBean
        assertEquals("vpn.example.com", fromFormat.serverAddress)
        assertEquals(1194, fromFormat.serverPort)
        assertEquals("myuser", fromFormat.username)

        // Test RawUpdater with file name
        val rawProxies = runBlocking { RawUpdater.parseRaw(ovpnConfig, "my-vpn-node.ovpn") }
        assertNotNull(rawProxies)
        assertEquals(1, rawProxies!!.size)
        assertTrue(rawProxies[0] is OpenVPNBean)
        assertEquals("my-vpn-node", rawProxies[0].name)
        assertEquals("vpn.example.com", rawProxies[0].serverAddress)
    }

    @Test
    fun testOpenConnectBuilding() {
        val bean = OpenConnectBean().apply {
            name = "test-openconnect"
            server = "1.2.3.4:443"
            username = "ocuser"
            password = "ocpassword"
            flavor = "anyconnect"
            userAgent = "AnyConnect-compatible Agent"
        }
        val endpoint = buildSingBoxEndpointOpenConnectBean(bean)
        assertEquals("openconnect", endpoint.type)
        assertEquals("1.2.3.4:443", endpoint.server)
        assertEquals("ocuser", endpoint.username)
        assertEquals("ocpassword", endpoint.password)
        assertEquals("anyconnect", endpoint.flavor)

        // Test clone & Kryo roundtrip
        val cloned = bean.clone()
        assertEquals("test-openconnect", cloned.name)
        assertEquals("1.2.3.4:443", cloned.server)
        assertEquals("ocuser", cloned.username)
        assertEquals("ocpassword", cloned.password)
        assertEquals("anyconnect", cloned.flavor)

        // Test OpenConnect URI roundtrip
        val uri = bean.toUri()
        val reParsed = parseOpenConnect(uri)
        assertEquals("1.2.3.4:443", reParsed.server)
        assertEquals("1.2.3.4", reParsed.serverAddress)
        assertEquals(443, reParsed.serverPort)
        assertEquals("ocuser", reParsed.username)
        assertEquals("ocpassword", reParsed.password)
        assertEquals("test-openconnect", reParsed.name)

        // Test global Formats.parseProxies with anyconnect URI
        val uriProxies = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(uri) }
        assertEquals(1, uriProxies.size)
        assertTrue(uriProxies[0] is OpenConnectBean)
        val fromUri = uriProxies[0] as OpenConnectBean
        assertEquals("1.2.3.4:443", fromUri.server)
        assertEquals("ocuser", fromUri.username)

        // Test OpenConnect config file parsing
        val ocConfig = """
            server = vpn.company.com:443
            protocol = anyconnect
            user = john_doe
            password = secretpass
            authgroup = EmployeeVPN
            cafile = /etc/ssl/certs/company-ca.pem
            allow-insecure-crypto
        """.trimIndent()

        val parsedFromConfig = parseOpenConnectConfig(ocConfig)
        assertEquals("vpn.company.com:443", parsedFromConfig.server)
        assertEquals("vpn.company.com", parsedFromConfig.serverAddress)
        assertEquals(443, parsedFromConfig.serverPort)
        assertEquals("anyconnect", parsedFromConfig.flavor)
        assertEquals("john_doe", parsedFromConfig.username)
        assertEquals("secretpass", parsedFromConfig.password)
        assertEquals("EmployeeVPN", parsedFromConfig.authGroup)
        assertEquals("/etc/ssl/certs/company-ca.pem", parsedFromConfig.certificateAuthority)
        assertEquals(true, parsedFromConfig.allowInsecureCrypto)

        val builtFromConfig = buildSingBoxEndpointOpenConnectBean(parsedFromConfig)
        assertEquals("openconnect", builtFromConfig.type)
        assertEquals("vpn.company.com:443", builtFromConfig.server)
        assertEquals("anyconnect", builtFromConfig.flavor)
        assertEquals("john_doe", builtFromConfig.username)
        assertEquals("secretpass", builtFromConfig.password)
        assertEquals("EmployeeVPN", builtFromConfig.auth_group)
        assertEquals(true, builtFromConfig.allow_insecure_crypto)
        assertNotNull(builtFromConfig.tls)
        assertEquals(listOf("/etc/ssl/certs/company-ca.pem"), builtFromConfig.tls.certificate_authority)

        // Test global Formats.parseProxies with OpenConnect config text
        val confProxies = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(ocConfig) }
        assertEquals(1, confProxies.size)
        assertTrue(confProxies[0] is OpenConnectBean)
        val fromConf = confProxies[0] as OpenConnectBean
        assertEquals("vpn.company.com:443", fromConf.server)
        assertEquals("john_doe", fromConf.username)

        // Test RawUpdater with config file
        val rawProxies = runBlocking { RawUpdater.parseRaw(ocConfig, "company-vpn.conf") }
        assertNotNull(rawProxies)
        assertEquals(1, rawProxies!!.size)
        assertTrue(rawProxies[0] is OpenConnectBean)
        val ocBean = rawProxies[0] as OpenConnectBean
        assertEquals("company-vpn", ocBean.name)
        assertEquals("vpn.company.com:443", ocBean.server)
        assertEquals("vpn.company.com", ocBean.serverAddress)
    }

    @Test
    fun testTailcatAndTailscaleBuilding() {
        val tailcatBean = TailcatBean().apply {
            name = "test-tailcat"
            privateKey = "privkey123"
            serverPublicKey = "pubkey456"
            serverDiscoKey = "discokey789"
            preSharedKey = "psk000"
            derpRegion = 1
        }
        val tailcatOutbound = buildSingBoxOutboundTailcatBean(tailcatBean)
        assertEquals("tailcat", tailcatOutbound.type)
        assertEquals("privkey123", tailcatOutbound.private_key)
        assertEquals("pubkey456", tailcatOutbound.server_public_key)
        assertEquals("discokey789", tailcatOutbound.server_disco_key)
        assertEquals("psk000", tailcatOutbound.pre_shared_key)
        assertEquals(1, tailcatOutbound.derp_region)

        val tailscaleBean = TailscaleBean().apply {
            name = "test-tailscale"
            authKey = "tskey-auth-12345"
            controlURL = "https://controlplane.tailscale.com"
            hostname = "neko-client"
            stateDirectory = "/data/data/tailscale"
        }
        val tailscaleEndpoint = buildSingBoxEndpointTailscaleBean(tailscaleBean, listOf("198.18.0.0/15"))
        assertEquals("tailscale", tailscaleEndpoint.type)
        assertEquals("/data/data/tailscale", tailscaleEndpoint.state_directory)
        assertEquals("tskey-auth-12345", tailscaleEndpoint.auth_key)
        assertEquals("https://controlplane.tailscale.com", tailscaleEndpoint.control_url)
        assertEquals("neko-client", tailscaleEndpoint.hostname)
    }

    @Test
    fun testTailscaleUriRoundtripAndParsing() {
        val original = TailscaleBean().apply {
            name = "MyTailscaleNode"
            authKey = "tskey-auth-abcdef123456"
            controlURL = "https://headscale.example.com:443"
            hostname = "client-phone"
            exitNode = "exit-node-tokyo"
            ephemeral = true
            acceptRoutes = true
            exitNodeAllowLANAccess = true
            advertiseRoutes = "10.0.0.0/24\n192.168.1.0/24"
            advertiseExitNode = true
            advertiseTags = "tag:server\ntag:prod"
            listenPort = 41641
            sshServer = true
            advertiseFakeDNSRoutes = true
            stateDirectory = "/var/lib/tailscale"
        }

        // Test NPE safety with null fields in Kryo clone
        val nullBean = TailscaleBean()
        val clonedNull = nullBean.clone()
        assertNotNull(clonedNull)

        // Test Kryo serialization roundtrip
        val cloned = original.clone()
        assertEquals(original.authKey, cloned.authKey)
        assertEquals(original.controlURL, cloned.controlURL)
        assertEquals(original.hostname, cloned.hostname)
        assertEquals(original.exitNode, cloned.exitNode)
        assertEquals(original.ephemeral, cloned.ephemeral)
        assertEquals(original.acceptRoutes, cloned.acceptRoutes)
        assertEquals(original.exitNodeAllowLANAccess, cloned.exitNodeAllowLANAccess)
        assertEquals(original.advertiseRoutes, cloned.advertiseRoutes)
        assertEquals(original.advertiseExitNode, cloned.advertiseExitNode)
        assertEquals(original.advertiseTags, cloned.advertiseTags)
        assertEquals(original.listenPort, cloned.listenPort)
        assertEquals(original.sshServer, cloned.sshServer)
        assertEquals(original.advertiseFakeDNSRoutes, cloned.advertiseFakeDNSRoutes)

        // Test toUri and parseTailscale
        val uri = original.toUri()
        assertTrue(uri.startsWith("tailscale://"))
        val parsed = parseTailscale(uri)
        assertEquals(original.authKey, parsed.authKey)
        assertEquals(original.controlURL, parsed.controlURL)
        assertEquals(original.hostname, parsed.hostname)
        assertEquals(original.exitNode, parsed.exitNode)
        assertEquals(original.ephemeral, parsed.ephemeral)
        assertEquals(original.acceptRoutes, parsed.acceptRoutes)
        assertEquals(original.exitNodeAllowLANAccess, parsed.exitNodeAllowLANAccess)
        assertEquals(original.advertiseRoutes, parsed.advertiseRoutes)
        assertEquals(original.advertiseExitNode, parsed.advertiseExitNode)
        assertEquals(original.advertiseTags, parsed.advertiseTags)
        assertEquals(original.listenPort, parsed.listenPort)
        assertEquals(original.sshServer, parsed.sshServer)
        assertEquals(original.name, parsed.name)

        // Test Formats.parseProxies
        val parsedList = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(uri) }
        assertEquals(1, parsedList.size)
        assertTrue(parsedList[0] is TailscaleBean)
        val fromSub = parsedList[0] as TailscaleBean
        assertEquals(original.authKey, fromSub.authKey)
        assertEquals(original.hostname, fromSub.hostname)

        // Verify sing-box JSON tailscale endpoint is intentionally skipped (matches husi)
        val tsSingBoxJson = """
            {
              "endpoints": [
                {
                  "type": "tailscale",
                  "tag": "ts-ep",
                  "auth_key": "tskey-auth-xyz"
                }
              ]
            }
        """.trimIndent()
        val skipped = runBlocking { RawUpdater.parseRaw(tsSingBoxJson) }
        assertTrue(skipped.isNullOrEmpty())

        // Test ProxyEntity integration
        val entity = ProxyEntity().apply { putBean(original) }
        assertEquals(ProxyEntity.TYPE_TAILSCALE, entity.type)
        assertTrue(entity.haveStandardLink())
        assertEquals(uri, entity.toStdLink())
    }

    @Test
    fun testTailcatUriRoundtripAndParsing() {
        val original = TailcatBean().apply {
            name = "MyTailcatNode"
            privateKey = "privKeyB64=="
            serverPublicKey = "srvPubB64=="
            serverDiscoKey = "srvDiscoB64=="
            preSharedKey = "pskB64=="
            derpMapURL = "https://derp.example.com/map"
            derpRegion = 2
            derpServers = "derp1.example.com\nderp2.example.com"
        }

        // Test NPE safety with null fields in Kryo clone
        val nullBean = TailcatBean()
        val clonedNull = nullBean.clone()
        assertNotNull(clonedNull)

        // Test Kryo serialization roundtrip
        val cloned = original.clone()
        assertEquals(original.privateKey, cloned.privateKey)
        assertEquals(original.serverPublicKey, cloned.serverPublicKey)
        assertEquals(original.serverDiscoKey, cloned.serverDiscoKey)
        assertEquals(original.preSharedKey, cloned.preSharedKey)
        assertEquals(original.derpMapURL, cloned.derpMapURL)
        assertEquals(original.derpRegion, cloned.derpRegion)
        assertEquals(original.derpServers, cloned.derpServers)

        // Test toUri and parseTailcat
        val uri = original.toUri()
        assertTrue(uri.startsWith("tailcat://"))
        val parsed = parseTailcat(uri)
        assertEquals(original.privateKey, parsed.privateKey)
        assertEquals(original.serverPublicKey, parsed.serverPublicKey)
        assertEquals(original.serverDiscoKey, parsed.serverDiscoKey)
        assertEquals(original.preSharedKey, parsed.preSharedKey)
        assertEquals(original.derpMapURL, parsed.derpMapURL)
        assertEquals(original.derpRegion, parsed.derpRegion)
        assertEquals(original.derpServers, parsed.derpServers)
        assertEquals(original.name, parsed.name)

        // Test Formats.parseProxies
        val parsedList = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(uri) }
        assertEquals(1, parsedList.size)
        assertTrue(parsedList[0] is TailcatBean)
        val fromSub = parsedList[0] as TailcatBean
        assertEquals(original.serverPublicKey, fromSub.serverPublicKey)
        assertEquals(original.serverDiscoKey, fromSub.serverDiscoKey)

        // Test parseTailcatOutbound from Map (supports both new server/server_port and legacy host/derp_port)
        val map = mapOf<String, Any?>(
            "tag" to "tailcat-p2p",
            "private_key" to "pk123",
            "server_public_key" to "spk456",
            "server_disco_key" to "sdk789",
            "pre_shared_key" to "psk101",
            "derp_region" to 3,
            "derp_servers" to listOf("derp.a.com", mapOf("server" to "derp.custom.com", "server_port" to 8443))
        )
        val fromMap = parseTailcatOutbound(map)
        assertEquals("tailcat-p2p", fromMap.name)
        assertEquals("pk123", fromMap.privateKey)
        assertEquals("spk456", fromMap.serverPublicKey)
        assertEquals("sdk789", fromMap.serverDiscoKey)
        assertEquals("psk101", fromMap.preSharedKey)
        assertEquals(3, fromMap.derpRegion)
        assertEquals("derp.a.com\nderp.custom.com:8443", fromMap.derpServers)

        // Test custom DERP server server & server_port extraction in outbound builder
        val outboundWithPort = buildSingBoxOutboundTailcatBean(fromMap)
        assertEquals(2, outboundWithPort.derp_servers?.size)
        assertEquals("derp.a.com", outboundWithPort.derp_servers?.get(0)?.server)
        assertNull(outboundWithPort.derp_servers?.get(0)?.server_port)
        assertEquals("derp.custom.com", outboundWithPort.derp_servers?.get(1)?.server)
        assertEquals(8443, outboundWithPort.derp_servers?.get(1)?.server_port)

        // Test ProxyEntity integration
        val entity = ProxyEntity().apply { putBean(original) }
        assertEquals(ProxyEntity.TYPE_TAILCAT, entity.type)
        assertTrue(entity.haveStandardLink())
        assertEquals(uri, entity.toStdLink())
    }

    @Test
    fun testNetBirdParsingBuildingAndRoundTrip() {
        val original = NetBirdBean().apply {
            name = "corp-netbird"
            setupKey = "A1B2C3D4-SETUP-KEY"
            managementURL = "https://netbird.example.com:33073"
            hostname = "android-phone"
            stateDirectory = "/data/data/netbird"
            preSharedKey = "psk-secret"
            postQuantum = "preferred"
            extraDNSLabels = "corp\ninternal"
            exitNode = "exit-sg"
            listenPort = 51820
            mtu = 1280
            udpTimeout = "5m"
            acceptDefaultResolvers = true
            acceptSearchDomain = true
        }
        val endpoint = buildSingBoxEndpointNetBirdBean(original)
        assertEquals("netbird", endpoint.type)
        assertEquals("/data/data/netbird", endpoint.state_directory)
        assertEquals("https://netbird.example.com:33073", endpoint.management_url)
        assertEquals("A1B2C3D4-SETUP-KEY", endpoint.setup_key)
        assertEquals("android-phone", endpoint.hostname)
        assertEquals(listOf("corp", "internal"), endpoint.extra_dns_labels)
        assertEquals("psk-secret", endpoint.pre_shared_key)
        assertEquals("preferred", endpoint.post_quantum)
        assertEquals(51820, endpoint.listen_port)
        assertEquals("exit-sg", endpoint.exit_node)
        assertEquals(1280, endpoint.mtu)
        assertEquals("5m", endpoint.udp_timeout)

        val cloned = original.clone()
        assertEquals(original.setupKey, cloned.setupKey)
        assertEquals(original.managementURL, cloned.managementURL)
        assertEquals(original.postQuantum, cloned.postQuantum)
        assertEquals(original.acceptDefaultResolvers, cloned.acceptDefaultResolvers)
        assertEquals(original.acceptSearchDomain, cloned.acceptSearchDomain)

        val uri = original.toUri()
        assertTrue(uri.startsWith("netbird://"))
        val reParsed = parseNetBird(uri)
        assertEquals(original.setupKey, reParsed.setupKey)
        assertEquals(original.managementURL, reParsed.managementURL)
        assertEquals(original.hostname, reParsed.hostname)
        assertEquals(original.postQuantum, reParsed.postQuantum)
        assertEquals(original.exitNode, reParsed.exitNode)
        assertEquals(original.listenPort, reParsed.listenPort)
        assertEquals(original.mtu, reParsed.mtu)
        assertEquals(original.acceptDefaultResolvers, reParsed.acceptDefaultResolvers)
        assertEquals(original.acceptSearchDomain, reParsed.acceptSearchDomain)
        assertEquals(original.name, reParsed.name)

        val fromMap = parseNetBirdEndpoint(
            mapOf(
                "type" to "netbird",
                "tag" to "nb-json",
                "management_url" to "https://api.netbird.io",
                "setup_key" to "sk-123",
                "hostname" to "phone",
                "post_quantum" to "required",
                "extra_dns_labels" to listOf("lab"),
                "listen_port" to 51821,
                "mtu" to 1320,
            )
        )
        assertEquals("nb-json", fromMap.name)
        assertEquals("sk-123", fromMap.setupKey)
        assertEquals("required", fromMap.postQuantum)
        assertEquals("lab", fromMap.extraDNSLabels)
        assertEquals(51821, fromMap.listenPort)
        assertEquals(1320, fromMap.mtu)

        val entity = ProxyEntity().apply { putBean(original) }
        assertEquals(ProxyEntity.TYPE_NETBIRD, entity.type)
        assertEquals("NetBird", entity.displayType())
        assertEquals("NetBird/PQ", entity.displayDetailedType())
        assertTrue(entity.haveStandardLink())
        assertEquals(uri, entity.toStdLink())
    }

    @Test
    fun testTorBuilding() {
        val bean = TorBean().apply {
            name = "test-tor"
            executablePath = "/system/bin/tor"
            dataDirectory = "/data/data/io.nekohasekai.sagernet/tor"
            extraArgs = "--quiet"
            torrc = "ClientOnly 1\nSafeLogging 1"
        }
        val outbound = buildSingBoxOutboundTorBean(bean)
        assertEquals("tor", outbound.type)
        assertEquals("/system/bin/tor", outbound.executable_path)
        assertEquals("/data/data/io.nekohasekai.sagernet/tor", outbound.data_directory)
        assertEquals(listOf("--quiet"), outbound.extra_args)
        assertNotNull(outbound.torrc)
        assertEquals("1", outbound.torrc?.get("ClientOnly"))
        assertEquals("1", outbound.torrc?.get("SafeLogging"))
    }

    @Test
    fun testTorUriRoundtripAndParsing() {
        val original = TorBean().apply {
            name = "MyTorNode"
            executablePath = "/opt/homebrew/bin/tor"
            dataDirectory = "/tmp/tor_data"
            extraArgs = "--quiet\n--hush"
            torrc = "ClientOnly 1\nSafeLogging 1"
        }

        // Test NPE safety with null fields in Kryo clone
        val nullBean = TorBean()
        val clonedNull = nullBean.clone()
        assertNotNull(clonedNull)

        // Test Kryo serialization roundtrip
        val cloned = original.clone()
        assertEquals(original.executablePath, cloned.executablePath)
        assertEquals(original.dataDirectory, cloned.dataDirectory)
        assertEquals(original.extraArgs, cloned.extraArgs)
        assertEquals(original.torrc, cloned.torrc)

        // Test toUri and parseTor
        val uri = original.toUri()
        assertTrue(uri.startsWith("tor://"))
        val parsed = parseTor(uri)
        assertEquals(original.executablePath, parsed.executablePath)
        assertEquals(original.dataDirectory, parsed.dataDirectory)
        assertEquals(original.extraArgs, parsed.extraArgs)
        assertEquals(original.torrc, parsed.torrc)
        assertEquals(original.name, parsed.name)

        // Test Formats.parseProxies
        val parsedList = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(uri) }
        assertEquals(1, parsedList.size)
        assertTrue(parsedList[0] is TorBean)
        val fromSub = parsedList[0] as TorBean
        assertEquals(original.executablePath, fromSub.executablePath)
        assertEquals(original.dataDirectory, fromSub.dataDirectory)

        // Test parseTorOutbound from Map
        val map = mapOf<String, Any?>(
            "tag" to "tor-outbound",
            "executable_path" to "/system/bin/tor",
            "data_directory" to "/data/tor",
            "extra_args" to listOf("--quiet", "--log", "notice"),
            "torrc" to mapOf("AvoidDiskWrites" to "1", "CircuitBuildTimeout" to "30")
        )
        val fromMap = parseTorOutbound(map)
        assertEquals("tor-outbound", fromMap.name)
        assertEquals("/system/bin/tor", fromMap.executablePath)
        assertEquals("/data/tor", fromMap.dataDirectory)
        assertEquals("--quiet\n--log\nnotice", fromMap.extraArgs)
        assertTrue(fromMap.torrc.contains("AvoidDiskWrites 1"))

        // Test ProxyEntity integration
        val entity = ProxyEntity().apply { putBean(original) }
        assertEquals(ProxyEntity.TYPE_TOR, entity.type)
        assertTrue(entity.haveStandardLink())
        assertEquals(uri, entity.toStdLink())
    }

    @Test
    fun testMieruBuilding() {
        val bean = MieruBean().apply {
            name = "test-mieru"
            serverAddress = "1.2.3.4"
            serverPort = 12345
            username = "mieruuser"
            password = "mierupassword"
            protocol = "TCP"
            trafficPattern = "UNKNOWN"
        }
        val outbound = buildSingBoxOutboundMieruBean(bean)
        assertEquals("mieru", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(12345, outbound.server_port)
        assertEquals("mieruuser", outbound.username)
        assertEquals("mierupassword", outbound.password)
        assertEquals("TCP", outbound.transport)
    }

    @Test
    fun testShadowsocksRBuilding() {
        val bean = ShadowsocksRBean().apply {
            name = "test-ssr"
            serverAddress = "1.2.3.4"
            serverPort = 8388
            method = "aes-128-cfb"
            password = "ssrpassword"
            protocol = "auth_aes128_md5"
            protocolParam = "123"
            obfs = "http_simple"
            obfsParam = "cloudflare.com"
        }
        val outbound = buildSingBoxOutboundShadowsocksRBean(bean)
        assertEquals("shadowsocksr", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(8388, outbound.server_port)
        assertEquals("aes-128-cfb", outbound.method)
        assertEquals("ssrpassword", outbound.password)
        assertEquals("auth_aes128_md5", outbound.protocol)
        assertEquals("123", outbound.protocol_param)
        assertEquals("http_simple", outbound.obfs)
        assertEquals("cloudflare.com", outbound.obfs_param)

        // Test toUri round-trip
        val uri = bean.toUri()
        assertTrue(uri.startsWith("ssr://"))
        val reBean = parseShadowsocksR(uri)
        assertEquals(bean.name, reBean.name)
        assertEquals(bean.serverAddress, reBean.serverAddress)
        assertEquals(bean.serverPort, reBean.serverPort)
        assertEquals(bean.method, reBean.method)
        assertEquals(bean.password, reBean.password)
        assertEquals(bean.protocol, reBean.protocol)
        assertEquals(bean.protocolParam, reBean.protocolParam)
        assertEquals(bean.obfs, reBean.obfs)
        assertEquals(bean.obfsParam, reBean.obfsParam)

        // Test Clash YAML parsing of SSR
        val clashYaml = """
            proxies:
              - name: "Clash-SSR"
                type: ssr
                server: 5.6.7.8
                port: 18388
                cipher: aes-128-cfb
                password: "clashssrpassword"
                protocol: auth_aes128_md5
                protocol-param: "456"
                obfs: http_simple
                obfs-param: "apple.com"
        """.trimIndent()
        val clashProxies = runBlocking { RawUpdater.parseRaw(clashYaml) }
        assertNotNull(clashProxies)
        assertEquals(1, clashProxies!!.size)
        val clashBean = clashProxies[0] as ShadowsocksRBean
        assertEquals("Clash-SSR", clashBean.name)
        assertEquals("5.6.7.8", clashBean.serverAddress)
        assertEquals(18388, clashBean.serverPort)
        assertEquals("aes-128-cfb", clashBean.method)
        assertEquals("clashssrpassword", clashBean.password)
        assertEquals("auth_aes128_md5", clashBean.protocol)
        assertEquals("456", clashBean.protocolParam)
        assertEquals("http_simple", clashBean.obfs)
        assertEquals("apple.com", clashBean.obfsParam)

        val clashOutbound = buildSingBoxOutboundShadowsocksRBean(clashBean)
        assertEquals("shadowsocksr", clashOutbound.type)
        assertEquals("5.6.7.8", clashOutbound.server)
        assertEquals(18388, clashOutbound.server_port)

        // Test Formats.parseProxies with ssr://
        val proxiesFromUri = runBlocking { io.nekohasekai.sagernet.ktx.parseProxies(uri) }
        assertEquals(1, proxiesFromUri.size)
        val formatBean = proxiesFromUri[0] as ShadowsocksRBean
        assertEquals(bean.serverAddress, formatBean.serverAddress)
        assertEquals(bean.serverPort, formatBean.serverPort)
        assertEquals(bean.password, formatBean.password)

        // Test Outbound_ShadowsocksROptions asMap()
        val outboundMap = outbound.asMap()
        assertEquals("shadowsocksr", outboundMap["type"])
        assertEquals("1.2.3.4", outboundMap["server"])
        assertEquals(8388L, (outboundMap["server_port"] as Number).toLong())
        assertEquals("aes-128-cfb", outboundMap["method"])
        assertEquals("ssrpassword", outboundMap["password"])
        assertEquals("auth_aes128_md5", outboundMap["protocol"])
        assertEquals("123", outboundMap["protocol_param"])
        assertEquals("http_simple", outboundMap["obfs"])
        assertEquals("cloudflare.com", outboundMap["obfs_param"])

        // Test MyOptions with SSR outbound
        val fullConfig = SingBoxOptions.MyOptions().apply {
            outbounds = arrayListOf(outbound)
        }
        val fullMap = fullConfig.asMap()
        val fullOutbounds = fullMap["outbounds"] as List<*>
        assertEquals(1, fullOutbounds.size)
        val firstOutbound = fullOutbounds[0] as Map<*, *>
        assertEquals("shadowsocksr", firstOutbound["type"])
        assertEquals("1.2.3.4", firstOutbound["server"])
    }

    @Test
    fun testVLESSKCPAndEncryptionBuilding() {
        val bean = VMessBean().apply {
            alterId = -1
            name = "test-vless-kcp-enc"
            serverAddress = "1.2.3.4"
            serverPort = 443
            uuid = "a5d09f63-0797-4b77-a859-96843440be54"
            type = "kcp"
            headerType = "wechat-video"
            mKcpSeed = "kcpseed123"
            kcpMtu = 1350
            kcpTti = 50
            vlessEncryption = "mlkem768x25519plus.native.1rtt.dGVzdA"
        }
        val outbound = buildSingBoxOutboundStandardV2RayBean(bean) as SingBoxOptions.Outbound_VLESSOptions
        assertEquals("vless", outbound.type)
        assertEquals("1.2.3.4", outbound.server)
        assertEquals(443, outbound.server_port)
        assertEquals("a5d09f63-0797-4b77-a859-96843440be54", outbound.uuid)
        assertEquals("mlkem768x25519plus.native.1rtt.dGVzdA", outbound.encryption)
        assertNotNull(outbound.transport)
        assertEquals("kcp", outbound.transport?.type)
        val kcp = outbound.transport as SingBoxOptions.V2RayTransportOptions_KCPOptions
        assertEquals("wechat-video", kcp.header_type)
        assertEquals("kcpseed123", kcp.seed)
        assertEquals(1350, kcp.mtu)
        assertEquals(50, kcp.tti)
    }

    @Test
    fun testActivityClassPresence() {
        val expectedActivities = listOf(
            "io.nekohasekai.sagernet.ui.profile.JuicitySettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.TrustTunnelSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.WireGuardSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.HysteriaSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.OpenVPNSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.OpenConnectSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.IKEv2SettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.SSTPSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.TailcatSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.TailscaleSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.TorSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.MieruSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.ShadowsocksRSettingsActivity",
            "io.nekohasekai.sagernet.ui.profile.ShadowQUICSettingsActivity"
        )
        for (className in expectedActivities) {
            val clazz = Class.forName(className)
            assertNotNull("Class $className should be loadable", clazz)
            assertTrue(
                "Class $className should inherit from ProfileSettingsActivity",
                io.nekohasekai.sagernet.ui.profile.ProfileSettingsActivity::class.java.isAssignableFrom(clazz)
            )
        }
    }

    @Test
    fun testShadowQUICSerializationNullSafetyAndAliases() {
        val emptyBean = ShadowQUICBean()
        assertEquals("127.0.0.1:443", emptyBean.displayAddress())
        val cloned = emptyBean.clone()
        assertNotNull(cloned)
        assertFalse(cloned.canTCPing())

        // Test alternative prefix & param aliases
        val aliasLink = "shadowquic://sq-user:sq-pass@9.9.9.9:1443?server_name=camouflage.example.com&udp_over_stream=1&zero_rtt_handshake=1&sunnyquic=1#alias-node"
        val parsed = parseShadowQUIC(aliasLink)
        assertEquals("9.9.9.9", parsed.serverAddress)
        assertEquals(1443, parsed.serverPort)
        assertEquals("sq-user", parsed.username)
        assertEquals("sq-pass", parsed.password)
        assertEquals("camouflage.example.com", parsed.sni)
        assertEquals(true, parsed.udpOverStream)
        assertEquals(true, parsed.zeroRttHandshake)
        assertEquals(true, parsed.sunnyQuic)
        assertEquals("alias-node", parsed.name)

        val uri = parsed.toUri()
        assertTrue(uri.startsWith("sq://"))
        assertTrue(uri.contains("udp_mode=stream"))
        assertTrue(uri.contains("zero_rtt=true"))
        assertTrue(uri.contains("sunny_quic=true"))
    }

    @Test
    fun testSingBoxOptionsAsMap() {
        val cfg = SingBoxOptions.MyOptions()
        val vless = SingBoxOptions.Outbound_VLESSOptions().apply {
            type = "vless"
            server = "1.2.3.4"
            server_port = 443
            uuid = "test-uuid"
            _hack_config_map["tag"] = "vless-out"
            _hack_config_map["packet_encoding"] = "xudp"
            _hack_custom_config = "{\"custom_key\": \"custom_value\"}"
        }
        val customOpt = SingBoxOptions.CustomSingBoxOption("{\"type\":\"custom-type\",\"param\":123}").apply {
            _hack_config_map["injected"] = "yes"
        }
        cfg.outbounds = arrayListOf(vless, customOpt)
        cfg._hack_config_map["log"] = mapOf("level" to "debug")
        cfg._hack_custom_config = "{\"experimental\": {\"clash_api\": {\"external_controller\": \"127.0.0.1:9090\"}}}"

        val map = cfg.asMap()
        assertNotNull(map)

        // Verify root hacks
        val logMap = map["log"] as? Map<*, *>
        assertNotNull(logMap)
        assertEquals("debug", logMap!!["level"])

        val expMap = map["experimental"] as? Map<*, *>
        assertNotNull(expMap)
        val clashMap = expMap!!["clash_api"] as? Map<*, *>
        assertNotNull(clashMap)
        assertEquals("127.0.0.1:9090", clashMap!!["external_controller"])

        // Verify outbounds
        val outbounds = map["outbounds"] as? List<*>
        assertNotNull(outbounds)
        assertEquals(2, outbounds!!.size)

        val ob0 = outbounds[0] as? Map<*, *>
        assertNotNull(ob0)
        assertEquals("vless", ob0!!["type"])
        assertEquals("1.2.3.4", ob0["server"])
        assertEquals(443L, (ob0["server_port"] as? Number)?.toLong())
        assertEquals("test-uuid", ob0["uuid"])
        assertEquals("vless-out", ob0["tag"])
        assertEquals("xudp", ob0["packet_encoding"])
        assertEquals("custom_value", ob0["custom_key"])

        val ob1 = outbounds[1] as? Map<*, *>
        assertNotNull(ob1)
        assertEquals("custom-type", ob1!!["type"])
        assertEquals(123L, (ob1["param"] as? Number)?.toLong())
        assertEquals("yes", ob1["injected"])
    }

    @Test
    fun testProxySetBeanSerializationAndDefaults() {
        val bean = ProxySetBean().apply {
            name = "MyProxySet"
            management = ProxySetBean.MANAGEMENT_URLTEST
            type = ProxySetBean.TYPE_LIST
            proxies = arrayListOf(101L, 102L, 103L)
            interruptExistConnections = true
            testURL = "https://www.google.com/generate_204"
            testInterval = "5m"
            testIdleTimeout = "10m"
            testTolerance = 100
        }

        // Display type
        assertEquals("URLTest", bean.displayType())
        assertEquals("MyProxySet", bean.displayName())

        // Default values
        val defaultBean = ProxySetBean().apply { initializeDefaultValues() }
        assertEquals(ProxySetBean.MANAGEMENT_SELECTOR, defaultBean.management)
        assertEquals(ProxySetBean.TYPE_LIST, defaultBean.type)
        assertEquals(false, defaultBean.interruptExistConnections)
        assertEquals(50, defaultBean.testTolerance)
        assertTrue(defaultBean.displayName().startsWith("Selector "))

        // Clone
        val cloned = bean.clone()
        assertEquals(bean.name, cloned.name)
        assertEquals(bean.management, cloned.management)
        assertEquals(bean.type, cloned.type)
        assertEquals(bean.proxies, cloned.proxies)
        assertEquals(bean.interruptExistConnections, cloned.interruptExistConnections)
        assertEquals(bean.testURL, cloned.testURL)
        assertEquals(bean.testInterval, cloned.testInterval)
        assertEquals(bean.testIdleTimeout, cloned.testIdleTimeout)
        assertEquals(bean.testTolerance, cloned.testTolerance)

        // Kryo serialization roundtrip for TYPE_LIST
        val bytesList = KryoConverters.serialize(bean)
        val deserializedList = KryoConverters.proxySetDeserialize(bytesList)
        assertEquals(bean.name, deserializedList.name)
        assertEquals(bean.management, deserializedList.management)
        assertEquals(bean.type, deserializedList.type)
        assertEquals(bean.proxies, deserializedList.proxies)
        assertEquals(bean.interruptExistConnections, deserializedList.interruptExistConnections)
        assertEquals(bean.testURL, deserializedList.testURL)
        assertEquals(bean.testInterval, deserializedList.testInterval)
        assertEquals(bean.testIdleTimeout, deserializedList.testIdleTimeout)
        assertEquals(bean.testTolerance, deserializedList.testTolerance)

        // Kryo serialization roundtrip for TYPE_GROUP
        val groupBean = ProxySetBean().apply {
            name = "GroupProxySet"
            management = ProxySetBean.MANAGEMENT_BALANCER
            type = ProxySetBean.TYPE_GROUP
            groupId = 55L
            groupFilterNotRegex = ".*(expire|traffic).*"
        }
        assertEquals("Balancer", groupBean.displayType())
        val bytesGroup = KryoConverters.serialize(groupBean)
        val deserializedGroup = KryoConverters.proxySetDeserialize(bytesGroup)
        assertEquals(ProxySetBean.MANAGEMENT_BALANCER, deserializedGroup.management)
        assertEquals(ProxySetBean.TYPE_GROUP, deserializedGroup.type)
        assertEquals(55L, deserializedGroup.groupId)
        assertEquals(".*(expire|traffic).*", deserializedGroup.groupFilterNotRegex)
    }

    @Test
    fun testProxySetBeanOutboundBuilding() {
        val memberOutbounds = listOf("node-hk-1", "node-jp-2", "node-us-3")

        // 1. Selector
        val selectorBean = ProxySetBean().apply {
            management = ProxySetBean.MANAGEMENT_SELECTOR
            interruptExistConnections = true
        }
        val selectorOutbound = buildSingBoxOutboundProxySetBean(selectorBean, memberOutbounds)
        assertTrue(selectorOutbound is SingBoxOptions.Outbound_SelectorOptions)
        val sel = selectorOutbound as SingBoxOptions.Outbound_SelectorOptions
        assertEquals("selector", sel.type)
        assertEquals(memberOutbounds, sel.outbounds)
        assertEquals(true, sel.interrupt_exist_connections)

        // 2. URLTest
        val urlTestBean = ProxySetBean().apply {
            management = ProxySetBean.MANAGEMENT_URLTEST
            testURL = "https://cp.cloudflare.com/generate_204"
            testInterval = "2m"
            testIdleTimeout = "4m"
            testTolerance = 80
            interruptExistConnections = true
        }
        val urlTestOutbound = buildSingBoxOutboundProxySetBean(urlTestBean, memberOutbounds)
        assertTrue(urlTestOutbound is SingBoxOptions.Outbound_URLTestOptions)
        val ut = urlTestOutbound as SingBoxOptions.Outbound_URLTestOptions
        assertEquals("urltest", ut.type)
        assertEquals(memberOutbounds, ut.outbounds)
        assertEquals("https://cp.cloudflare.com/generate_204", ut.url)
        assertEquals("2m", ut._hack_config_map["interval"])
        assertEquals("4m", ut._hack_config_map["idle_timeout"])
        assertEquals(80, ut.tolerance)
        assertEquals(true, ut.interrupt_exist_connections)

        // 3. Balancer
        val balancerBean = ProxySetBean().apply {
            management = ProxySetBean.MANAGEMENT_BALANCER
        }
        val balancerOutbound = buildSingBoxOutboundProxySetBean(balancerBean, memberOutbounds)
        assertTrue(balancerOutbound is SingBoxOptions.Outbound_BalancerOptions)
        val bal = balancerOutbound as SingBoxOptions.Outbound_BalancerOptions
        assertEquals("balancer", bal.type)
        assertEquals(memberOutbounds, bal.outbounds)
    }

    @Test
    fun testProxySetEntityIntegration() {
        val bean = ProxySetBean().apply {
            name = "Test Selector Set"
            management = ProxySetBean.MANAGEMENT_SELECTOR
            type = ProxySetBean.TYPE_LIST
            proxies = arrayListOf(1L, 2L)
        }

        val entity = ProxyEntity().apply {
            putBean(bean)
        }

        assertEquals(ProxyEntity.TYPE_PROXY_SET, entity.type)
        assertEquals("Selector", entity.displayType())
        assertFalse(entity.haveLink())
        assertFalse(entity.haveStandardLink())

        val retrievedBean = entity.requireBean()
        assertTrue(retrievedBean is ProxySetBean)
        assertEquals(ProxySetBean.MANAGEMENT_SELECTOR, (retrievedBean as ProxySetBean).management)
        assertEquals(arrayListOf(1L, 2L), retrievedBean.proxies)

        // Update management type to Balancer and test displayType
        retrievedBean.management = ProxySetBean.MANAGEMENT_BALANCER
        entity.putBean(retrievedBean)
        assertEquals("Balancer", entity.displayType())
    }

    @Test
    fun testProxySetGroupFilterRegex() {
        val regexStr = ".*(expire|expired|流量耗尽).*"
        val regex = Regex(regexStr)

        val candidateNames = listOf(
            "香港01-BGP",
            "日本02-高速 [expire 2026]",
            "新加坡03 [流量耗尽]",
            "美国04-专线"
        )

        val filtered = candidateNames.filterNot { regex.containsMatchIn(it) }
        assertEquals(listOf("香港01-BGP", "美国04-专线"), filtered)
    }

    @Test
    fun testBalancerOutboundBuilding() {
        val balancerBean = ProxySetBean().apply {
            name = "Test Balancer"
            management = ProxySetBean.MANAGEMENT_BALANCER
            testInterval = "5s"
        }
        val outbounds = listOf("node-1", "node-2")
        val balancerOutbound = buildSingBoxOutboundProxySetBean(balancerBean, outbounds)
        assertTrue(balancerOutbound is SingBoxOptions.Outbound_BalancerOptions)
        val bal = balancerOutbound as SingBoxOptions.Outbound_BalancerOptions
        assertEquals("balancer", bal.type)
        assertEquals(outbounds, bal.outbounds)
        assertEquals("5s", bal._hack_config_map["interval"])
    }

    @Test
    fun testUriPlusPreservationAndClashKcpSnellV6() = runBlocking {
        val plusKey = "abc+def/ghi+jkl="
        val tcUri = TailcatBean().apply {
            name = "TC+Node"
            privateKey = plusKey
            serverPublicKey = "pub+key/123="
            preSharedKey = "psk+456="
        }.toUri()
        val parsedTc = parseTailcat(tcUri)
        assertEquals(plusKey, parsedTc.privateKey)
        assertEquals("pub+key/123=", parsedTc.serverPublicKey)
        assertEquals("psk+456=", parsedTc.preSharedKey)
        assertEquals("TC+Node", parsedTc.name)

        val mqUri = MASQUEBean().apply {
            name = "MQ+Node"
            serverAddress = "1.2.3.4"
            serverPort = 443
            username = "u+1"
            password = "p+2"
            path = "/a+b"
        }.toUri()
        val parsedMq = parseMASQUE(mqUri)
        assertEquals("u+1", parsedMq.username)
        assertEquals("p+2", parsedMq.password)
        assertEquals("/a+b", parsedMq.path)
        assertEquals("MQ+Node", parsedMq.name)

        val snellV6Yaml = """
            proxies:
              - name: "Snell-V6"
                type: snell
                server: 1.2.3.4
                port: 21018
                psk: test-psk
                version: 6
              - name: "VMess-mKCP"
                type: vmess
                server: 1.2.3.4
                port: 21007
                uuid: 11111111-2222-3333-4444-555555555555
                alterId: 0
                cipher: auto
                network: kcp
                kcp-opts:
                  header-type: wechat-video
                  seed: kcp-test-seed
        """.trimIndent()
        val parsed = RawUpdater.parseRaw(snellV6Yaml)!!
        assertEquals(2, parsed.size)
        val snell = parsed[0] as io.nekohasekai.sagernet.fmt.snell.SnellBean
        assertEquals(6, snell.version)
        val vmess = parsed[1] as io.nekohasekai.sagernet.fmt.v2ray.VMessBean
        assertEquals("kcp", vmess.type)
        assertEquals("wechat-video", vmess.headerType)
        assertEquals("kcp-test-seed", vmess.mKcpSeed)
    }


    @Test
    fun testDashboardDaemonTailscaleProtobuf() {
        val sampleHex = "0a4c0a0c7461696c7363616c652d696e120752756e6e696e671a0752756e6e696e67220d68747470733a2f2f6c6f67696e42122a100a056e6f6465311a056c696e757828014a070a056578697431"
        val bytes = sampleHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val endpoints = io.nekohasekai.sagernet.api.DashboardDaemonClient.parseTailscaleStatusUpdate(bytes)
        assertEquals(1, endpoints.size)
        val ep = endpoints[0]
        assertEquals("tailscale-in", ep.tag)
        assertEquals("Running", ep.backendState)
        assertEquals("https://login", ep.authUrl)
        assertEquals("exit1", ep.exitNode?.name)
        assertEquals(1, ep.peers.size)
        val peer = ep.peers[0]
        assertEquals("node1", peer.name)
        assertEquals("linux", peer.os)
        assertEquals(true, peer.online)

        val exitReq = io.nekohasekai.sagernet.api.DaemonProto.buildSetTailscaleExitNodeRequest("tailscale-in", "exit1")
        assertTrue(exitReq.size > 5)
        assertEquals(0.toByte(), exitReq[0]) // gRPC data flag

        val logoutReq = io.nekohasekai.sagernet.api.DaemonProto.buildTailscaleLogoutRequest("tailscale-in")
        assertTrue(logoutReq.size > 5)
        assertEquals(0.toByte(), logoutReq[0])
    }

    @Test
    fun testSSTPBeanBuildingParsingAndKryoRoundtrip() {
        val bean = SSTPBean().apply {
            initializeDefaultValues()
            name = "Corp SSTP"
            serverAddress = "sstp.example.com"
            serverPort = 443
            host = "vpn.example.com"
            mtu = 1400
            authMethods = "peap,mschapv2"
            username = "alice"
            password = "secret"
            identity = "alice@corp"
            mppe = true
            eapTlsServerName = "radius.example.com"
            eapTlsInsecure = false
            eapTlsCertificate = "-----BEGIN CERTIFICATE-----\nCA\n-----END CERTIFICATE-----"
            serverName = "sstp.example.com"
            alpn = "http/1.1"
            tlsFragment = "disorder"
            tlsFragmentFallbackDelay = "500ms"
            ech = true
            echConfig = "ECHCFG"
            echQueryServerName = "dns.example.com"
        }

        // Kryo roundtrip & ProxyEntity integration
        val cloned = bean.clone()
        assertEquals("Corp SSTP", cloned.name)
        assertEquals("sstp.example.com", cloned.serverAddress)
        assertEquals("peap,mschapv2", cloned.authMethods)
        assertEquals("disorder", cloned.tlsFragment)
        assertTrue(cloned.shouldShowEapTls())
        val entity = ProxyEntity().apply { putBean(bean) }
        assertEquals(ProxyEntity.TYPE_SSTP, entity.type)
        assertEquals("SSTP", entity.displayType())

        // sing-box endpoint build
        val ep = buildSingBoxEndpointSSTPBean(bean)
        assertEquals("sstp-client", ep.type)
        assertEquals("sstp.example.com", ep.server)
        assertEquals(443, ep.server_port)
        assertEquals("vpn.example.com", ep.host)
        assertEquals(1400, ep.mtu)
        assertEquals(listOf("peap", "mschapv2"), ep.auth_methods)
        assertEquals("alice", ep.username)
        assertEquals("secret", ep.password)
        assertEquals("alice@corp", ep.identity)
        assertEquals(true, ep.mppe)
        assertNotNull(ep.eap_tls)
        assertEquals("radius.example.com", ep.eap_tls.server_name)
        assertNotNull(ep.tls)
        assertEquals("disorder", ep.tls.fragment)
        assertNull(ep.tls.fragment_fallback_delay) // only set for "segment"
        assertEquals(true, ep.tls.ech.enabled)
        assertEquals("dns.example.com", ep.tls.ech.query_server_name)

        // Segment mode sets fallback delay
        bean.tlsFragment = "segment"
        val epSeg = buildSingBoxEndpointSSTPBean(bean)
        assertEquals("segment", epSeg.tls.fragment)
        assertEquals("500ms", epSeg.tls.fragment_fallback_delay)

        // RawUpdater sing-box JSON import
        val sstpJson = """
            {
              "endpoints": [
                {
                  "type": "sstp-client",
                  "tag": "My-SSTP",
                  "server": "1.2.3.4",
                  "server_port": 8443,
                  "host": "edge.example.com",
                  "auth_methods": ["eap-tls"],
                  "eap_tls": {
                    "server_name": "eap.example.com",
                    "insecure": true
                  },
                  "tls": {
                    "server_name": "sni.example.com",
                    "fragment": "record"
                  }
                }
              ]
            }
        """.trimIndent()
        val parsed = runBlocking { RawUpdater.parseRaw(sstpJson) }
        assertNotNull(parsed)
        assertEquals(1, parsed!!.size)
        val parsedBean = parsed[0] as SSTPBean
        assertEquals("My-SSTP", parsedBean.name)
        assertEquals("1.2.3.4", parsedBean.serverAddress)
        assertEquals(8443, parsedBean.serverPort)
        assertEquals("eap-tls", parsedBean.authMethods)
        assertEquals("eap.example.com", parsedBean.eapTlsServerName)
        assertEquals(true, parsedBean.eapTlsInsecure)
        assertEquals("record", parsedBean.tlsFragment)
        assertFalse(SSTPBean.needsCredentials(parsedBean.parsedAuthMethods()))
        assertTrue(SSTPBean.usesEapTls(parsedBean.parsedAuthMethods()))
    }

    @Test
    fun testHttpMasqueNaiveRotationTlsFragmentAndMieruDefault() {
        // 1. HttpBean: HTTP/1.1 must omit connection_rotation_interval; HTTP/2 & TLS disorder emitted
        val http1 = io.nekohasekai.sagernet.fmt.http.HttpBean().apply {
            initializeDefaultValues()
            serverAddress = "proxy.example.com"
            serverPort = 443
            security = "tls"
            httpVersion = 1
            disableVersionFallback = true
            connectionRotationInterval = "5m"
            tlsFragment = "disorder"
        }
        val outHttp1 = buildSingBoxOutboundStandardV2RayBean(http1) as SingBoxOptions.Outbound_HTTPOptions
        assertEquals(1, outHttp1.version)
        assertNull(outHttp1.connection_rotation_interval)
        assertEquals("disorder", outHttp1.tls.fragment)
        assertNull(outHttp1.tls.fragment_fallback_delay)

        val http2 = http1.clone().apply {
            httpVersion = 2
            tlsFragment = "segment"
            tlsFragmentFallbackDelay = "300ms"
        }
        val outHttp2 = buildSingBoxOutboundStandardV2RayBean(http2) as SingBoxOptions.Outbound_HTTPOptions
        assertEquals(2, outHttp2.version)
        assertEquals(true, outHttp2.disable_version_fallback)
        assertEquals("5m", outHttp2.connection_rotation_interval)
        assertEquals("segment", outHttp2.tls.fragment)
        assertEquals("300ms", outHttp2.tls.fragment_fallback_delay)

        // 2. MASQUE: connection_rotation_interval omitted on HTTP/1.1, emitted on HTTP/2 & HTTP/3; TLS fragment emitted
        val mq = MASQUEBean().apply {
            initializeDefaultValues()
            serverAddress = "masque.example.com"
            serverPort = 443
            httpVersion = 2
            connectionRotationInterval = "10m"
            enableTLS = true
            tlsFragment = "disorder"
        }
        val mqOut = buildSingBoxEndpointMASQUEBean(mq)
        assertEquals("10m", mqOut.connection_rotation_interval)
        assertEquals("disorder", mqOut.tls.fragment)
        mq.httpVersion = 1
        assertNull(buildSingBoxEndpointMASQUEBean(mq).connection_rotation_interval)

        // 3. AnyTLS: TLS fragment
        val anyTls = moe.matsuri.nb4a.proxy.anytls.AnyTLSBean().apply {
            initializeDefaultValues()
            serverAddress = "any.example.com"
            serverPort = 443
            password = "pwd"
            tlsFragment = "disorder"
        }
        val anyOut = moe.matsuri.nb4a.proxy.anytls.buildSingBoxOutboundAnyTLSBean(anyTls)
        assertEquals("disorder", anyOut.tls.fragment)

        // 4. TrustTunnel: TLS fragment only when !quic
        val tt = TrustTunnelBean().apply {
            initializeDefaultValues()
            serverAddress = "tt.example.com"
            serverPort = 443
            username = "u"
            password = "p"
            quic = false
            tlsFragment = "disorder"
        }
        assertEquals("disorder", buildSingBoxOutboundTrustTunnelBean(tt).tls.fragment)
        tt.quic = true
        assertNull(buildSingBoxOutboundTrustTunnelBean(tt).tls.fragment)

        // 5. Naive: connection_rotation_interval
        val naive = NaiveBean().apply {
            initializeDefaultValues()
            serverAddress = "naive.example.com"
            serverPort = 443
            connectionRotationInterval = "15m"
        }
        assertEquals("15m", buildSingBoxOutboundNaiveBean(naive).connection_rotation_interval)

        // 6. Mieru default multiplexing is MULTIPLEXING_DEFAULT
        val mieru = MieruBean().apply { initializeDefaultValues() }
        assertEquals("MULTIPLEXING_DEFAULT", mieru.multiplexing)
    }

    @Test
    fun testVpnAuthLinksAndNetBirdDaemonProto() {
        fun encodeString(out: java.io.ByteArrayOutputStream, field: Int, v: String) {
            val b = v.toByteArray(Charsets.UTF_8)
            io.nekohasekai.sagernet.api.DaemonProto.writeVarint(out, ((field shl 3) or 2).toLong())
            io.nekohasekai.sagernet.api.DaemonProto.writeVarint(out, b.size.toLong())
            out.write(b)
        }
        fun encodeBytes(out: java.io.ByteArrayOutputStream, field: Int, b: ByteArray) {
            io.nekohasekai.sagernet.api.DaemonProto.writeVarint(out, ((field shl 3) or 2).toLong())
            io.nekohasekai.sagernet.api.DaemonProto.writeVarint(out, b.size.toLong())
            out.write(b)
        }
        fun encodeVarint(out: java.io.ByteArrayOutputStream, field: Int, v: Long) {
            io.nekohasekai.sagernet.api.DaemonProto.writeVarint(out, ((field shl 3) or 0).toLong())
            io.nekohasekai.sagernet.api.DaemonProto.writeVarint(out, v)
        }
        fun encodeDouble(out: java.io.ByteArrayOutputStream, field: Int, v: Double) {
            io.nekohasekai.sagernet.api.DaemonProto.writeVarint(out, ((field shl 3) or 1).toLong())
            val bits = java.lang.Double.doubleToLongBits(v)
            for (i in 0 until 8) out.write(((bits ushr (i * 8)) and 0xFFL).toInt())
        }

        // 1. VPNAuthChallenge with v1.15.0-beta.7 VPNAuthLinks (field 13)
        val url1 = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "http://127.0.0.1:53000/login")
            encodeVarint(this, 2, 1L)
        }.toByteArray()
        val url2 = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "https://app.netbird.io/activate")
            encodeVarint(this, 2, 0L)
            encodeString(this, 3, "ABCD-1234")
            encodeVarint(this, 4, 1799000000L)
        }.toByteArray()
        val linksBytes = java.io.ByteArrayOutputStream().apply {
            encodeBytes(this, 1, url1)
            encodeBytes(this, 1, url2)
            encodeVarint(this, 2, 1L)
        }.toByteArray()
        val challengeBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "ch-1")
            encodeString(this, 3, "Sign in to NetBird")
            encodeBytes(this, 13, linksBytes)
        }.toByteArray()

        val parsedChallenge = io.nekohasekai.sagernet.api.DaemonProto.parseVpnAuthChallenge(challengeBytes)
        assertEquals("ch-1", parsedChallenge.id)
        assertEquals("Sign in to NetBird", parsedChallenge.message)
        assertNotNull(parsedChallenge.effectiveLinks)
        assertEquals(true, parsedChallenge.effectiveLinks!!.canRequestDeviceCode)
        assertEquals(2, parsedChallenge.effectiveLinks!!.urls.size)
        assertEquals(true, parsedChallenge.effectiveLinks!!.urls[0].local)
        assertEquals("ABCD-1234", parsedChallenge.effectiveLinks!!.urls[1].code)
        assertEquals(1799000000L, parsedChallenge.effectiveLinks!!.urls[1].deadline)

        // Legacy deprecated openURL fallback
        val legacyChallenge = io.nekohasekai.sagernet.api.VpnAuthChallenge(id = "ch-2", openURL = "https://example.com/auth")
        assertEquals(1, legacyChallenge.effectiveLinks?.urls?.size)
        assertEquals("https://example.com/auth", legacyChallenge.effectiveLinks?.urls?.first()?.url)

        // 2. NetBirdEndpointStatus wire decoding (including registered=7)
        val vpnStatusBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "nb-out")
            encodeString(this, 2, "netbird")
            encodeString(this, 3, "NetBird")
            encodeString(this, 4, "connected")
        }.toByteArray()
        val selfPeerBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "pk-self")
            encodeString(this, 2, "pixel-phone")
            encodeString(this, 3, "pixel.netbird.selfhosted.")
            encodeString(this, 4, "0.40.0")
            encodeString(this, 5, "100.64.0.10")
        }.toByteArray()
        val peerOnlineBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "pk-exit")
            encodeString(this, 2, "exit-box")
            encodeString(this, 5, "100.64.0.2")
            encodeString(this, 6, "connected")
            encodeVarint(this, 12, 1L)
        }.toByteArray()
        val peerIdleBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "pk-idle")
            encodeString(this, 2, "a-idle-box")
            encodeString(this, 6, "idle")
        }.toByteArray()
        val selBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "peer")
            encodeString(this, 3, "pk-exit")
        }.toByteArray()
        val activeNodeBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 2, "pk-exit")
        }.toByteArray()
        val exitStatusBytes = java.io.ByteArrayOutputStream().apply {
            encodeBytes(this, 1, selBytes)
            encodeBytes(this, 3, activeNodeBytes)
        }.toByteArray()
        val routeBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "10.20.0.0/16")
        }.toByteArray()
        val networkBytes = java.io.ByteArrayOutputStream().apply {
            encodeString(this, 1, "corp-lan")
            encodeVarint(this, 2, 1L)
            encodeBytes(this, 3, routeBytes)
        }.toByteArray()
        val nbStatusBytes = java.io.ByteArrayOutputStream().apply {
            encodeBytes(this, 1, vpnStatusBytes)
            encodeBytes(this, 2, selfPeerBytes)
            encodeBytes(this, 3, peerIdleBytes)
            encodeBytes(this, 3, peerOnlineBytes)
            encodeBytes(this, 4, exitStatusBytes)
            encodeBytes(this, 6, networkBytes)
            encodeVarint(this, 7, 1L)
        }.toByteArray()

        val parsedNb = io.nekohasekai.sagernet.api.DaemonProto.parseNetBirdEndpointStatus(nbStatusBytes)
        assertEquals(true, parsedNb.registered)
        assertEquals("connected", parsedNb.status?.state)
        assertEquals("pixel.netbird.selfhosted", parsedNb.self?.formattedFqdn)
        assertTrue(parsedNb.hasExitNodeOptions)
        assertEquals("exit-box", parsedNb.exitNodeSelectionName)
        assertEquals("pk-exit", parsedNb.sortedPeers().first().publicKey)
        assertEquals(1, parsedNb.networks.size)
        assertEquals("corp-lan", parsedNb.networks.first().id)
        assertEquals(true, parsedNb.networks.first().enabled)

        // 3. NetBirdPingResponse decoding
        val pingBytes = java.io.ByteArrayOutputStream().apply {
            encodeDouble(this, 1, 23.5)
            encodeVarint(this, 2, 1L)
            encodeString(this, 3, "203.0.113.9:51820")
        }.toByteArray()
        val parsedPing = io.nekohasekai.sagernet.api.DaemonProto.parseNetBirdPingResponse(pingBytes)
        assertEquals(23.5, parsedPing.latencyMs, 0.001)
        assertEquals(true, parsedPing.isDirect)
        assertEquals("203.0.113.9:51820", parsedPing.endpoint)

        // 4. Request builders produce valid gRPC-Web framed requests
        assertTrue(io.nekohasekai.sagernet.api.DaemonProto.buildVpnAuthTarget("nb-out", "ch-1").size > 5)
        assertTrue(
            io.nekohasekai.sagernet.api.DaemonProto.buildSetNetBirdExitNodeRequest(
                "nb-out",
                io.nekohasekai.sagernet.api.NetBirdExitNodeSelection(mode = "disabled"),
            ).size > 5
        )
        assertTrue(
            io.nekohasekai.sagernet.api.DaemonProto.buildSetNetBirdNetworksRequest(
                "nb-out",
                listOf("corp-lan"),
                true,
            ).size > 5
        )

        // 5. DNSRule ip_match_ptr & Endpoint_NetBirdOptions UDP NAT fields
        val dnsRule = SingBoxOptions.DNSRule_DefaultOptions().apply { ip_match_ptr = true }
        assertEquals(true, dnsRule.ip_match_ptr)
        val nbOpts = SingBoxOptions.Endpoint_NetBirdOptions().apply {
            udp_mapping = "endpoint_independent"
            udp_filtering = "address_and_port_dependent"
            udp_nat_max = 1024
        }
        assertEquals("endpoint_independent", nbOpts.udp_mapping)
        assertEquals("address_and_port_dependent", nbOpts.udp_filtering)
        assertEquals(1024, nbOpts.udp_nat_max)
    }
}
