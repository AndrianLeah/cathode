package io.github.andrianleah.cathode.core.report

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What an error says of itself stays only where Android writes it about code alone. */
class SentencesTest {
    private fun stays(message: String) = assertEquals(message, sentence(message))

    @Test
    fun `a null reference says which method or field`() {
        stays("Attempt to invoke virtual method 'java.lang.String com.example.Card.title()' on a null object reference")
        stays("Attempt to invoke interface method 'void java.util.List.add(int, java.lang.Object[])' on a null object reference")
        stays("Attempt to read from field 'int com.example.Card\$Look.width' on a null object reference")
        stays("Attempt to write to field 'long[] com.example.Card.times' on a null object reference")
        stays("Attempt to get length of null array")
        stays("Attempt to read from null array")
    }

    @Test
    fun `a null reference in newer Android also says where`() = stays(
        "Attempt to read from field 'int com.example.Card.width' on a null object reference in method 'void com.example.Row.draw(float)'",
    )

    @Test
    fun `an index says which, and of how many`() {
        stays("Index: 5, Size: 3")
        stays("Index 5 out of bounds for length 3")
        stays("length=3; index=5")
        stays("length=3; index=-1")
        stays("fromIndex: 4 > toIndex: 2")
        stays("toIndex = 9")
    }

    @Test
    fun `a class that is another says which two`() {
        stays("java.lang.Integer cannot be cast to java.lang.String")
        stays("com.example.Card\$Look cannot be cast to kotlin.jvm.functions.Function0")
    }

    @Test
    fun `no memory left says how much was asked for`() {
        stays("Failed to allocate a 8294412 byte allocation with 2097152 free bytes and 3MB until OOM")
        stays(
            "Failed to allocate a 24 byte allocation with 1048 free bytes and 1048B until OOM, target footprint 201326592, " +
                "growth limit 201326592",
        )
        stays("pthread_create (1040KB stack) failed: Try again")
    }

    @Test
    fun `what Kotlin says of its own names stays`() {
        stays("lateinit property player has not been initialized")
        stays("Parameter specified as non-null is null: method com.example.Card.show, parameter title")
    }

    @Test
    fun `a missing method says which, without the folder it looked in`() = assertEquals(
        "No virtual method show(I)V in class Lcom/example/Card; or its super classes",
        sentence(
            "No virtual method show(I)V in class Lcom/example/Card; or its super classes (declaration of 'com.example.Card' " +
                "appears in /data/app/~~aGVsbG8=/io.example-d29ybGQ=/base.apk!classes2.dex)",
        ),
    )

    @Test
    fun `whatever may hold a title, a name or an address goes`() {
        val anybodys = listOf(
            "Key \"Ten hours on an empty beach\" was already used. If you are using LazyColumn/Row please make sure you provide a unique key for each item.",
            "Key \"qX3_9f-Lk2A\" was already used",
            "No value for «Une nuit d'orage»",
            "“Meteor shower, all night” is not a number",
            "「流星群」は見つかりません",
            "For input string: \"1.234 visualizzazioni\"",
            "Unable to resolve host \"service.example\": No address associated with hostname",
            "https://service.example/watch?token=abc123&id=qX3_9f-Lk2A",
            "Expected BEGIN_OBJECT but was STRING at line 1 column 1 path \$.items[0].title",
            "{\"account\":\"maya@example.com\"}",
            "/data/user/0/io.example/cache/qX3_9f-Lk2A.jpg: open failed: ENOENT (No such file or directory)",
            "maya@example.com",
            "Player is accessed on the wrong thread",
            "",
        )
        anybodys.forEach { assertNull(sentence(it), it) }
        assertNull(sentence(null))
    }

    @Test
    fun `one that begins as it may, and goes on, goes`() {
        assertNull(sentence("Index: 5, Size: 3 in Ten hours on an empty beach"))
        assertNull(sentence("Attempt to get length of null array\nTen hours on an empty beach"))
        assertNull(sentence("Ten hours on an empty beach: Index: 5, Size: 3"))
        assertNull(sentence("Attempt to invoke virtual method 'ten hours on an empty beach' on a null object reference"))
        assertNull(sentence("lateinit property on an empty beach has not been initialized"))
        assertNull(sentence("beach cannot be cast to rain"))
        assertNull(sentence("Index: 123456789012, Size: 3"))
    }
}
