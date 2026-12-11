package io.github.respawnedguy.familyapp.sync

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.AtomicInt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Real sockets on the loopback interface of the simulator; same rules as TcpTransportTest on Android. */
class IosTcpTransportTest {
    private val transport = IosTcpTransport()

    @AfterTest
    fun stop() = transport.stopServer()

    private fun echoServer(): Int = transport.startServer(0) { channel ->
        while (true) {
            val frame = runCatching { channel.receive() }.getOrNull() ?: break
            channel.send(frame)
        }
    }

    @Test
    fun framesTravelBothWays(): Unit = runBlocking {
        val port = echoServer()
        assertTrue(port > 0)
        val channel = transport.connect("127.0.0.1:$port", 2_000, 5_000)
        channel.send("Hallo".encodeToByteArray())
        assertEquals("Hallo", channel.receive().decodeToString())
        // Empty and larger frames (after the two pre-auth frames).
        channel.send(ByteArray(0))
        assertEquals(0, channel.receive().size)
        val big = ByteArray(300_000) { it.toByte() }
        channel.send(big)
        assertContentEquals(big, channel.receive())
        channel.close()
    }

    @Test
    fun hugeFirstFrameIsRefusedBeforeAuthentication(): Unit = runBlocking {
        val port = echoServer()
        val channel = transport.connect("127.0.0.1:$port", 2_000, 5_000)
        channel.send(ByteArray(IosTcpTransport.PRE_AUTH_FRAME_BYTES + 1))
        // The server drops the connection instead of echoing.
        assertFailsWith<SyncIoException> { channel.receive() }
        channel.close()
    }

    @Test
    fun aFailingConnectionDoesNotStopTheServer(): Unit = runBlocking {
        val port = transport.startServer(0) { channel ->
            val frame = channel.receive()
            if (frame.decodeToString() == "boom") error("handler failed")
            channel.send(frame)
        }
        val first = transport.connect("127.0.0.1:$port", 2_000, 5_000)
        first.send("boom".encodeToByteArray())
        assertFailsWith<SyncIoException> { first.receive() }
        first.close()
        val second = transport.connect("127.0.0.1:$port", 2_000, 5_000)
        second.send("ok".encodeToByteArray())
        assertEquals("ok", second.receive().decodeToString())
        second.close()
    }

    /** NE-9: stopping must not leave a silent peer holding its slot until the 10 s read timeout. */
    @Test
    fun stoppingTheServerEndsOpenConnectionsAtOnce(): Unit = runBlocking {
        val entered = AtomicInt(0)
        val ended = AtomicInt(0)
        val port = transport.startServer(0) { channel ->
            entered.value = 1
            try {
                channel.receive()
            } finally {
                ended.value = 1
            }
        }
        val client = transport.connect("127.0.0.1:$port", 2_000, 5_000)
        assertTrue(waitUntil { entered.value == 1 }, "server never took the connection")
        transport.stopServer()
        assertTrue(waitUntil { ended.value == 1 }, "the open connection kept reading after stop")
        client.close()
    }

    private suspend fun waitUntil(condition: () -> Boolean): Boolean {
        repeat(WAIT_STEPS) {
            if (condition()) return true
            delay(WAIT_STEP_MS)
        }
        return condition()
    }

    @Test
    fun takenPortFallsBackToAFreeOne() {
        val first = echoServer()
        val other = IosTcpTransport()
        try {
            val second = other.startServer(first) { }
            assertTrue(second > 0 && second != first)
        } finally {
            other.stopServer()
        }
    }

    @Test
    fun unreachableAddressFailsQuickly(): Unit = runBlocking {
        assertFailsWith<SyncIoException> { transport.connect("127.0.0.1:1", 1_000, 1_000) }
        assertFailsWith<SyncIoException> { transport.connect("ohne-port", 1_000, 1_000) }
    }

    @Test
    fun tailscaleAddressesAreRecognised() {
        assertTrue(IosTcpTransport.isTailscale("100.101.1.2"))
        assertEquals(false, IosTcpTransport.isTailscale("192.168.1.2"))
    }

    private companion object {
        const val WAIT_STEPS = 40
        const val WAIT_STEP_MS = 50L
    }
}
