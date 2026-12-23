package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo
import io.github.andrianleah.cathode.core.model.PlaylistChoice
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.reactivex.Observable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SavesTest {
    /** Each as the video it is about and what is asked; a test answers them in turn. */
    private val asked = mutableListOf<String>()
    private val answers = mutableListOf<CompletableDeferred<Unit>>()
    private var read: suspend () -> List<PlaylistChoice> = { listOf(later, skies) }

    private inner class Asked(private val video: String) : SaveRequests {
        override suspend fun playlists() = read()
        override suspend fun setSaved(playlist: String, saved: Boolean) {
            asked += "$video $playlist $saved"
            CompletableDeferred<Unit>().also(answers::add).await()
        }
    }

    private val later = PlaylistChoice("WL", "Watch later", has = false)
    private val skies = PlaylistChoice("PLskies", "Night skies", has = true)

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val shown = mutableListOf<Boolean>()
    private val outdated = mutableListOf<Kind>()
    private val saves = Saves(scope, show = shown::add, changed = outdated::add)

    /** What the pane is told, in turn. */
    private val lists = mutableListOf<List<PlaylistChoice>>()
    private fun open() = scope.launch(start = CoroutineStart.UNDISPATCHED) { saves.playlists().collect(lists::add) }

    private fun video(id: String) {
        saves.onNewVideo()
        saves.onVideo(id, Asked(id))
    }

    private fun has() = lists.last().filter { it.has }.map { it.id }
    private fun accept(request: Int = answers.lastIndex) = answers[request].complete(Unit)
    private fun refuse(request: Int = answers.lastIndex) = answers[request].completeExceptionally(IOException("Night skies is full"))

    @Test
    fun `the playlists come as the service gives them`() {
        video("a")
        open()

        assertEquals(listOf(listOf(later, skies)), lists)
        assertEquals(true, shown.last())
    }

    @Test
    fun `one that is chosen shows at once, and is asked for once`() {
        video("a")
        open()

        saves.setSaved(later, true)
        assertEquals(listOf("WL", "PLskies"), has())
        accept()
        saves.setSaved(later, true)

        assertEquals(listOf("a WL true"), asked)
        assertEquals(listOf(Kind.WatchLater), outdated)
    }

    @Test
    fun `pressed again before the answer, the service hears of the last word only`() {
        video("a")
        open()

        listOf(true, false, true, false).forEach { saves.setSaved(later, it) }
        assertEquals(listOf("PLskies"), has())
        accept()
        accept()

        assertEquals(listOf("a WL true", "a WL false"), asked)
        assertEquals(listOf("PLskies"), has())
    }

    @Test
    fun `what the service does not take goes back, alone, and no playlist is named in the log`() {
        video("a")
        open()
        saves.setSaved(later, true)
        saves.setSaved(skies, false)
        accept(0)

        refuse(1)

        assertEquals(listOf("WL", "PLskies"), has())
        assertEquals(listOf(Kind.WatchLater), outdated)
        assertTrue(ShadowLog.getLogs().none { "Night skies" in it.msg.orEmpty() || "Night skies" in it.throwable?.message.orEmpty() })
    }

    @Test
    fun `a playlist of yours is another list than Watch later`() {
        video("a")
        open()
        saves.setSaved(skies, false)
        accept()

        assertEquals(listOf(Kind.Playlist), outdated)
    }

    @Test
    fun `whether the video is in one of them is the engine's word, until they are read`() {
        video("a")
        saves.onKnown(true)
        assertEquals(listOf(true), shown)

        open()
        saves.setSaved(skies, false)
        assertEquals(false, shown.last())
        saves.onKnown(true)
        assertEquals(false, shown.last())
        saves.setSaved(later, true)
        assertEquals(true, shown.last())
    }

    @Test
    fun `the answers about another video change nothing, but are still sent`() {
        video("a")
        open()
        saves.setSaved(later, true)
        saves.setSaved(later, false)

        video("b")
        val before = shown.toList()
        accept()

        assertEquals(before, shown)
        assertEquals(listOf("a WL true", "a WL false"), asked)
        saves.setSaved(skies, false)
        assertEquals(2, asked.size)
    }

    @Test
    fun `the engine says again what it knows of the same video, and nothing is lost`() {
        video("a")
        open()
        saves.setSaved(later, true)

        saves.onVideo("a", Asked("a"))
        open()

        assertEquals(listOf("WL", "PLskies"), has())
    }

    @Test
    fun `they fail when they cannot be read, and can be asked for again`() = runBlocking {
        video("a")
        read = { throw IOException("gone") }
        assertFailsWith<IOException> { saves.playlists().collect {} }

        read = { listOf(skies) }
        open()
        assertEquals(listOf(listOf(skies)), lists)
    }

    @Test
    fun `of no video there are none`() {
        assertFailsWith<IllegalStateException> { runBlocking { saves.playlists().collect {} } }
        saves.setSaved(later, true)
        saves.onKnown(true)
        assertEquals(emptyList(), shown)
    }

    // The engine's own requests

    private val item = item("a")
    private var infos: List<PlaylistInfo>? = null
    private val service = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(MediaItemService::class.java)) { _, method, args ->
        when (method.name) {
            "getPlaylistsInfo" -> infos
            "addToPlaylistObserve", "removeFromPlaylistObserve" -> Observable.fromCallable<Void> {
                asked += "${method.name} ${args[0]} ${(args[1] as? MediaItem)?.videoId ?: args[1]}"
                null
            }.onErrorResumeNext(Observable.empty())
            else -> throw UnsupportedOperationException(method.name)
        }
    } as MediaItemService
    private val requests = EngineSaves(service, item, Dispatchers.Unconfined)

    private fun info(id: String?, title: String?, has: Boolean = false): PlaylistInfo =
        fake("getPlaylistId" to id, "getTitle" to title, "isSelected" to has)

    @Test
    fun `Watch later is the first of the engine's playlists`() = runBlocking {
        infos = listOf(info("PLskies", "Night skies", has = true), info(null, "None"), info("WL", "Watch later"), info("PLone", null))

        assertEquals(listOf(later, skies, PlaylistChoice("PLone", "", has = false)), requests.playlists())
    }

    @Test
    fun `an engine without an answer has not read them`() {
        assertFailsWith<IllegalStateException> { runBlocking { requests.playlists() } }
    }

    @Test
    fun `the engine puts the video in, or takes it out`() = runBlocking {
        requests.setSaved("WL", true)
        requests.setSaved("PLskies", false)

        assertEquals(listOf("addToPlaylistObserve WL a", "removeFromPlaylistObserve PLskies a"), asked)
    }
}
