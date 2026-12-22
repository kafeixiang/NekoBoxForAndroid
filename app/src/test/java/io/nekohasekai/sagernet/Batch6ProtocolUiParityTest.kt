package io.nekohasekai.sagernet

import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.fmt.openconnect.OpenConnectBean
import io.nekohasekai.sagernet.fmt.openconnect.parseOpenConnectEndpoint
import io.nekohasekai.sagernet.fmt.openvpn.OpenVPNBean
import io.nekohasekai.sagernet.fmt.openvpn.parseOpenVPNEndpoint
import io.nekohasekai.sagernet.fmt.sstp.SSTPBean
import io.nekohasekai.sagernet.fmt.tailscale.TailcatBean
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.group.RawUpdater
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Batch6ProtocolUiParityTest {

    @Test
    fun wireGuardEntitySupportsStandardLinkExport() {
        val wg = WireGuardBean().apply {
            initializeDefaultValues()
            name = "WG Node"
            serverAddress = "198.51.100.10"
            serverPort = 51820
            localAddress = "10.0.0.2/32"
            privateKey = "privKeyExample=="
            peerPublicKey = "pubKeyExample=="
            mtu = 1420
        }
        val entity = ProxyEntity().putBean(wg)
        assertTrue(entity.haveStandardLink())
        val uri = entity.toStdLink()
        assertTrue(uri.startsWith("wireguard://") || uri.startsWith("wg://"))
        assertTrue(uri.contains("198.51.100.10:51820"))
    }

    @Test
    fun parseOpenConnectEndpointExtractsStructuredFields() {
        val bean = parseOpenConnectEndpoint(
            mapOf(
                "type" to "openconnect",
                "tag" to "Corp VPN",
                "server" to "https://vpn.example.com:8443",
                "flavor" to "pulse",
                "username" to "alice",
                "password" to "secret",
                "auth_group" to "eng",
                "reported_os" to "linux-64",
                "allow_insecure_crypto" to true,
                "form_entries" to listOf(
                    mapOf("form_id" to "main", "submission_key" to "k1", "name" to "realm", "value" to "users")
                ),
                "tls" to mapOf(
                    "insecure" to true,
                    "server_name" to "vpn.example.com",
                    "peer_fingerprint" to listOf("pin-sha256:abc"),
                ),
            )
        )
        assertEquals("Corp VPN", bean.name)
        assertEquals("https://vpn.example.com:8443", bean.server)
        assertEquals("vpn.example.com", bean.serverAddress)
        assertEquals(8443, bean.serverPort)
        assertEquals("pulse", bean.flavor)
        assertEquals("alice", bean.username)
        assertEquals("linux-64", bean.reportedOS)
        assertTrue(bean.allowInsecureCrypto == true)
        assertTrue(bean.tlsInsecure == true)
        assertEquals("pin-sha256:abc", bean.tlsPeerFingerprint)
        assertEquals(1, bean.formEntries.size)
        assertEquals("users", bean.formEntries[0].value)
    }

    @Test
    fun parseOpenVPNEndpointExtractsTlsAndControlWrap() {
        val bean = parseOpenVPNEndpoint(
            mapOf(
                "type" to "openvpn-client",
                "tag" to "OVPN Home",
                "server" to "ovpn.example.com",
                "server_port" to 1194,
                "network" to "tcp",
                "username" to "bob",
                "cipher" to "AES-256-GCM",
                "data_ciphers" to listOf("AES-256-GCM", "CHACHA20-POLY1305"),
                "redirect_gateway" to true,
                "mtu" to 1400,
                "tls" to mapOf(
                    "server_name" to "ovpn.example.com",
                    "remote_certificate_tls" to "server",
                    "control_wrap" to mapOf(
                        "type" to "tls_auth",
                        "key" to listOf("-----BEGIN OpenVPN Static key V1-----"),
                        "direction" to "client",
                    ),
                ),
            )
        )
        assertEquals("OVPN Home", bean.name)
        assertEquals("ovpn.example.com", bean.serverAddress)
        assertEquals(1194, bean.serverPort)
        assertEquals("tcp", bean.network)
        assertEquals("AES-256-GCM\nCHACHA20-POLY1305", bean.dataCiphers)
        assertTrue(bean.redirectGateway == true)
        assertEquals("server", bean.remoteCertificateEKU)
        assertEquals("tls_auth", bean.controlWrapType)
        assertEquals("client", bean.controlWrapDirection)
    }

    @Test
    fun rawUpdaterParsesSingBoxEndpointsAndTailcatIntoNativeBeans() {
        val json = JSONObject(
            """
            {
              "outbounds": [
                {
                  "type": "tailcat",
                  "tag": "tc-node",
                  "server_public_key": "nodekey:pub",
                  "server_disco_key": "discokey:disco",
                  "derp_region": 900
                }
              ],
              "endpoints": [
                {
                  "type": "tailscale",
                  "tag": "ts-home",
                  "hostname": "pixel-9",
                  "accept_routes": true
                },
                {
                  "type": "openconnect",
                  "tag": "oc-work",
                  "server": "vpn.corp.test:443",
                  "flavor": "anyconnect"
                },
                {
                  "type": "openvpn-client",
                  "tag": "ovpn-lab",
                  "server": "lab.example.com",
                  "server_port": 1194
                },
                {
                  "type": "sstp-client",
                  "tag": "sstp-corp",
                  "server": "sstp.corp.test",
                  "server_port": 443,
                  "username": "alice",
                  "password": "secret"
                }
              ]
            }
            """.trimIndent()
        )
        val beans = RawUpdater.parseJSON(json)
        // Tailscale endpoint is intentionally skipped; tailcat, openconnect, openvpn-client, sstp-client are parsed.
        assertEquals(4, beans.size)
        assertTrue(beans[0] is TailcatBean)
        assertEquals("tc-node", beans[0].name)
        assertTrue(beans[1] is OpenConnectBean)
        assertEquals("oc-work", beans[1].name)
        assertTrue(beans[2] is OpenVPNBean)
        assertEquals("ovpn-lab", beans[2].name)
        assertTrue(beans[3] is SSTPBean)
        assertEquals("sstp-corp", beans[3].name)
        assertEquals("sstp.corp.test", beans[3].serverAddress)
    }
}
