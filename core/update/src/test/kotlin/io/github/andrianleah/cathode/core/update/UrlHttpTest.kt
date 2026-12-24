package io.github.andrianleah.cathode.core.update

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real connection, against a socket of this computer. */
class UrlHttpTest {
    private val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
    private val requests = mutableListOf<List<String>>()
    private val open = mutableListOf<Socket>()

    @After
    fun close() {
        server.close()
        open.forEach { it.close() }
    }

    /** Answers one request after another with [replies]; null is a server that says nothing. */
    private fun serve(vararg replies: String?) {
        thread(isDaemon = true) {
            for (reply in replies) {
                val socket = runCatching { server.accept() }.getOrNull() ?: return@thread
                open += socket
                val lines = socket.getInputStream().bufferedReader().lineSequence().takeWhile { it.isNotEmpty() }.toList()
                synchronized(requests) { requests += lines }
                if (reply != null) {
                    socket.getOutputStream().write(reply.toByteArray())
                    socket.close()
                }
            }
        }
    }

    private fun reply(status: String, body: String = "", header: String = "") =
        "HTTP/1.1 $status\r\n${header}Content-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"

    private val url get() = "http://127.0.0.1:${server.localPort}/a"

    @Test
    fun itSendsTheHeadersAndGivesTheCodeAndTheBody() {
        serve(reply("200 OK", "hello"))
        UrlHttp().get(url, mapOf("User-Agent" to "Cathode/1.0.0")).use {
            assertEquals(200, it.code)
            assertEquals("hello", it.body.readBytes().decodeToString())
        }
        assertTrue(requests.single().toString(), "User-Agent: Cathode/1.0.0" in requests.single())
    }

    /** As GitHub's address of an asset does. */
    @Test
    fun itFollowsARedirectToAnotherHost() {
        serve(reply("302 Found", header = "Location: http://localhost:${server.localPort}/b\r\n"), reply("200 OK", "the file"))
        UrlHttp().get(url, emptyMap()).use { assertEquals("the file", it.body.readBytes().decodeToString()) }
        assertTrue(requests.last().toString(), requests.last().first().startsWith("GET /b "))
    }

    @Test
    fun anErrorCodeComesWithAnEmptyBody() {
        serve(reply("404 Not Found", "nothing here"))
        UrlHttp().get(url, emptyMap()).use {
            assertEquals(404, it.code)
            assertEquals(0, it.body.readBytes().size)
        }
    }

    @Test
    fun aSilentServerIsGivenUp() {
        serve(null)
        assertThrows(IOException::class.java) { UrlHttp(connectMillis = 1_000, readMillis = 200).get(url, emptyMap()) }
    }
}
