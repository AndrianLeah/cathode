package io.github.andrianleah.cathode.core.report

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What one run writes down for the next. */
class RunNotesTest {
    @get:Rule val folder = TemporaryFolder()

    private var clock = 1_798_355_760_000L
    private var up = 5_000L
    private val notes get() = File(folder.root, "report")

    private fun start(pid: Int = 1, version: String = "0.3.0", into: File = notes) =
        RunNotes(into, now = { clock }, elapsed = { up }).also { it.begin(pid, version) }

    private fun pass(seconds: Int) {
        clock += seconds * 1000
        up += seconds * 1000
    }

    @Test
    fun `the first run has none before it`() = assertNull(start().before)

    @Test
    fun `it says who ran, on which page, for how long and with how much memory`() {
        start(pid = 7).apply {
            pass(2)
            page("Home")
            pass(11)
            memory(freeMb = 214)
            save()
        }
        val left = clock
        pass(60)
        assertEquals(LastRun(7, "0.3.0", "Home", seconds = 13, freeMb = 214, at = left, onScreen = true, trace = null), start(pid = 8).before)
    }

    @Test
    fun `one that left the screen says so, until it is back`() {
        start().apply {
            page("Home")
            left()
            save()
        }
        assertFalse(start().apply { page("Home"); left(); page("Player"); save() }.before!!.onScreen)
        assertTrue(start().before!!.onScreen)
    }

    @Test
    fun `one that is starting has no page yet`() {
        start().apply {
            shown()
            save()
        }
        val before = assertNotNull(start().before)
        assertNull(before.page)
        assertTrue(before.onScreen)
    }

    /** Android starts Cathode for its own work too, between the one that crashed and the one a person opens. */
    @Test
    fun `one that shows nothing leaves what the one before it wrote`() {
        start(pid = 7).apply {
            page("Home")
            save()
        }
        start(pid = 8).apply {
            memory(freeMb = 100)
            left()
            save()
        }
        assertEquals(7, start(pid = 9).before?.pid)
    }

    @Test
    fun `an error stays, with what was known as it came`() {
        start().apply {
            page("Player")
            pass(5)
            crashed(Trace(listOf("java.lang.Error", "at com.example.Card.draw:12")), freeMb = 90)
            memory(freeMb = 500) // Another thread may still be at it.
            left()
            save()
        }
        val before = assertNotNull(start().apply { page("Home"); save() }.before)
        assertEquals(listOf("java.lang.Error", "at com.example.Card.draw:12"), before.trace?.lines)
        assertEquals(90, before.freeMb)
        assertTrue(before.onScreen)
        assertNull(start().before?.trace, "and is the last run's alone")
    }

    /** A folder on a disk that takes its time, until [go]; [busy] once it is asked for. */
    private inner class SlowFolder : File(notes.path) {
        val busy = CountDownLatch(1)
        val go = CountDownLatch(1)

        override fun mkdirs(): Boolean {
            busy.countDown()
            go.await(10, TimeUnit.SECONDS)
            return super.mkdirs()
        }
    }

    /** The main thread says what shows, and it may be moving a page. */
    @Test
    fun `what shows never waits for the disk`() {
        val slow = SlowFolder()
        val run = start(into = slow).apply { page("Home") }
        val saving = thread { run.save() }
        slow.busy.await()
        val showing = thread { run.page("Player") }
        showing.join(2_000)
        val waits = showing.isAlive
        slow.go.countDown()
        listOf(saving, showing).forEach(Thread::join)
        assertFalse(waits)
        run.save()
        assertEquals("Player", start().before?.page)
    }

    @Test
    fun `an error that comes while something is being written stays`() {
        val slow = SlowFolder()
        val run = start(into = slow).apply { page("Home") }
        val saving = thread { run.save() }
        slow.busy.await()
        val crashing = thread { run.crashed(Trace(listOf("java.lang.Error")), 90) }
        slow.go.countDown()
        listOf(saving, crashing).forEach(Thread::join)
        assertEquals(listOf("java.lang.Error"), start().before?.trace?.lines)
    }

    @Test
    fun `an error before anything shows is written down too`() {
        start().crashed(Trace(listOf("java.lang.Error")), 90)
        val before = assertNotNull(start().before)
        assertEquals(listOf("java.lang.Error"), before.trace?.lines)
        assertFalse(before.onScreen)
    }

    @Test
    fun `of two errors the first counts`() {
        start().apply {
            crashed(Trace(listOf("java.lang.Error")), 90)
            crashed(Trace(listOf("java.lang.IllegalStateException")), 80)
        }
        assertEquals(listOf("java.lang.Error"), start().before?.trace?.lines)
    }

    @Test
    fun `a file that is empty, cut or of another kind is as none`() {
        start().apply {
            page("Home")
            memory(300)
            save()
        }
        val file = notes.listFiles()!!.single()
        val whole = file.readText()
        for (text in listOf("", "\n", whole.take(whole.length / 2), "9\n" + whole.substringAfter('\n'), "\u0000".repeat(200), whole.replace("300", "much"))) {
            file.writeText(text)
            assertNull(start().apply { page("Home"); save() }.before, text)
            assertNotNull(start().before, "the new run is written over it")
        }
    }

    @Test
    fun `where nothing can be written nothing breaks`() {
        val taken = folder.newFile("taken") // A file where the folder should be.
        start(into = taken).apply {
            page("Home")
            save()
            crashed(Trace(listOf("java.lang.Error")), 90)
        }
        assertNull(start(into = taken).before)
    }
}
