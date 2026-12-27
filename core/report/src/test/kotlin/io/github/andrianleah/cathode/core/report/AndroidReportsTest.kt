package io.github.andrianleah.cathode.core.report

import io.github.andrianleah.cathode.core.model.Report
import java.io.File
import java.time.Instant
import java.util.TimeZone
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** Which crash a start shows, once, and what Settings has. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AndroidReportsTest {
    @get:Rule val folder = TemporaryFolder()
    private val links = ReportLinks(File("../../site/assets/report/words-1.txt").readBytes())
    private val zone = TimeZone.getDefault()

    @BeforeTest fun inItaly() = TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
    @AfterTest fun asItWas() = TimeZone.setDefault(zone)

    private val crashedAt = Instant.parse("2026-12-27T07:16:30Z").toEpochMilli()
    private val fine = LastRun(7, "0.3.0", "Home", seconds = 13, freeMb = 214, at = crashedAt, onScreen = false, trace = null)
    private val cut = fine.copy(onScreen = true)
    private fun crash(error: String = "java.lang.Error", place: String = "at com.example.Card.draw:12") =
        fine.copy(trace = Trace(listOf(error, place, "at com.example.Row.show:30")))

    private val asked = mutableListOf<LastRun>()

    /** A start after a run that went like [before]. */
    private fun TestScope.start(
        before: LastRun?,
        version: String = "0.3.0",
        background: CoroutineScope = backgroundScope,
        ending: suspend (LastRun) -> Ending = { run -> run.trace?.let { Ending.Crash(it, run.at) } ?: Ending.Unknown },
    ) = AndroidReports(
        folder = File(folder.root, "report"),
        before = before,
        version = version,
        device = { Device("Amazon AFTKA", "9", 32, freeMb = 500, totalMb = 1946) },
        endingOf = {
            asked += it
            ending(it)
        },
        links = { links },
        clock = { Instant.parse("2026-12-27T20:40:00Z").toEpochMilli() },
        background = background,
    )

    private val Report?.text get() = links.textIn(assertNotNull(this).link)!!

    @Test
    fun `a crash is shown by the next start, with what was known as it came`() = runTest {
        val reports = start(crash())
        assertTrue(reports.waiting)
        val report = reports.toShow()
        assertEquals(
            """
            Cathode 0.3.0
            TV: Amazon AFTKA, Android 9, 32-bit
            Memory: 214 MB free of 1.9 GB
            Page: Home, 13 s after the start
            When: 27 Dec 2026, 08:16

            java.lang.Error
            at com.example.Card.draw:12
            at com.example.Row.show:30
            """.trimIndent(),
            report.text,
        )
        assertEquals(Instant.ofEpochMilli(crashedAt), report?.crashedAt)
        assertEquals(report?.link, reports.last.value?.link)
    }

    @Test
    fun `a run that ended as it should is asked nothing`() = runTest {
        for (before in listOf(null, fine)) {
            val reports = start(before)
            assertFalse(reports.waiting)
            assertNull(reports.toShow())
            assertNull(reports.last.value)
        }
        assertEquals(emptyList(), asked)
    }

    @Test
    fun `once shown it isn't again, and stays for Settings`() = runTest {
        start(crash()).run { shown(toShow()!!) }
        runCurrent()
        val next = start(fine)
        assertFalse(next.waiting)
        assertNull(next.toShow())
        next.last
        runCurrent()
        assertContains(next.last.value.text, "java.lang.Error")
    }

    @Test
    fun `a start that shows none, for a cast, leaves it for the next`() = runTest {
        start(crash())
        runCurrent()
        val next = start(fine)
        assertTrue(next.waiting)
        assertContains(next.toShow().text, "java.lang.Error")
    }

    @Test
    fun `the same error in the same place isn't shown twice, but takes the other's place`() = runTest {
        start(crash("java.lang.IndexOutOfBoundsException: Index: 5, Size: 3")).run { shown(toShow()!!) }
        runCurrent()
        val again = start(crash("java.lang.IndexOutOfBoundsException: Index: 9, Size: 2"))
        assertNull(again.toShow())
        assertContains(again.last.value.text, "Index: 9")
        assertFalse(again.waiting)
    }

    @Test
    fun `another error, another place or another version is shown`() = runTest {
        start(crash()).run { shown(toShow()!!) }
        runCurrent()
        assertContains(start(crash("java.lang.IllegalStateException")).run { toShow().also { shown(it!!) } }.text, "IllegalState")
        runCurrent()
        assertContains(start(crash(place = "at com.example.Card.measure:9")).run { toShow().also { shown(it!!) } }.text, "measure")
        runCurrent()
        assertContains(start(crash().copy(version = "0.4.0"), version = "0.4.0").run { toShow().also { shown(it!!) } }.text, "Cathode 0.4.0")
        runCurrent()
        assertNull(start(crash()).toShow())
    }

    /** Every error that native code gives up on stops in the same place: who called says which it is. */
    @Test
    fun `two that stop in the same place are two when others had called it`() = runTest {
        fun abort(caller: String) = fine.copy(trace = Trace(listOf("SIGABRT", "at libc.so abort+63", caller)))
        start(abort("at libGLESv2_mtk.so 0001f3c2")).run { shown(toShow()!!) }
        runCurrent()
        assertContains(start(abort("at libwebviewchromium.so 00a1b2c3")).run { toShow().also { shown(it!!) } }.text, "webview")
        runCurrent()
        assertNull(start(abort("at libGLESv2_mtk.so 0001f3c2")).toShow())
    }

    @Test
    fun `who had called long before makes no other`() = runTest {
        fun deep(first: String) = fine.copy(trace = Trace(listOf("java.lang.Error") + (1..5).map { "at com.example.Card.draw:$it" } + first))
        start(deep("at com.example.Home.show:1")).run { shown(toShow()!!) }
        runCurrent()
        assertNull(start(deep("at com.example.Search.show:1")).toShow())
    }

    @Test
    fun `one that was shown makes way for other problems once the version changes`() = runTest {
        start(crash(), version = "0.4.0").run {
            shown(toShow()!!)
            assertNotNull(last.value, "the run that showed it still has it")
        }
        runCurrent()
        val next = start(fine.copy(version = "0.4.0"), version = "0.4.0")
        assertContains(next.now().text, "Cathode 0.4.0")
        assertNull(next.last.value)
    }

    @Test
    fun `where looking fails the start goes on without a report`() = runTest {
        val reports = start(cut) { throw SecurityException("Android says no") }
        assertNull(reports.toShow())
        assertNull(reports.last.value)
        assertContains(reports.now().text, "Cathode 0.3.0")
    }

    @Test
    fun `one from before an update says the version that crashed`() = runTest {
        assertContains(start(crash(), version = "0.4.0").toShow().text, "Cathode 0.3.0\n")
    }

    /** The report's own page may be what crashes, or what comes before it. */
    @Test
    fun `one that was about to show and never did isn't tried again`() = runTest {
        start(crash()).toShow()
        runCurrent()
        val next = start(crash("java.lang.IllegalStateException", "at com.example.ReportPage.draw:1"))
        assertNull(next.toShow())
        assertContains(next.last.value.text, "ReportPage")
        runCurrent()
        assertFalse(start(fine).waiting)
    }

    @Test
    fun `on the screen without an error it shows nothing, and says so in a report of Settings`() = runTest {
        val reports = start(cut)
        assertTrue(reports.waiting)
        assertNull(reports.toShow())
        assertNull(reports.last.value)
        assertEquals(
            """
            Cathode 0.3.0
            TV: Amazon AFTKA, Android 9, 32-bit
            Memory: 500 MB free of 1.9 GB
            When: 27 Dec 2026, 21:40
            Last time: stopped on Home, no error found
            """.trimIndent(),
            reports.now().text,
        )
        assertNull(reports.now().crashedAt)
        assertContains(start(cut.copy(page = null)).now().text, "Last time: stopped before its first page, no error found")
    }

    @Test
    fun `it says nothing of the last time after an update, or when somebody closed it`() = runTest {
        assertFalse("Last time" in start(cut, version = "0.4.0").now().text)
        assertFalse("Last time" in start(cut) { Ending.Meant }.now().text)
        assertFalse("Last time" in start(fine).now().text)
        assertFalse("Last time" in start(crash()).now().text)
    }

    @Test
    fun `what Android says of the end counts, at its own time`() = runTest {
        val reports = start(cut) { Ending.Crash(Trace(listOf("SIGSEGV", "at libc.so abort+63")), crashedAt + 60_000) }
        assertContains(reports.toShow().text, "When: 27 Dec 2026, 08:17\n\nSIGSEGV\nat libc.so abort+63")
    }

    @Test
    fun `how long it ran goes on to the end that Android tells`() = runTest {
        suspend fun page(later: Long): String {
            val reports = start(cut, ending = { Ending.Crash(Trace(listOf("SIGSEGV", "at libc.so abort+$later")), crashedAt + later) })
            val report = assertNotNull(reports.toShow())
            reports.shown(report)
            runCurrent()
            return report.text.lines()[3]
        }
        assertEquals("Page: Home, 34 s after the start", page(later = 21_000))
        // The TV's clock was set meanwhile, one way or the other.
        assertEquals("Page: Home, 13 s after the start", page(later = 3_600_000))
        assertEquals("Page: Home, 13 s after the start", page(later = -21_000))
    }

    @Test
    fun `after a second the start goes on without it, and the next one has it`() = runTest {
        val reports = start(cut) {
            delay(5_000)
            Ending.Crash(Trace(listOf("SIGSEGV")), null)
        }
        assertNull(reports.toShow())
        assertEquals(1_000, currentTime)
        delay(5_000)
        assertContains(reports.last.value.text, "SIGSEGV")
        assertContains(start(fine).toShow().text, "SIGSEGV")
    }

    /** Android makes the screen again when what the TV is plugged into changes, and the phone may be about to read the code. */
    @Test
    fun `it stays the one to show until it is left`() = runTest {
        val reports = start(crash())
        val report = assertNotNull(reports.toShow())
        reports.shown(report)
        runCurrent()
        assertTrue(reports.waiting)
        assertEquals(report, reports.toShow())
        reports.left(report)
        assertFalse(reports.waiting)
        assertNull(reports.toShow())
    }

    /** It wasn't on the screen: nothing says that its page fails. */
    @Test
    fun `one that is ready too late is shown by the next start`() = runTest {
        var slow = false
        val late = mutableListOf<Runnable>()
        val disk = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                if (slow) late += block else backgroundScope.launch { block.run() }
            }
        }
        val reports = start(crash(), background = backgroundScope + disk)
        runCurrent()
        slow = true
        assertNull(reports.toShow())
        slow = false
        late.forEach(Runnable::run)
        runCurrent()
        assertContains(start(fine).toShow().text, "java.lang.Error")
    }

    /** Cathode was left just as it was about to show: that says nothing against it either. */
    @Test
    fun `one that nobody waited for is shown by the next start`() = runTest {
        val reports = start(crash())
        runCurrent()
        val opened = launch(start = CoroutineStart.UNDISPATCHED) { reports.toShow() }
        opened.cancel()
        runCurrent()
        assertContains(start(fine).toShow().text, "java.lang.Error")
    }

    /** Or every start would show it, and one whose page fails would never get further. */
    @Test
    fun `where its kind can't be written down it is shown once all the same`() = runTest {
        for (pageFails in listOf(false, true)) {
            val report = start(crash()).run { assertNotNull(toShow()).also { if (!pageFails) shown(it) } }
            File(folder.root, "report/seen/full").mkdirs()
            runCurrent()
            val next = start(fine)
            assertNull(next.toShow())
            assertEquals(report.link, next.last.also { runCurrent() }.value?.link)
            assertFalse(start(fine).waiting)
            folder.root.resolve("report").deleteRecursively()
        }
    }

    @Test
    fun `one that can't be read isn't waited for again`() = runTest {
        File(folder.root, "report").mkdirs()
        File(folder.root, "report/new").writeText("half of")
        assertNull(start(fine).toShow())
        runCurrent()
        assertFalse(start(fine).waiting)
    }

    @Test
    fun `files that say nothing are as none`() = runTest {
        start(crash()).run { shown(toShow()!!) }
        runCurrent()
        val files = File(folder.root, "report").walk().filter(File::isFile).toList()
        assertTrue(files.isNotEmpty())
        for (text in listOf("", "\n\n", "9\nx\ny\nz", "\u0000".repeat(50))) {
            files.forEach { it.writeText(text) }
            assertNull(start(fine).toShow())
            assertNotNull(start(fine).now())
        }
    }

    /** Were the report's page to crash then, the next start would show it again, and the one after. */
    @Test
    fun `where it can't be written down that one is about to show, only Settings has it`() = runTest {
        File(folder.root, "report").writeText("a file where the folder should be")
        val reports = start(crash())
        assertNull(reports.toShow())
        assertContains(reports.last.value.text, "java.lang.Error")
    }
}
