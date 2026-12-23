package io.github.andrianleah.cathode.feature.search

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What is made of all that is heard, until you have said it all. */
@OptIn(ExperimentalCoroutinesApi::class)
class ListenerTest {
    private val ear = FakeEar()
    private val listener = Listener(ear)

    /** What listening came to: the words, or why there are none; null while it goes on. */
    private var came: String? = null

    private fun TestScope.listen() {
        backgroundScope.async { came = try { listener.listen() } catch (deaf: Deaf) { "${deaf.why}" } }
        runCurrent()
    }

    private fun TestScope.says(vararg heard: Heard) {
        ear.says(*heard)
        runCurrent()
    }

    private fun TestScope.after(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun `words show as they come, and all of them end it`() = runTest {
        listen()
        says(Heard.Level(0.4f), Heard.SoFar("cabin"))
        assertEquals("cabin" to 0.4f, listener.words.value to listener.level.value)
        says(Heard.SoFar("cabin in the"))
        assertEquals("cabin in the", listener.words.value)
        assertEquals(null, came)
        assertTrue(ear.listens)

        says(Heard.All("cabin in the snow"))
        assertEquals("cabin in the snow", came)
        assertFalse(ear.listens)
    }

    @Test
    fun `ten seconds of silence, or of noise, end it without having understood`() = runTest {
        listen()
        repeat(9) {
            says(Heard.Level(0.9f))
            after(1_000)
        }
        assertEquals(null, came)
        after(1_000)
        assertEquals("NotUnderstood", came)
        assertFalse(ear.listens)
    }

    @Test
    fun `a recogniser that stops answering is left ten seconds after the last word, with those that came`() = runTest {
        listen()
        after(8_000)
        says(Heard.SoFar("cabin"))
        after(8_000)
        assertEquals(null, came)
        after(2_000)
        assertEquals("cabin", came)
        assertFalse(ear.listens)
    }

    @Test
    fun `you can say that it is all, but not before anything is heard`() = runTest {
        listen()
        listener.enough()
        runCurrent()
        assertEquals(null, came)
        says(Heard.SoFar("cabin"))
        listener.enough()
        runCurrent()
        assertEquals("cabin", came)
        assertFalse(ear.listens)
    }

    @Test
    fun `nothing but silence at its end is not understood either`() = runTest {
        listen()
        says(Heard.All("  "))
        assertEquals("NotUnderstood", came)
    }

    @Test
    fun `the words you saw count, should the recogniser then say that there were none`() = runTest {
        listen()
        says(Heard.SoFar("cabin"), Heard.All(""))
        assertEquals("cabin", came)

        listen()
        says(Heard.SoFar("northern lights"))
        ear.fails(Deaf.Why.NotUnderstood)
        runCurrent()
        assertEquals("northern lights", came)
    }

    @Test
    fun `why it hears nothing is known`() = runTest {
        listen()
        ear.fails(Deaf.Why.Offline)
        runCurrent()
        assertEquals("Offline", came)
    }

    @Test
    fun `once more starts from no words`() = runTest {
        listen()
        says(Heard.Level(0.7f), Heard.SoFar("cabin"))
        ear.fails(Deaf.Why.Broken)
        runCurrent()
        listen()
        assertEquals("" to 0f, listener.words.value to listener.level.value)
    }
}
