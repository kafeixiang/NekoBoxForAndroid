package io.nekohasekai.sagernet

import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.fmt.TypeMap
import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.buildSingBoxOutboundHysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.hopPortsToSingboxList
import io.nekohasekai.sagernet.fmt.mieru.MieruBean
import io.nekohasekai.sagernet.fmt.snell.SnellBean
import io.nekohasekai.sagernet.fmt.tailscale.TailcatBean
import io.nekohasekai.sagernet.fmt.tuic.TuicBean
import io.nekohasekai.sagernet.fmt.tuic.buildSingBoxOutboundTuicBean
import io.nekohasekai.sagernet.fmt.tuic.parseTuic
import io.nekohasekai.sagernet.fmt.v2ray.VMessBean
import io.nekohasekai.sagernet.fmt.v2ray.buildSingBoxOutboundTLS
import io.nekohasekai.sagernet.fmt.v2ray.normalizeCertSha256Pins
import io.nekohasekai.sagernet.ui.ConnectionDetailBottomSheet
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSBean
import okio.ByteString.Companion.decodeBase64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Batch1ParityFixTest {

    @Test
    fun tlsHandshakeTimeout_emitsDurationStringNotNumber() {
        val bean = VMessBean().apply {
            initializeDefaultValues()
            security = "tls"
            tlsHandshakeTimeout = 10
        }
        val tls = buildSingBoxOutboundTLS(bean)
        assertNotNull(tls)
        assertEquals("10s", tls!!.handshake_timeout)
    }

    @Test
    fun tlsCertSha256_normalizesHexAndColonHexToStandardBase64() {
        val hex64 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val colonHex = hex64.chunked(2).joinToString(":")
        val expectedBase64 = "ASNFZ4mrze8BI0VniavN7wEjRWeJq83vASNFZ4mrze8="

        assertEquals(listOf(expectedBase64), normalizeCertSha256Pins(hex64))
        assertEquals(listOf(expectedBase64), normalizeCertSha256Pins("sha256:$colonHex"))
        assertEquals(listOf(expectedBase64), normalizeCertSha256Pins("sha256/$hex64"))
        assertEquals(32, expectedBase64.decodeBase64()!!.size)

        val vless = VMessBean().apply {
            initializeDefaultValues()
            security = "tls"
            certificates = "sha256:$colonHex"
        }
        val vlessTls = buildSingBoxOutboundTLS(vless)!!
        assertEquals(listOf(expectedBase64), vlessTls.certificate_sha256)
        assertNull(vlessTls.certificate)

        val hy2 = HysteriaBean().apply {
            initializeDefaultValues()
            protocolVersion = 2
            serverAddress = "example.com"
            serverPorts = "443"
            pinSHA256 = colonHex
        }
        val hy2Out = buildSingBoxOutboundHysteriaBean(hy2) as SingBoxOptions.Outbound_Hysteria2Options
        assertEquals(listOf(expectedBase64), hy2Out.tls.certificate_sha256)
        assertNull(hy2Out.hop_interval)
    }

    @Test
    fun hysteriaHopPorts_convertsSinglePortsInMultiPortList() {
        assertEquals(
            listOf("443:443", "5000:6000", "8443:8443"),
            hopPortsToSingboxList("443, 5000-6000, 8443"),
        )
    }

    @Test
    fun tuicUdpOverStream_doesNotEmitConflictingUdpRelayMode() {
        val bean = parseTuic("tuic://uuid:pass@example.com:443?udp_relay_mode=quic&udp_over_stream=1")
        assertTrue(bean.udpOverStream == true)
        val out = buildSingBoxOutboundTuicBean(bean)
        assertEquals(true, out.udp_over_stream)
        assertNull(out.udp_relay_mode)

        val quicOnly = TuicBean().apply {
            initializeDefaultValues()
            udpRelayMode = "quic"
            udpOverStream = false
        }
        val outQuic = buildSingBoxOutboundTuicBean(quicOnly)
        assertNull(outQuic.udp_over_stream)
        assertEquals("quic", outQuic.udp_relay_mode)
    }

    @Test
    fun typeMapAndProxyEntity_putBeanClearsSnellAndTailcatAndShadowTlsMapped() {
        assertEquals("shadowtls", TypeMap.reversed[ProxyEntity.TYPE_SHADOWTLS])
        assertEquals("shadowquic", TypeMap.reversed[ProxyEntity.TYPE_SHADOWQUIC])

        val entity = ProxyEntity().putBean(SnellBean().apply { initializeDefaultValues() })
        assertNotNull(entity.snellBean)
        entity.putBean(TailcatBean().apply { initializeDefaultValues() })
        assertNull(entity.snellBean)
        assertNotNull(entity.tailcatBean)
        entity.putBean(ShadowTLSBean().apply { initializeDefaultValues() })
        assertNull(entity.tailcatBean)
        assertNotNull(entity.shadowTLSBean)
        assertTrue(entity.haveStandardLink())

        val mieruEntity = ProxyEntity().putBean(MieruBean().apply { initializeDefaultValues() })
        assertFalse(mieruEntity.haveStandardLink())
    }

    @Test
    fun connectionDetailBottomSheet_hasZeroArgConstructorForFragmentRecreation() {
        val ctor = ConnectionDetailBottomSheet::class.java.getDeclaredConstructor()
        assertNotNull(ctor)
        val instance = ctor.newInstance()
        assertNotNull(instance)
    }
}
