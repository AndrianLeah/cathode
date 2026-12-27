package io.github.andrianleah.cathode.core.report

import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The report as whoever sends it reads it. */
class ReportTextTest {
    private val language = Locale.getDefault()

    @AfterTest fun asItWas() = Locale.setDefault(language)

    @Test
    fun `an error comes after the facts`() = assertEquals(
        """
        Cathode 0.3.0
        TV: Amazon AFTKA, Android 9, 32-bit
        Memory: 214 MB free of 1.9 GB
        Page: Home, 13 s after the start
        When: 27 Dec 2026, 08:16

        java.lang.IllegalStateException
        at com.example.Card.draw:12
        """.trimIndent(),
        reportOf(FACTS, Trace(listOf("java.lang.IllegalStateException", "at com.example.Card.draw:12"))),
    )

    @Test
    fun `without one the facts are all`() = assertEquals(
        """
        Cathode 0.3.0
        TV: Amazon AFTKA, Android 9, 32-bit
        Memory: 214 MB free of 1.9 GB
        When: 27 Dec 2026, 08:16
        Last time: stopped on Home, no error found
        """.trimIndent(),
        reportOf(FACTS.copy(page = null, secondsIn = null, lastTime = "stopped on Home, no error found"), trace = null),
    )

    @Test
    fun `it is in English on a TV in any language`() {
        for (tag in listOf("ar-EG", "it-IT", "ja-JP", "fa-IR")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            val lines = reportOf(FACTS, trace = null).lines()
            assertEquals("Memory: 214 MB free of 1.9 GB", lines[2], tag)
            assertEquals("When: 27 Dec 2026, 08:16", lines[4], tag)
        }
    }

    @Test
    fun `how long it had run is said in what one counts in`() {
        fun page(page: String?, seconds: Int) = reportOf(FACTS.copy(page = page, secondsIn = seconds), trace = null).lines()[3]
        assertEquals("Page: Player, 119 s after the start", page("Player", 119))
        assertEquals("Page: Player, 2 min after the start", page("Player", 120))
        assertEquals("Page: Player, 119 min after the start", page("Player", 7199))
        assertEquals("Page: Player, 2 h after the start", page("Player", 7200))
        assertEquals("Page: none yet, 0 s after the start", page(null, 0))
    }

    @Test
    fun `a maker's name with a line break in it stays on its line`() =
        assertEquals("TV: Some TV, Android 9, 32-bit", reportOf(FACTS.copy(tv = " Some\n TV\t"), trace = null).lines()[1])

    @Test
    fun `a line has no more letters than the page shows`() {
        val long = "at libplayer.so " + "a".repeat(300)
        assertEquals(long.take(200), reportOf(FACTS, Trace(listOf("SIGSEGV", long))).lines().last())
    }

    /** An issue is public, and Cathode names the service nowhere. The name is in pieces here too. */
    @Test
    fun `the engine's classes go without the name of the video service`() {
        val named = listOf(
            "com.example.${"you" + "tube"}api.Error", "at com.example.${"you" + "tube"}api.${"You" + "Tube"}ServiceManager.get:12",
            "wrapped in com.example.${"You" + "tube"}Error",
        )
        assertEquals(
            listOf("com.example.theserviceapi.Error", "at com.example.theserviceapi.TheServiceServiceManager.get:12", "wrapped in com.example.TheserviceError"),
            reportOf(FACTS, Trace(named)).lines().drop(6),
        )
    }

    @Test
    fun `lines that go, go from the middle, and are counted`() {
        val trace = Trace(listOf("java.lang.Error") + (1..11).map { "at com.example.Card.draw:$it" })
        fun kept(count: Int) = reportOf(FACTS, trace, count).lines().drop(6)
        assertEquals(trace.lines, kept(12))
        assertEquals(trace.lines.take(6) + "… 4 more lines" + trace.lines.takeLast(2), kept(8))
        assertEquals(listOf("java.lang.Error", "… 11 more lines"), kept(1))
        assertEquals(trace.lines.take(9) + "… 1 more line" + trace.lines.takeLast(2), kept(11))
    }
}

internal val FACTS = Facts(
    version = "0.3.0", tv = "Amazon AFTKA", android = "9", bits = 32, freeMb = 214, totalMb = 1946,
    page = "Home", secondsIn = 13, at = LocalDateTime.of(2026, 12, 27, 8, 16), lastTime = null,
)
