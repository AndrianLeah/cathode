package io.github.andrianleah.cathode.core.update

/** A connection that answers what a test says, and keeps what it was asked: nothing leaves the computer. */
internal class FakeHttp(var code: Int = 200, var body: () -> java.io.InputStream = { "".byteInputStream() }) : Http {
    val asked = mutableListOf<Pair<String, Map<String, String>>>()
    var closed = 0

    override fun get(url: String, headers: Map<String, String>): HttpReply {
        asked += url to headers
        return HttpReply(code, body()) { closed++ }
    }
}
