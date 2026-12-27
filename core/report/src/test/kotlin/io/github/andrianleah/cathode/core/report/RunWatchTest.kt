package io.github.andrianleah.cathode.core.report

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks2
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The notes follow Cathode as it comes, shows its pages and goes. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RunWatchTest {
    @get:Rule val folder = TemporaryFolder()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val there = Thread.getDefaultUncaughtExceptionHandler()
    private val background = TestScope()
    private var free = 300

    private fun notes() = RunNotes(folder.root, now = { 0 }, elapsed = { 0 }).also { it.begin(1, "0.3.0") }

    /** What a start after this moment would read. */
    private fun written(): LastRun? {
        background.runCurrent()
        return notes().before
    }

    private lateinit var run: RunWatch

    @Before
    fun itFollows() {
        run = RunWatch(notes(), freeMb = { free }, background.backgroundScope).also { it.follow(app) }
    }

    @After fun asItWas() = Thread.setDefaultUncaughtExceptionHandler(there)

    @Test
    fun `it is there from the first activity, before any page`() {
        assertNull(written())
        Robolectric.buildActivity(Activity::class.java).create()
        assertTrue(written()!!.onScreen)
    }

    @Test
    fun `a page is written down with the memory there is`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        run.page("Home")
        assertEquals("Home" to 300, written()!!.run { page to freeMb })
        free = 200
        run.page("Channel")
        assertEquals("Channel" to 200, written()!!.run { page to freeMb })
        activity.pause().stop().destroy()
    }

    @Test
    fun `the memory is asked for again every half minute, and when Android runs short`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        written()
        free = 200
        background.advanceTimeBy(29_000)
        assertEquals(300, written()!!.freeMb)
        background.advanceTimeBy(1_001)
        assertEquals(200, written()!!.freeMb)
        free = 60
        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        assertEquals(60, written()!!.freeMb)
        activity.pause().stop().destroy()
    }

    @Test
    fun `once off the screen it says so, and asks no more`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        run.page("Home")
        activity.pause().stop()
        assertFalse(written()!!.onScreen)
        free = 10
        background.advanceTimeBy(120_000)
        assertEquals(300, written()!!.freeMb)
        activity.restart().start().resume()
        assertTrue(written()!!.onScreen)
        activity.pause().stop().destroy()
    }

    @Test
    fun `from one activity to another it stays on the screen`() {
        val pages = Robolectric.buildActivity(Activity::class.java).setup()
        pages.pause()
        val player = Robolectric.buildActivity(Activity::class.java).setup()
        pages.stop()
        assertTrue(written()!!.onScreen)
        player.pause().stop().destroy()
        assertFalse(written()!!.onScreen)
    }

    @Test
    fun `one that closes before it shows leaves nothing on the screen`() {
        Robolectric.buildActivity(Activity::class.java).create().destroy()
        assertFalse(written()!!.onScreen)
    }

    @Test
    fun `an app that is watched writes down its errors, with this version and process`() {
        Thread.setDefaultUncaughtExceptionHandler { _, _ -> }
        watchRun(app, "0.3.0")
        Thread { throw IllegalStateException("a title") }.apply { start() }.join()
        val kept = RunNotes(File(app.noBackupFilesDir, "report"), now = { 0 }, elapsed = { 0 }).also { it.begin(1, "0.3.0") }.before!!
        assertEquals("java.lang.IllegalStateException", kept.trace?.lines?.first())
        assertEquals(android.os.Process.myPid() to "0.3.0", kept.run { pid to version })
    }
}
