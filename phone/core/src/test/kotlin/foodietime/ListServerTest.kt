package foodietime

import java.io.IOException
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ListServerTest {
    private var list: String? = """{"v":1,"n":"Röstwerk"}"""
    private val served = CopyOnWriteArrayList<Int>()
    private val server = ListServer(0, { list }, { served += it }).apply { start() }

    @AfterTest
    fun stop() = server.stop()

    private fun send(text: String): String =
        Socket("127.0.0.1", server.boundPort).use {
            it.getOutputStream().write(text.encodeToByteArray())
            it.getInputStream().readBytes().decodeToString()
        }

    private fun get(path: String = "/list", host: String? = "127.0.0.1:17590", method: String = "GET") =
        send("$method $path HTTP/1.1\r\n" + host?.let { "Host: $it\r\n" }.orEmpty() + "\r\n")

    private fun status(answer: String) = answer.substringAfter(' ').substringBefore(' ').toInt()

    @Test
    fun `the list, with its length in bytes`() {
        val answer = get()
        assertTrue(answer.startsWith("HTTP/1.1 200 OK\r\n"))
        assertTrue("Content-Type: application/json; charset=utf-8\r\n" in answer)
        assertTrue("Content-Length: ${list!!.encodeToByteArray().size}\r\n" in answer)
        assertEquals(list, answer.substringAfter("\r\n\r\n"))
    }

    @Test
    fun `what is not a request for the list`() {
        assertEquals(404, status(get("/")))
        assertEquals(405, status(get(method = "POST")))
        assertEquals(403, status(get(host = "evil.example:17590")))
        assertEquals(400, status(send("hello\r\n\r\n")))
        assertEquals(400, status(send("GET /list HTTP/1.1\r\nX: ".padEnd(8192, 'y'))), "a head without an end")
        assertEquals(200, status(get("/list?a=b", host = null)))
        assertEquals(200, status(get(host = "localhost")))
    }

    @Test
    fun `no list yet`() {
        list = null
        assertEquals(503, status(get()))
    }

    @Test
    fun `clients that say nothing do not keep the watch waiting`() {
        val silent = List(3) { Socket("127.0.0.1", server.boundPort) }
        assertEquals(200, status(get()))
        silent.forEach { it.close() }
        assertEquals(200, status(get()))
    }

    @Test
    fun `not to be reached from outside the phone`() {
        val outside =
            NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }.firstOrNull {
                !it.isLoopbackAddress && it.address.size == 4
            } ?: return
        // With a time limit: a firewall may drop the attempt without a word.
        assertFailsWith<IOException> { Socket().use { it.connect(InetSocketAddress(outside, server.boundPort), 500) } }
    }

    @Test
    fun `a taken port is an error, and free again after a stop`() {
        val port = server.boundPort
        assertFailsWith<IOException> { ListServer(port, { null }).start() }
        get()
        server.stop()
        val again = ListServer(port, { null })
        again.start()
        again.stop()
    }

    @Test
    fun `each answer is told`() {
        get()
        get("/nothing")
        val until = System.nanoTime() + 2_000_000_000
        while (served.size < 2 && System.nanoTime() < until) Thread.sleep(5)
        assertEquals(listOf(200, 404), served)
    }
}
