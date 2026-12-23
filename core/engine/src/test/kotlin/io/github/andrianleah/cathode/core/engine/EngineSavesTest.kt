package io.github.andrianleah.cathode.core.engine

import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.ConnectException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

private const val EDIT = "edit_playlist"

/** What saving a video really sends, and what becomes of each answer. */
@RunWith(RobolectricTestRunner::class)
class EngineSavesTest {
    // As EngineSetup does: the engine's own classes do not start without it.
    private val preferences = GlobalPreferences.instance(ApplicationProvider.getApplicationContext())
    private val wire = EngineWire()
    private var renewed = 0
    private val requests = EngineSaves(fake<MediaItemService>(), item("a"), renew = { renewed++ }, Dispatchers.Unconfined)

    private fun save(playlist: String, saved: Boolean) = runBlocking { requests.setSaved(playlist, saved) }

    private fun answer(how: (Interceptor.Chain) -> Response) = wire.answer(EDIT) { how(it) }
    private val changes get() = wire.sent.filter { EDIT in it.url.toString() }.map { it.text() }
    private fun Request.text() = Buffer().also { body!!.writeTo(it) }.readUtf8()

    @Test
    fun `the service hears which video goes into which playlist, or out of it`() {
        answer { EngineWire.answer(it, 200, "{}") }

        save("WL", true)
        save("PLskies", false)

        val (into, out) = changes
        for (part in listOf("\"playlistId\":\"WL\"", "\"addedVideoId\":\"a\"")) assertEquals(true, part in into, into)
        for (part in listOf("\"playlistId\":\"PLskies\"", "\"removedVideoId\":\"a\"")) assertEquals(true, part in out, out)
        assertEquals(2, renewed)
    }

    @Test
    fun `what the service refuses was not done`() {
        answer { EngineWire.answer(it, 403, "{}") }

        for (saved in listOf(true, false)) assertFails { save("WL", saved) }
        assertEquals(2, changes.size)
    }

    @Test
    fun `nor was it when nobody answers`() {
        answer { throw ConnectException() }

        for (saved in listOf(true, false)) assertFails { save("WL", saved) }
        assertEquals(2, changes.size)
    }
}
