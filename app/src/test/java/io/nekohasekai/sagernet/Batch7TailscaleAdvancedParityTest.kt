package io.nekohasekai.sagernet

import io.nekohasekai.sagernet.api.DaemonProto
import io.nekohasekai.sagernet.api.TaildropOutgoingFileMeta
import io.nekohasekai.sagernet.api.TailscaleEndpointStatus
import io.nekohasekai.sagernet.bg.TailscaleNotice
import io.nekohasekai.sagernet.bg.TailscaleNoticeSnapshot
import io.nekohasekai.sagernet.bg.TailscaleNotificationWatcher
import io.nekohasekai.sagernet.widget.PingSparklineView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class Batch7TailscaleAdvancedParityTest {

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

    private fun writeTagBytes(out: ByteArrayOutputStream, field: Int, value: ByteArray) {
        writeVarint(out, ((field shl 3) or 2).toLong())
        writeVarint(out, value.size.toLong())
        out.write(value)
    }

    @Test
    fun pingSparklineComputeStatsHandlesEmptyAndSamples() {
        assertNull(PingSparklineView.computeStats(emptyList()))
        val stats = PingSparklineView.computeStats(listOf(12.5, 20.0, 42.5, 25.0))
        assertNotNull(stats)
        assertEquals(12.5, stats!!.minMs, 0.001)
        assertEquals(25.0, stats.avgMs, 0.001)
        assertEquals(42.5, stats.maxMs, 0.001)
        assertEquals(4, stats.count)
    }

    @Test
    fun taildropSendFramesAndServerProgressRoundTrip() {
        val startFrame = DaemonProto.buildTaildropSendStartFrame(
            endpointTag = "ts-ep",
            peerStableID = "node-stable-123",
            files = listOf(
                TaildropOutgoingFileMeta("photo.jpg", 1024L),
                TaildropOutgoingFileMeta("doc.pdf", 2048L),
            ),
        )
        assertEquals(0, startFrame[0].toInt())
        val startStr = String(startFrame.copyOfRange(5, startFrame.size), Charsets.UTF_8)
        assertTrue(startStr.contains("ts-ep"))
        assertTrue(startStr.contains("node-stable-123"))
        assertTrue(startStr.contains("photo.jpg"))
        assertTrue(startStr.contains("doc.pdf"))

        val payload = "hello-taildrop".toByteArray(Charsets.UTF_8)
        val chunkFrame = DaemonProto.buildTaildropFileChunkFrame(payload)
        assertEquals(0, chunkFrame[0].toInt())
        assertTrue(String(chunkFrame.copyOfRange(5, chunkFrame.size), Charsets.UTF_8).contains("hello-taildrop"))

        val doneFrame = DaemonProto.buildTaildropFileDoneFrame()
        assertEquals(0, doneFrame[0].toInt())
        assertEquals(2, doneFrame.size - 5) // field 3 wire 2 + length 0

        val progressInner = ByteArrayOutputStream().apply {
            writeTagVarint(this, 1, 1) // fileIndex = 1
            writeTagVarint(this, 2, 1536) // sentBytes
            writeTagVarint(this, 3, 1) // fileCompleted = true
        }.toByteArray()
        val serverMsg = ByteArrayOutputStream().apply {
            writeTagBytes(this, 1, progressInner)
        }.toByteArray()

        val parsed = DaemonProto.parseTaildropSendServerMessage(serverMsg)
        assertEquals(1, parsed.fileIndex)
        assertEquals(1536L, parsed.sentBytes)
        assertTrue(parsed.fileCompleted)

        val recvMsg = ByteArrayOutputStream().apply {
            writeTagVarint(this, 2, 4096)
        }.toByteArray()
        val parsedRecv = DaemonProto.parseTaildropSendServerMessage(recvMsg)
        assertEquals(4096L, parsedRecv.receivedBytes)
    }

    @Test
    fun tailscaleNotificationWatcherDetectsTransitionsWithoutDuplicates() {
        val epNeedsLogin = TailscaleEndpointStatus(
            tag = "g-12",
            backendState = "NeedsLogin",
            unreadFileCount = 0,
        )
        // Entering NeedsLogin emits notice
        val notices1 = TailscaleNotificationWatcher.computeNotices(
            previous = emptyMap(),
            current = listOf(epNeedsLogin),
            nameResolver = { "Home Tailnet" },
        )
        assertEquals(1, notices1.size)
        val n1 = notices1[0] as TailscaleNotice.NeedsLogin
        assertEquals("g-12", n1.endpointTag)
        assertEquals("Home Tailnet", n1.displayName)

        // Staying in NeedsLogin does NOT re-emit
        val snap1 = mapOf("g-12" to TailscaleNoticeSnapshot("NeedsLogin", 0))
        val notices2 = TailscaleNotificationWatcher.computeNotices(snap1, listOf(epNeedsLogin))
        assertTrue(notices2.isEmpty())

        // Transitioning to Running with 2 unread files emits FilesReceived
        val epRunningFiles = TailscaleEndpointStatus(
            tag = "g-12",
            backendState = "Running",
            unreadFileCount = 2,
        )
        val notices3 = TailscaleNotificationWatcher.computeNotices(snap1, listOf(epRunningFiles))
        assertEquals(1, notices3.size)
        val n3 = notices3[0] as TailscaleNotice.FilesReceived
        assertEquals(2, n3.count)

        // Unchanged unread count does NOT re-emit
        val snap3 = mapOf("g-12" to TailscaleNoticeSnapshot("Running", 2))
        assertTrue(TailscaleNotificationWatcher.computeNotices(snap3, listOf(epRunningFiles)).isEmpty())

        // New file increases count -> re-emits with updated count
        val epMoreFiles = epRunningFiles.copy(unreadFileCount = 3)
        val notices4 = TailscaleNotificationWatcher.computeNotices(snap3, listOf(epMoreFiles))
        assertEquals(1, notices4.size)
        assertEquals(3, (notices4[0] as TailscaleNotice.FilesReceived).count)
    }
}
