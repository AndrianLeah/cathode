package io.github.andrianleah.cathode.core.engine

import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the search really sends, with a made-up account signed in. */
@RunWith(RobolectricTestRunner::class)
class EngineSearchDoorTest {
    // As EngineSetup does: the engine's own classes do not start without it.
    private val preferences = GlobalPreferences.instance(ApplicationProvider.getApplicationContext())
    private val wire = EngineWire()
    private val door = EngineSearchDoor()
    private val group = fake<MediaGroup>("getNextPageKey" to "next")

    @Before
    fun signIn() {
        wire.account()["Authorization"] = "Bearer made-up"
    }

    @After
    fun signOut() = wire.account().clear()

    /** Whether each search and suggestion that [asking] sends has the account with it. */
    private fun withAccount(asking: () -> Unit): List<Boolean> {
        wire.sent.clear()
        asking()
        return wire.sent.filter { "search" in it.url.toString() }.map { request -> request.header("Authorization") != null }
    }

    @Test
    fun `while you type the account stays out of every request`() {
        assertEquals(listOf(false), withAccount { door.results("cab", asYou = false) })
        assertEquals(listOf(false), withAccount { door.more(group, asYou = false) })
        assertEquals(listOf(false), withAccount { door.suggestions("cab") })
    }

    @Test
    fun `a search you mean takes it along`() {
        assertEquals(listOf(true), withAccount { door.results("cab", asYou = true) })
        assertEquals(listOf(true), withAccount { door.more(group, asYou = true) })
    }

    @Test
    fun `one the service refuses with the account is made once more without it`() {
        wire.refusesAccount = true

        assertEquals(listOf(true, false), withAccount { door.results("cab", asYou = true) })
    }

    @Test
    fun `nothing is written among the past searches`() {
        val before = door.past()

        door.results("cab", asYou = false)
        door.suggestions("cab")

        assertEquals(before, door.past())
    }

    @Test
    fun `the past searches come the last one first, and go when they are taken off`() {
        listOf("sourdough", "cabin", "sourdough").forEach(door::keep)
        assertEquals(listOf("sourdough", "cabin"), door.past())

        door.forget("cabin")

        assertEquals(listOf("sourdough"), door.past())
        assertTrue(wire.sent.isEmpty())
    }
}
