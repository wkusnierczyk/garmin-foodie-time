package foodietime

import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

/**
 * Answers the watch: Garmin Connect makes the face's request on this phone, to 127.0.0.1 (design/DESIGN.md
 * section 4, option B). One address, `GET /list`.
 *
 * It listens on the loopback address alone, so nothing outside the phone can reach it. Another app on
 * the phone can, as for any such server. A web page cannot: a page's own address in `Host` is
 * refused, and without a CORS header the browser keeps an answer to 127.0.0.1 from it.
 *
 * @param list the payload, or null when there is none yet
 * @param onServed called with each answer's status, from a thread of the server's
 * @param timeout milliseconds a client has for its request and its answer
 */
class ListServer(
    private val port: Int = PORT,
    private val list: () -> String?,
    private val onServed: (Int) -> Unit = {},
    private val timeout: Long = TIMEOUT,
) {
    private var socket: ServerSocket? = null
    private var accepting: Thread? = null

    /** The port listened on, for a server started on port 0. */
    val boundPort: Int get() = socket?.localPort ?: -1

    /** Throws [IOException] when the port is taken. */
    @Synchronized
    fun start() {
        check(socket == null) { "started twice" }
        val server = ServerSocket()
        try {
            // A restart must not wait for the last run's connections to time out.
            server.reuseAddress = true
            server.bind(InetSocketAddress(InetAddress.getByName(HOST), port), BACKLOG)
        } catch (e: IOException) {
            server.close()
            throw e
        }
        socket = server
        accepting = Thread({ accept(server) }, "list-server").apply { isDaemon = true; start() }
    }

    /** The port is free again when this returns: Linux keeps it until the thread waiting on it has woken. */
    @Synchronized
    fun stop() {
        socket?.close()
        socket = null
        accepting?.join(LONGEST_STOP)
        accepting = null
    }

    private fun accept(server: ServerSocket) {
        val workers = Executors.newFixedThreadPool(WORKERS) { Thread(it, "list-answer").apply { isDaemon = true } }
        val clock = Executors.newSingleThreadScheduledExecutor { Thread(it, "list-timeout").apply { isDaemon = true } }
        try {
            while (!server.isClosed) {
                val client =
                    try {
                        server.accept()
                    } catch (_: IOException) {
                        // Closed, or out of file descriptors: the loop's condition tells which.
                        if (!server.isClosed) Thread.sleep(100)
                        continue
                    }
                workers.execute {
                    try {
                        // A client that sends a byte at a time would outlast any read timeout. From here and not
                        // from the connection, or the watch would pay for those before it in the queue.
                        clock.schedule({ client.closeQuietly() }, timeout, TimeUnit.MILLISECONDS)
                        answer(client)
                    } catch (_: RejectedExecutionException) {
                        // Stopped while this one was waiting.
                        client.closeQuietly()
                    }
                }
            }
        } finally {
            workers.shutdown()
            // The time limits already running still end, so no client holds a thread for good.
            clock.shutdown()
        }
    }

    private fun answer(client: Socket) {
        val status =
            try {
                client.use {
                    val (status, body) = respond(head(it.getInputStream()))
                    val bytes = body.encodeToByteArray()
                    val type = if (status == 200) "application/json" else "text/plain"
                    val head =
                        "HTTP/1.1 $status ${REASONS[status]}\r\nContent-Type: $type; charset=utf-8\r\n" +
                            "Content-Length: ${bytes.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
                    it.getOutputStream().apply {
                        write(head.encodeToByteArray() + bytes)
                        flush()
                    }
                    status
                }
            } catch (_: IOException) {
                // Hung up before the answer: there is nobody to tell.
                return
            }
        onServed(status)
    }

    private fun respond(head: List<String>?): Pair<Int, String> {
        val request = head?.firstOrNull()?.split(' ')
        if (request == null || request.size != 3 || !request[2].startsWith("HTTP/1.")) return 400 to "Not a request."
        val host = head.drop(1).firstOrNull { it.startsWith("host:", ignoreCase = true) }?.substringAfter(':')?.trim()
        if (host != null && host.substringBefore(':').lowercase() !in HOSTS) return 403 to "Not this host."
        if (request[1].substringBefore('?') != PATH) return 404 to "Only $PATH is here."
        if (request[0] != "GET") return 405 to "Only GET."
        return list()?.let { 200 to it } ?: (503 to "No list yet.")
    }

    /** The request's line and headers, or null when they do not end within [LONGEST_HEAD] bytes. */
    private fun head(input: InputStream): List<String>? {
        val bytes = StringBuilder()
        while (bytes.length < LONGEST_HEAD) {
            val next = input.read()
            if (next < 0) return null
            bytes.append(next.toChar())
            if (bytes.endsWith("\r\n\r\n") || bytes.endsWith("\n\n")) return bytes.trim().lines()
        }
        return null
    }

    private fun Socket.closeQuietly() {
        try {
            close()
        } catch (_: IOException) {
            // It is being given up on.
        }
    }

    companion object {
        /** The face asks here: `ListService.URL` in source/ListService.mc. */
        const val HOST = "127.0.0.1"
        const val PORT = 17590
        const val PATH = "/list"
        private val HOSTS = setOf(HOST, "localhost")
        private val REASONS =
            mapOf(
                200 to "OK",
                400 to "Bad Request",
                403 to "Forbidden",
                404 to "Not Found",
                405 to "Method Not Allowed",
                503 to "Service Unavailable",
            )
        private const val BACKLOG = 8
        private const val WORKERS = 4
        const val TIMEOUT = 5000L
        private const val LONGEST_STOP = 1000L
        private const val LONGEST_HEAD = 8192
    }
}
