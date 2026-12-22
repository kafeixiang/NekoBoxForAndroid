package io.nekohasekai.sagernet

import io.nekohasekai.sagernet.fmt.masque.MASQUEBean
import io.nekohasekai.sagernet.fmt.trojan_go.parseTrojanGo
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelBean
import io.nekohasekai.sagernet.fmt.trusttunnel.buildSingBoxOutboundTrustTunnelBean
import io.nekohasekai.sagernet.group.RawUpdater
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.checkEmpty
import moe.matsuri.nb4a.proxy.anytls.parseAnytls
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Batch4ParityFixTest {

    @Test
    fun rawUpdaterParseJson_preservesBothOutboundsAndEndpoints() {
        val json = JSONObject(
            """
            {
              "outbounds": [
                {"type": "vless", "tag": "vless-1", "server": "a.example.com", "server_port": 443},
                {"type": "direct", "tag": "direct"}
              ],
              "endpoints": [
                {"type": "tailscale", "tag": "ts-1"},
                {"type": "wireguard", "tag": "wg-1"}
              ]
            }
            """.trimIndent(),
        )
        val parsed = RawUpdater.parseJSON(json)
        // Tailscale endpoints are intentionally not parsed from sing-box configs (husi parity).
        assertEquals(2, parsed.size)
        val names = parsed.map { it.name }.toSet()
        assertTrue("vless-1" in names)
        assertFalse("ts-1" in names)
        assertTrue("wg-1" in names)
    }

    @Test
    fun trojanGoJson_parsesSslWebsocketAndShadowsocksObjects() {
        val json = JSONObject(
            """
            {
              "remote_addr": "tg.example.com",
              "remote_port": 443,
              "password": ["secret"],
              "ssl": {"sni": "sni.example.com"},
              "websocket": {"enabled": true, "host": "ws.example.com", "path": "/ws"},
              "shadowsocks": {"enabled": true, "method": "aes-128-gcm", "password": "sspw"}
            }
            """.trimIndent(),
        )
        val bean = json.parseTrojanGo()
        assertEquals("sni.example.com", bean.sni)
        assertEquals("ws", bean.type)
        assertEquals("ws.example.com", bean.host)
        assertEquals("/ws", bean.path)
        assertEquals("ss;aes-128-gcm:sspw", bean.encryption)
    }

    @Test
    fun trustTunnelAndAnyTlsAndMasque_fixes() {
        val hex64 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val expectedBase64 = "ASNFZ4mrze8BI0VniavN7wEjRWeJq83vASNFZ4mrze8="
        val tt = TrustTunnelBean().apply {
            initializeDefaultValues()
            serverAddress = "tt.example.com"
            serverPort = 443
            certificateSha256 = hex64
            certPublicKeySha256 = "sha256:$hex64"
        }
        val built = buildSingBoxOutboundTrustTunnelBean(tt)
        assertEquals(listOf(expectedBase64), built.tls.certificate_sha256)
        assertEquals(listOf(expectedBase64), built.tls.certificate_public_key_sha256)

        val anytls = parseAnytls("anytls://pass@any.example.com:443?sni=sni.example.com#node")
        assertNotNull(anytls.allowInsecure)
        assertFalse(anytls.allowInsecure)

        val masque = MASQUEBean().apply { initializeDefaultValues() }
        assertFalse(masque.canTCPing())
    }

    @Test
    fun dnsRule_checkEmptyRecognizesWifiNetworkAndSourceMatchers() {
        val emptyRule = SingBoxOptions.DNSRule_DefaultOptions()
        assertTrue(emptyRule.checkEmpty())

        assertFalse(SingBoxOptions.DNSRule_DefaultOptions().apply { wifi_ssid = listOf("CorpWiFi") }.checkEmpty())
        assertFalse(SingBoxOptions.DNSRule_DefaultOptions().apply { network_type = listOf("wifi") }.checkEmpty())
        assertFalse(SingBoxOptions.DNSRule_DefaultOptions().apply { source_ip_cidr = listOf("10.0.0.0/8") }.checkEmpty())
        assertFalse(SingBoxOptions.DNSRule_DefaultOptions().apply { source_ip_is_private = true }.checkEmpty())
    }
}
