package io.github.andrianleah.cathode.core.engine

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.smartyoutubetv2.common.prefs.RemoteControlData
import io.github.andrianleah.cathode.core.model.Linking
import io.github.andrianleah.cathode.core.model.WakePermission
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val CODE = "482-917-306-554"

/** When this TV listens for a phone, and what it takes to link one. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EngineCastingTest {
    private val kept = ApplicationProvider.getApplicationContext<Application>().getSharedPreferences("casting", Context.MODE_PRIVATE)
    private val door = FakeDoor()
    private val overlay = FakeOverlay()
    private val inFront = MutableStateFlow(false)

    private class FakeDoor : CastingDoor {
        /** Each change of it, in order. */
        val told = mutableListOf<String>()
        var answer: suspend () -> String? = { CODE }
        override val connections = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

        /** Null until this TV has been told anything. */
        val listens get() = told.lastOrNull { it != "forget" && it != "code" }?.toBoolean()

        override suspend fun code(): String? {
            told += "code"
            return answer()
        }

        override fun listen(on: Boolean) {
            if (listens != on) told += "$on"
        }

        override suspend fun forget() {
            told += "forget"
        }
    }

    private class FakeOverlay : OverlayDoor {
        var now = WakePermission.Granted
        var opened = 0
        override val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
        override fun now() = now
        override fun openSettings() {
            opened++
        }
    }

    private fun casting(linked: Boolean = false, wakes: Boolean = false, test: suspend TestScope.(EngineCasting) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            kept.edit().putBoolean("linked", linked).putBoolean("wakes", wakes).commit()
            val casting = started()
            advanceTimeBy(4.seconds)
            test(casting)
        }

    /** As at each start of Cathode: it has only what was kept. */
    private fun TestScope.started() = EngineCasting(kept, door, overlay, inFront, backgroundScope)

    private fun TestScope.linking(casting: EngineCasting): Pair<List<Linking>, Job> {
        val told = mutableListOf<Linking>()
        return told to launch { casting.link().toList(told) }
    }

    @Test
    fun `with no phone linked it listens only while a code shows`() = casting { casting ->
        assertEquals(false, door.listens)
        inFront.value = true
        assertEquals(false, door.listens)

        val (_, page) = linking(casting)
        assertEquals(true, door.listens)

        page.cancel() // Back.
        assertEquals(false, door.listens)
    }

    @Test
    fun `a code left with Home is listened for again once Cathode is back`() {
        for (linked in listOf(false, true)) casting(linked = linked) { casting ->
            inFront.value = true
            val (_, page) = linking(casting)
            assertEquals(true, door.listens)

            inFront.value = false
            assertEquals(false, door.listens)
            inFront.value = true
            assertEquals(true, door.listens)
            page.cancel()
            inFront.value = false
        }
    }

    @Test
    fun `with a phone linked it listens while Cathode is in front`() = casting(linked = true) {
        assertEquals(false, door.listens)
        inFront.value = true
        assertEquals(true, door.listens)
        inFront.value = false
        assertEquals(false, door.listens)
    }

    @Test
    fun `with Wake on it listens always, and as soon as it is turned on`() = casting(linked = true) { casting ->
        casting.setWakes(true)
        assertEquals(true, door.listens)
        inFront.value = true
        inFront.value = false
        assertEquals(true, door.listens)
        assertTrue(casting.waking.value)

        casting.setWakes(false)
        assertEquals(false, door.listens)
        assertFalse(casting.waking.value)
    }

    @Test
    fun `without the permission Wake counts for nothing, until it is given`() {
        overlay.now = WakePermission.Missing
        casting(linked = true, wakes = true) { casting ->
            assertEquals(false, door.listens)
            assertEquals(WakePermission.Missing, casting.permission())
            assertTrue(casting.wakes.value)

            overlay.now = WakePermission.Granted
            overlay.changes.emit(Unit)
            assertEquals(true, door.listens)
        }
    }

    @Test
    fun `the permission taken away, it listens in front only`() = casting(linked = true, wakes = true) { casting ->
        assertEquals(true, door.listens)

        overlay.now = WakePermission.Missing
        overlay.changes.emit(Unit)
        assertEquals(false, door.listens)
        assertFalse(casting.waking.value)

        inFront.value = true
        assertEquals(true, door.listens)
    }

    @Test
    fun `it looks at the permission again when Cathode comes to the front, and when asked`() {
        overlay.now = WakePermission.Missing
        casting(linked = true, wakes = true) { casting ->
            overlay.now = WakePermission.Granted // Android has not said so.
            inFront.value = true
            assertTrue(casting.waking.value)

            overlay.now = WakePermission.Unavailable
            assertEquals(WakePermission.Unavailable, casting.permission())
            assertFalse(casting.waking.value)
        }
    }

    @Test
    fun `Wake without a phone does nothing`() = casting(wakes = true) { casting ->
        assertEquals(false, door.listens)
        assertFalse(casting.waking.value)
    }

    @Test
    fun `nothing is asked of the engine as Cathode starts`() = runTest(UnconfinedTestDispatcher()) {
        kept.edit().putBoolean("linked", true).putBoolean("wakes", true).commit()
        val casting = started()
        assertTrue(casting.waking.value)

        advanceTimeBy(2_900.milliseconds)
        assertEquals(emptyList(), door.told)
        advanceTimeBy(200.milliseconds)
        assertEquals(listOf("true"), door.told)
    }

    @Test
    fun `a code comes before it listens, and reads in four groups`() = casting { casting ->
        inFront.value = true
        door.told.clear()
        val (told, page) = linking(casting)

        assertEquals(listOf<Linking>(Linking.Code("482 917 306 554")), told)
        assertEquals(listOf("code", "true"), door.told)
        page.cancel()
    }

    @Test
    fun `no code, and it fails without the engine's words`() = casting { casting ->
        for (none in listOf(null, "", "---")) {
            door.answer = { none }
            assertFailsWith<IllegalStateException> { casting.link().toList() }
        }
        door.answer = { throw IllegalStateException("ErrorResponse: $CODE") }
        val failure = assertFailsWith<IllegalStateException> { casting.link().toList() }

        assertFalse(CODE in failure.stackTraceToString())
        assertEquals(false, door.listens)
        assertFalse(ShadowLog.getLogs().any { CODE in "${it.msg}${it.throwable}" })
    }

    @Test
    fun `left before the code comes, it neither listens nor fails`() = casting { casting ->
        val slow = CompletableDeferred<String?>()
        door.answer = { slow.await() }
        val (told, page) = linking(casting)
        page.cancel()
        slow.complete(CODE)

        assertEquals(emptyList(), told)
        assertEquals(false, door.listens)
    }

    @Test
    fun `a phone that connects while the code shows is linked, and that is the end`() = casting { casting ->
        inFront.value = true
        val (told, page) = linking(casting)
        assertFalse(casting.linked.value)

        door.connections.emit(Unit)

        assertEquals(Linking.Linked, told.last())
        assertTrue(page.isCompleted)
        assertTrue(casting.linked.value)
        assertEquals(listOf("false", "code", "true"), door.told) // It has not stopped in between.
    }

    @Test
    fun `a phone that connected before the code does not count`() = casting(linked = true) { casting ->
        inFront.value = true
        door.connections.emit(Unit)
        val (told, page) = linking(casting)

        assertEquals(1, told.size)
        assertTrue(page.isActive)
        page.cancel()
    }

    @Test
    fun `whoever says so is linked, though no phone has come`() = casting { casting ->
        inFront.value = true
        val (_, page) = linking(casting)
        casting.setLinked()
        page.cancel()

        assertTrue(casting.linked.value)
        assertEquals(true, door.listens)
    }

    @Test
    fun `unlinked, it stops, forgets, and no longer wakes`() = casting(linked = true, wakes = true) { casting ->
        door.told.clear()
        casting.unlink()

        assertEquals(listOf("false", "forget"), door.told)
        assertFalse(casting.linked.value)
        assertFalse(casting.wakes.value)
        assertFalse(casting.waking.value)
    }

    @Test
    fun `all of it is there after a restart`() = casting { casting ->
        inFront.value = true
        val (_, page) = linking(casting)
        door.connections.emit(Unit)
        page.join()
        casting.setWakes(true)
        started().run {
            assertTrue(linked.value)
            assertTrue(wakes.value)
        }

        casting.unlink()
        started().run {
            assertFalse(linked.value)
            assertFalse(wakes.value)
        }
    }

    @Test
    fun `as the app makes it, over the engine itself, it is quiet with no phone linked`() = runTest(UnconfinedTestDispatcher()) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        RemoteControlData.instance(app).enableDeviceLink(true) // The app was ended while it listened.
        val casting = EngineCasting(app, backgroundScope)
        assertFalse(casting.linked.value)
        assertFalse(casting.waking.value)

        advanceTimeBy(4.seconds)
        assertFalse(RemoteControlData.instance(app).isDeviceLinkEnabled)
        forgetEngine()
    }

    @Test
    fun `the settings open where the permission is`() = casting { casting ->
        casting.openSettings()
        assertEquals(1, overlay.opened)
        assertNull(door.told.find { it == "true" })
    }
}
