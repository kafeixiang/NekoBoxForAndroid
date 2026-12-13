package io.nekohasekai.sagernet

import io.nekohasekai.sagernet.api.DaemonProto
import io.nekohasekai.sagernet.api.NetworkQualityProgressPayload
import io.nekohasekai.sagernet.api.STUNTestProgressPayload
import io.nekohasekai.sagernet.ui.LogcatFragment
import io.nekohasekai.sagernet.ui.NetworkQualityActivity
import io.nekohasekai.sagernet.ui.StunActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class Batch5ToolsParityTest {

    private fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while ((v and 0x7FL.inv()) != 0L) {
            out.write(((v and 0x7FL) or 0x80L).toInt())
            v = v ushr 7
        }
        out.write((v and 0x7FL).toInt())
    }

    private fun writeTagVarint(out: ByteArrayOutputStream, field: Int, value: Long) {
        writeVarint(out, ((field shl 3) or 0).toLong())
        writeVarint(out, value)
    }

    private fun writeTagString(out: ByteArrayOutputStream, field: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeVarint(out, ((field shl 3) or 2).toLong())
        writeVarint(out, bytes.size.toLong())
        out.write(bytes)
    }

    private fun writeTagBytes(out: ByteArrayOutputStream, field: Int, value: ByteArray) {
        writeVarint(out, ((field shl 3) or 2).toLong())
        writeVarint(out, value.size.toLong())
        out.write(value)
    }

    @Test
    fun stunRequestAndProgressCodecRoundTrip() {
        val frame = DaemonProto.buildSTUNTestRequest("stun.cloudflare.com:3478", "proxy")
        // Verify 5-byte gRPC-Web frame header
        assertEquals(0, frame[0].toInt())
        val payloadLen = ((frame[1].toInt() and 0xFF) shl 24) or
            ((frame[2].toInt() and 0xFF) shl 16) or
            ((frame[3].toInt() and 0xFF) shl 8) or
            (frame[4].toInt() and 0xFF)
        assertEquals(frame.size - 5, payloadLen)
        val bodyStr = String(frame.copyOfRange(5, frame.size), Charsets.UTF_8)
        assertTrue(bodyStr.contains("stun.cloudflare.com:3478"))
        assertTrue(bodyStr.contains("proxy"))

        val raw = ByteArrayOutputStream().apply {
            writeTagVarint(this, 1, 3) // phase = Done
            writeTagString(this, 2, "203.0.113.5:51820")
            writeTagVarint(this, 3, 42)
            writeTagVarint(this, 4, 2) // Endpoint-Independent mapping
            writeTagVarint(this, 5, 3) // Address & Port Dependent filtering
            writeTagVarint(this, 6, 1) // isFinal
            writeTagVarint(this, 8, 1) // natTypeSupported
        }.toByteArray()

        val parsed = DaemonProto.parseSTUNTestProgress(raw)
        assertEquals(3, parsed.phase)
        assertEquals("203.0.113.5:51820", parsed.externalAddr)
        assertEquals(42, parsed.latencyMs)
        assertEquals(2, parsed.natMapping)
        assertEquals(3, parsed.natFiltering)
        assertTrue(parsed.isFinal)
        assertTrue(parsed.natTypeSupported)
        assertEquals("", parsed.error)

        val formatted = StunActivity.formatStunProgress(parsed)
        assertTrue(formatted.contains("203.0.113.5:51820"))
        assertTrue(formatted.contains("42 ms"))
        assertTrue(formatted.contains("Endpoint-Independent"))
        assertTrue(formatted.contains("Address & Port Dependent"))
    }

    @Test
    fun networkQualityRequestProgressAndFormatting() {
        val frame = DaemonProto.buildNetworkQualityTestRequest(
            configURL = NetworkQualityActivity.DEFAULT_CONFIG_URL,
            outboundTag = "direct",
            serial = true,
            maxRuntimeSeconds = 30,
            http3 = true,
        )
        assertEquals(0, frame[0].toInt())
        val body = frame.copyOfRange(5, frame.size)
        val bodyStr = String(body, Charsets.UTF_8)
        assertTrue(bodyStr.contains("mensura.cdn-apple.com"))
        assertTrue(bodyStr.contains("direct"))

        val raw = ByteArrayOutputStream().apply {
            writeTagVarint(this, 1, 3) // Done
            writeTagVarint(this, 2, 125_500_000L) // 125.50 Mbps
            writeTagVarint(this, 3, 45_250_000L) // 45.25 Mbps
            writeTagVarint(this, 4, 820)
            writeTagVarint(this, 5, 640)
            writeTagVarint(this, 6, 18)
            writeTagVarint(this, 7, 12_400L)
            writeTagVarint(this, 8, 1)
            writeTagVarint(this, 10, 2)
            writeTagVarint(this, 11, 2)
            writeTagVarint(this, 12, 2)
            writeTagVarint(this, 13, 2)
        }.toByteArray()

        val parsed = DaemonProto.parseNetworkQualityProgress(raw)
        assertEquals(3, parsed.phase)
        assertEquals(125_500_000L, parsed.downloadCapacity)
        assertEquals(45_250_000L, parsed.uploadCapacity)
        assertEquals(820, parsed.downloadRPM)
        assertEquals(640, parsed.uploadRPM)
        assertEquals(18, parsed.idleLatencyMs)
        assertEquals(12_400L, parsed.elapsedMs)
        assertTrue(parsed.isFinal)
        assertEquals(2, parsed.downloadCapacityAccuracy)

        assertEquals("125.50 Mbps", NetworkQualityActivity.formatCapacityMbps(parsed.downloadCapacity))
        assertEquals("-", NetworkQualityActivity.formatCapacityMbps(0L))

        val report = NetworkQualityActivity.formatReport(parsed)
        assertTrue(report.contains("18 ms"))
        assertTrue(report.contains("125.50 Mbps"))
        assertTrue(report.contains("45.25 Mbps"))
        assertTrue(report.contains("820"))
        assertTrue(report.contains("640"))
        assertTrue(report.contains("12.4 s"))
    }

    @Test
    fun daemonLogBatchParsesMessagesAndResetFlag() {
        val msg1 = ByteArrayOutputStream().apply {
            writeTagVarint(this, 1, 4) // INFO
            writeTagString(this, 2, "inbound/tun: started")
        }.toByteArray()
        val msg2 = ByteArrayOutputStream().apply {
            writeTagVarint(this, 1, 2) // ERROR
            writeTagString(this, 2, "outbound/proxy: dial timeout")
        }.toByteArray()
        val batchBytes = ByteArrayOutputStream().apply {
            writeTagBytes(this, 1, msg1)
            writeTagBytes(this, 1, msg2)
            writeTagVarint(this, 2, 1) // reset = true
        }.toByteArray()

        val batch = DaemonProto.parseLogBatch(batchBytes)
        assertTrue(batch.reset)
        assertEquals(2, batch.messages.size)
        assertEquals(4, batch.messages[0].level)
        assertEquals("inbound/tun: started", batch.messages[0].message)
        assertEquals(2, batch.messages[1].level)
        assertEquals("outbound/proxy: dial timeout", batch.messages[1].message)

        val emptyBatch = DaemonProto.parseLogBatch(ByteArray(0))
        assertFalse(emptyBatch.reset)
        assertTrue(emptyBatch.messages.isEmpty())
    }

    @Test
    fun logcatInfersLevelEvenWithAnsiColorCodes() {
        assertEquals(2, LogcatFragment.inferLogLevel("\u001B[31mERROR\u001B[0m[0002] dial failed"))
        assertEquals(3, LogcatFragment.inferLogLevel("\u001B[33mWARN\u001B[0m[0001] slow dns"))
        assertEquals(4, LogcatFragment.inferLogLevel("\u001B[32mINFO\u001B[0m[0001] started"))
        assertEquals(5, LogcatFragment.inferLogLevel("\u001B[36mDEBUG\u001B[0m[0001] sniffed"))
    }
}
