package io.github.respawnedguy.familyapp.sync

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSLock
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.darwin.inet_ntop
import platform.posix.AF_INET
import platform.posix.EINPROGRESS
import platform.posix.F_GETFL
import platform.posix.F_SETFL
import platform.posix.IFF_LOOPBACK
import platform.posix.IFF_UP
import platform.posix.INET_ADDRSTRLEN
import platform.posix.IPPROTO_TCP
import platform.posix.O_NONBLOCK
import platform.posix.POLLIN
import platform.posix.POLLOUT
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_ERROR
import platform.posix.SO_NOSIGPIPE
import platform.posix.SO_RCVTIMEO
import platform.posix.SO_REUSEADDR
import platform.posix.SO_SNDTIMEO
import platform.posix.accept
import platform.posix.addrinfo
import platform.posix.bind
import platform.posix.close
import platform.posix.connect
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.freeaddrinfo
import platform.posix.getaddrinfo
import platform.posix.getsockname
import platform.posix.getsockopt
import platform.posix.listen
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.sockaddr
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.timeval
import kotlin.concurrent.AtomicInt

/**
 * Direct TCP connections on iOS (ADR 0003), the same wire format and limits as TcpTransport on
 * Android: frames with a 4-byte big-endian length, small frames and a short timeout until the
 * other side has passed the handshake, at most [maxConnections] at once (threat model NE-3, NE-4).
 * Plain BSD sockets, which iOS allows in the foreground; the app stops the server when it leaves
 * the screen, because iOS does not let a background app listen.
 */
@OptIn(ExperimentalForeignApi::class)
class IosTcpTransport(
    private val maxFrameBytes: Int = MAX_FRAME_BYTES,
    private val maxConnections: Int = MAX_CONNECTIONS,
    private val preAuthTimeoutMs: Int = PRE_AUTH_TIMEOUT_MS,
) : SyncTransport {
    private val lock = NSLock()
    private var serverFd = -1
    private var serverPort = 0
    private var scope: CoroutineScope? = null
    private val open = AtomicInt(0)
    private val active = mutableSetOf<PosixChannel>() // guarded by lock

    override fun startServer(port: Int, handler: suspend (FrameChannel) -> Unit): Int = locked {
        if (serverFd >= 0) return@locked serverPort
        // The preferred port is taken: any free one, peers learn it in the hello.
        val fd = Sockets.listenOn(port) ?: Sockets.listenOn(0) ?: throw SyncIoException("Kein freier Port")
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serverFd = fd
        serverPort = Sockets.boundPort(fd)
        scope = s
        s.launch { acceptLoop(fd, handler) }
        serverPort
    }

    /**
     * Runs until [stopServer] cancels the scope and then closes the listening socket itself, so
     * the descriptor is never closed while this loop may still poll or accept on it.
     */
    private fun CoroutineScope.acceptLoop(fd: Int, handler: suspend (FrameChannel) -> Unit) {
        try {
            while (isActive) {
                // poll with a short timeout instead of a blocking accept: close() does not wake accept on Darwin.
                val client = if (Sockets.waitFor(fd, POLLIN, ACCEPT_POLL_MS)) accept(fd, null, null) else -1
                when {
                    client < 0 -> Unit
                    open.incrementAndGet() > maxConnections -> {
                        open.decrementAndGet()
                        close(client)
                    }
                    else -> serveLater(client, handler)
                }
            }
        } finally {
            close(fd)
        }
    }

    /** A stop before the connection's coroutine started must still close it and free its slot. */
    private fun CoroutineScope.serveLater(client: Int, handler: suspend (FrameChannel) -> Unit) {
        val started = AtomicInt(0)
        launch {
            started.value = 1
            serve(client, handler)
        }.invokeOnCompletion {
            if (started.value == 0) {
                close(client)
                open.decrementAndGet()
            }
        }
    }

    /** One failing connection never ends the server: errors stay with that connection. */
    private suspend fun serve(client: Int, handler: suspend (FrameChannel) -> Unit) {
        var channel: PosixChannel? = null
        try {
            Sockets.prepare(client)
            channel = PosixChannel(client, maxFrameBytes, SERVER_READ_TIMEOUT_MS, preAuthTimeoutMs)
            val stopped = locked {
                active += channel
                !currentCoroutineContext().isActive // stopServer already ran its round over [active]
            }
            if (stopped) channel.interrupt()
            handler(channel)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // The connection is dropped; the other side retries in its next round.
        } finally {
            // Out of the set before closing, so stopServer never shuts down a reused descriptor.
            if (channel != null) locked { active -= channel }
            if (channel != null) channel.close() else close(client)
            open.decrementAndGet()
        }
    }

    /**
     * Cancelling does not wake a blocking recv, so open connections are shut down as well: their
     * reads end at once and free the slot instead of waiting for the read timeout.
     */
    override fun stopServer() = locked {
        scope?.cancel() // the accept loop closes the listening socket when it ends
        active.forEach { it.interrupt() }
        serverFd = -1
        serverPort = 0
        scope = null
    }

    override suspend fun connect(address: String, connectTimeoutMs: Int, readTimeoutMs: Int): FrameChannel =
        withContext(Dispatchers.IO) {
            val host = address.substringBeforeLast(':')
            val port = address.substringAfterLast(':').toIntOrNull()
                ?: throw SyncIoException("Adresse ohne Port: $address")
            val fd = Sockets.connectTo(host, port, connectTimeoutMs)
            Sockets.prepare(fd)
            PosixChannel(fd, maxFrameBytes, readTimeoutMs, readTimeoutMs)
        }

    override fun localAddresses(): List<String> = SocketIo.ipv4Addresses()
        .filter { !it.startsWith("127.") && !it.startsWith("169.254.") }
        .distinct()
        .sortedBy { if (isTailscale(it)) 1 else 0 } // LAN first: faster at home

    private inline fun <T> locked(block: () -> T): T {
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }

    /** Same pre-auth rule as on Android: see TcpTransport.SocketChannel. */
    private class PosixChannel(
        private val fd: Int,
        private val maxFrameBytes: Int,
        private val readTimeoutMs: Int,
        preAuthTimeoutMs: Int,
    ) : FrameChannel {
        private var received = 0
        private var closed = false

        init {
            Sockets.setReadTimeout(fd, minOf(preAuthTimeoutMs, readTimeoutMs))
        }

        override suspend fun send(frame: ByteArray) = withContext(Dispatchers.IO) {
            // 4-byte big-endian length, like DataOutputStream.writeInt on Android.
            val header = ByteArray(HEADER_BYTES) { i -> (frame.size ushr (BITS * (HEADER_BYTES - 1 - i))).toByte() }
            SocketIo.writeAll(fd, header + frame)
        }

        override suspend fun receive(): ByteArray = withContext(Dispatchers.IO) {
            val size = SocketIo.readFully(fd, HEADER_BYTES).fold(0) { acc, b -> (acc shl BITS) or (b.toInt() and BYTE) }
            val limit = if (received < PRE_AUTH_FRAMES) PRE_AUTH_FRAME_BYTES else maxFrameBytes
            if (size !in 0..limit) throw SyncIoException("Ungültige Nachrichtengröße $size")
            SocketIo.readFully(fd, size).also {
                if (++received == PRE_AUTH_FRAMES) Sockets.setReadTimeout(fd, readTimeoutMs)
            }
        }

        /** Wakes a blocked read or write; [close] still releases the descriptor. */
        fun interrupt() {
            if (!closed) platform.posix.shutdown(fd, platform.posix.SHUT_RDWR)
        }

        override fun close() {
            if (closed) return
            closed = true
            platform.posix.shutdown(fd, platform.posix.SHUT_RDWR)
            close(fd)
        }
    }

    companion object {
        const val MAX_FRAME_BYTES = 32 * 1024 * 1024
        const val SERVER_READ_TIMEOUT_MS = 200_000
        const val PRE_AUTH_TIMEOUT_MS = 10_000
        const val PRE_AUTH_FRAMES = 2
        const val PRE_AUTH_FRAME_BYTES = 64 * 1024
        const val MAX_CONNECTIONS = 8
        private const val ACCEPT_POLL_MS = 500
        private const val HEADER_BYTES = 4
        private const val BYTE = 0xFF
        private const val BITS = 8

        private const val IPV4_PARTS = 4
        private const val TAILSCALE_FIRST = 100
        private const val TAILSCALE_SECOND_MIN = 64
        private const val TAILSCALE_SECOND_MAX = 127

        /** Tailscale hands out addresses from 100.64.0.0/10 (carrier-grade NAT range). */
        fun isTailscale(ip: String): Boolean {
            val parts = ip.split('.').mapNotNull { it.toIntOrNull() }
            return parts.size == IPV4_PARTS && parts[0] == TAILSCALE_FIRST &&
                parts[1] in TAILSCALE_SECOND_MIN..TAILSCALE_SECOND_MAX
        }
    }
}

/** Network errors on iOS; the sync code treats every exception of a connection as "not reachable". */
class SyncIoException(message: String) : Exception(message)

/** The BSD socket calls, kept apart from the frame logic. */
@OptIn(ExperimentalForeignApi::class)
private object Sockets {
    private const val BACKLOG = 8
    private const val MS_PER_S = 1000
    private const val US_PER_MS = 1000
    private const val BYTE_MASK = 0xFF
    private const val BITS = 8

    /** Port in network byte order; every iOS device is little endian. */
    private fun toNetwork(port: Int): UShort =
        (((port and BYTE_MASK) shl BITS) or ((port shr BITS) and BYTE_MASK)).toUShort()

    private fun fromNetwork(port: UShort): Int = toNetwork(port.toInt()).toInt()

    fun listenOn(port: Int): Int? = memScoped {
        val fd = socket(AF_INET, SOCK_STREAM, 0)
        if (fd < 0) return@memScoped null
        val one = alloc<kotlinx.cinterop.IntVar>().apply { value = 1 }
        setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, one.ptr, sizeOf<kotlinx.cinterop.IntVar>().convert())
        val addr = alloc<sockaddr_in>()
        addr.sin_len = sizeOf<sockaddr_in>().convert()
        addr.sin_family = AF_INET.convert()
        addr.sin_port = toNetwork(port)
        addr.sin_addr.s_addr = 0u // INADDR_ANY
        val ok = bind(fd, addr.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()) == 0 && listen(fd, BACKLOG) == 0
        if (ok) fd else null.also { close(fd) }
    }

    fun boundPort(fd: Int): Int = memScoped {
        val addr = alloc<sockaddr_in>()
        val len = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
        getsockname(fd, addr.ptr.reinterpret(), len.ptr)
        fromNetwork(addr.sin_port)
    }

    /** True if [fd] is ready for [events] within [timeoutMs]. */
    fun waitFor(fd: Int, events: Int, timeoutMs: Int): Boolean = memScoped {
        val p = alloc<pollfd>()
        p.fd = fd
        p.events = events.convert()
        poll(p.ptr, 1u, timeoutMs) > 0
    }

    /** No SIGPIPE when the other side is gone (it would end the whole app), and a send timeout. */
    fun prepare(fd: Int) = memScoped {
        val one = alloc<kotlinx.cinterop.IntVar>().apply { value = 1 }
        setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, one.ptr, sizeOf<kotlinx.cinterop.IntVar>().convert())
        setTimeout(fd, SO_SNDTIMEO, IosTcpTransport.SERVER_READ_TIMEOUT_MS)
        Unit
    }

    fun setReadTimeout(fd: Int, ms: Int) = setTimeout(fd, SO_RCVTIMEO, ms)

    private fun setTimeout(fd: Int, option: Int, ms: Int) = memScoped {
        val tv = alloc<timeval>()
        tv.tv_sec = (ms / MS_PER_S).convert()
        tv.tv_usec = ((ms % MS_PER_S) * US_PER_MS).convert()
        setsockopt(fd, SOL_SOCKET, option, tv.ptr, sizeOf<timeval>().convert())
        Unit
    }

    fun connectTo(host: String, port: Int, timeoutMs: Int): Int = memScoped {
        val hints = alloc<addrinfo>()
        hints.ai_family = AF_INET
        hints.ai_socktype = SOCK_STREAM
        hints.ai_protocol = IPPROTO_TCP
        val result = allocPointerTo<addrinfo>()
        if (getaddrinfo(host, port.toString(), hints.ptr, result.ptr) != 0 || result.value == null) {
            throw SyncIoException("Adresse unbekannt: $host")
        }
        try {
            val info = result.value!!.pointed
            val fd = socket(info.ai_family, info.ai_socktype, info.ai_protocol)
            if (fd < 0) throw SyncIoException("Keine Verbindung möglich")
            val flags = fcntl(fd, F_GETFL, 0)
            fcntl(fd, F_SETFL, flags or O_NONBLOCK)
            val started = connect(fd, info.ai_addr, info.ai_addrlen)
            val connected = started == 0 ||
                (errno == EINPROGRESS && waitFor(fd, POLLOUT, timeoutMs) && socketError(fd) == 0)
            if (!connected) {
                close(fd)
                throw SyncIoException("Gerät nicht erreichbar: $host:$port")
            }
            fcntl(fd, F_SETFL, flags)
            fd
        } finally {
            freeaddrinfo(result.value)
        }
    }

    private fun socketError(fd: Int): Int = memScoped {
        val err = alloc<kotlinx.cinterop.IntVar>()
        val len = alloc<socklen_tVar>().apply { value = sizeOf<kotlinx.cinterop.IntVar>().convert() }
        if (getsockopt(fd, SOL_SOCKET, SO_ERROR, err.ptr, len.ptr) != 0) -1 else err.value
    }
}

/** Reading, writing and the device's own addresses. */
@OptIn(ExperimentalForeignApi::class)
private object SocketIo {
    fun writeAll(fd: Int, bytes: ByteArray) {
        var offset = 0
        bytes.usePinned { pinned ->
            while (offset < bytes.size) {
                val n = send(fd, pinned.addressOf(offset), (bytes.size - offset).convert(), 0)
                if (n <= 0) throw SyncIoException("Verbindung beendet")
                offset += n.toInt()
            }
        }
    }

    fun readFully(fd: Int, size: Int): ByteArray {
        val out = ByteArray(size)
        var offset = 0
        if (size == 0) return out
        out.usePinned { pinned ->
            while (offset < size) {
                val n = recv(fd, pinned.addressOf(offset), (size - offset).convert(), 0)
                if (n <= 0) throw SyncIoException(if (n == 0L) "Verbindung beendet" else "Zeitüberschreitung")
                offset += n.toInt()
            }
        }
        return out
    }

    fun ipv4Addresses(): List<String> = memScoped {
        val list = allocPointerTo<ifaddrs>()
        if (getifaddrs(list.ptr) != 0) return@memScoped emptyList()
        val out = mutableListOf<String>()
        try {
            var cur = list.value
            val text = allocArray<ByteVar>(INET_ADDRSTRLEN)
            while (cur != null) {
                val ifa = cur.pointed
                val addr: CPointer<sockaddr>? = ifa.ifa_addr
                val up = (ifa.ifa_flags.toInt() and IFF_UP) != 0 && (ifa.ifa_flags.toInt() and IFF_LOOPBACK) == 0
                if (up && addr != null && addr.pointed.sa_family.toInt() == AF_INET) {
                    val sin = addr.reinterpret<sockaddr_in>().pointed
                    val written = inet_ntop(AF_INET, sin.sin_addr.ptr, text, INET_ADDRSTRLEN.convert())
                    if (written != null) out += text.toKString()
                }
                cur = ifa.ifa_next
            }
        } finally {
            freeifaddrs(list.value)
        }
        out
    }
}
