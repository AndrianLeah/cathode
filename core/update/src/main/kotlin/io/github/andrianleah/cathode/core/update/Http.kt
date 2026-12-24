package io.github.andrianleah.cathode.core.update

import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** One GET, redirects followed. Behind it the tests answer, and nothing leaves the computer. */
fun interface Http {
    @Throws(IOException::class)
    fun get(url: String, headers: Map<String, String>): HttpReply
}

/** A status code and, for a success, what came with it; [close] lets go of the connection. */
class HttpReply(val code: Int, val body: InputStream, private val release: () -> Unit = {}) : Closeable {
    override fun close() = release()
}

/**
 * Android's own `HttpURLConnection`, which follows a redirect to another host as long as it stays https: GitHub's
 * address of an asset does that. A server that says nothing for [readMillis] is given up.
 */
class UrlHttp(private val connectMillis: Int = 15_000, private val readMillis: Int = 30_000) : Http {
    override fun get(url: String, headers: Map<String, String>): HttpReply {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = connectMillis
            connection.readTimeout = readMillis
            headers.forEach(connection::setRequestProperty)
            val code = connection.responseCode
            val body = if (code in 200..299) connection.inputStream else ByteArrayInputStream(ByteArray(0))
            return HttpReply(code, body, connection::disconnect)
        } catch (e: IOException) {
            connection.disconnect()
            throw e
        }
    }
}
