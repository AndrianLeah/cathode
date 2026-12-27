package io.github.andrianleah.cathode.core.report

import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

/** An error nobody caught is written down, and goes on to whoever closed the app until now. */
class CatcherTest {
    @get:Rule val folder = TemporaryFolder()
    private val there = Thread.getDefaultUncaughtExceptionHandler()
    private val closed = mutableListOf<Throwable>()

    @Before fun aHandlerIsThere() = Thread.setDefaultUncaughtExceptionHandler { _, error -> closed += error }
    @After fun asItWas() = Thread.setDefaultUncaughtExceptionHandler(there)

    private fun notes() = RunNotes(folder.root, now = { 0 }, elapsed = { 0 }).also { it.begin(1, "0.3.0") }

    @Test
    fun `it is written down, then closes the app as before`() {
        Catcher(notes(), freeMb = { 90 }).install()
        val error = IllegalStateException("a title")
        thread { throw error }.join()
        assertEquals(listOf<Throwable>(error), closed)
        val before = notes().before
        assertEquals("java.lang.IllegalStateException", before?.trace?.lines?.first())
        assertEquals(90, before?.freeMb)
    }

    @Test
    fun `when nobody can say how much memory is free, the error is written down all the same`() {
        Catcher(notes(), freeMb = { throw OutOfMemoryError() }).install()
        thread { throw IllegalStateException() }.join()
        assertEquals("java.lang.IllegalStateException", notes().before?.trace?.lines?.first())
    }

    @Test
    fun `when it can't be, the app closes all the same`() {
        Catcher(notes(), freeMb = { 90 }).install()
        val error = object : IllegalStateException() {
            override fun getStackTrace() = throw OutOfMemoryError()
        }
        thread { throw error }.join()
        assertEquals(listOf<Throwable>(error), closed)
    }
}
