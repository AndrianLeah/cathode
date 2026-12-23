package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.playlist.PlaylistApi
import com.liskovsoft.youtubeapi.playlist.PlaylistApiHelper
import io.github.andrianleah.cathode.core.model.PlaylistChoice
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import com.liskovsoft.youtubeapi.service.YouTubeSignInService as EngineSignIn

/** The id every account's Watch later has. */
private const val WATCH_LATER = "WL"

/** What the service can be asked about one video and your playlists; it throws when that was not done. */
internal interface SaveRequests {
    /** Watch later first. */
    suspend fun playlists(): List<PlaylistChoice>
    suspend fun setSaved(playlist: String, saved: Boolean)
}

/**
 * Which of your playlists the video that plays is in, and what you do about it, by the rules of a [Wish]. [show] hears
 * whether it is in any, and [changed] which lists are old once the service has taken a change. As with [Opinions], the
 * [scope] outlives the player.
 */
internal class Saves(
    private val scope: CoroutineScope,
    private val show: (Boolean) -> Unit,
    private val changed: (Kind) -> Unit,
) {
    private var current: Side? = null

    /** Another video. What was asked for the one before is still sent. */
    fun onNewVideo() {
        current = null
    }

    /** [video] has a side of yours; said again, nothing changes. */
    fun onVideo(video: String, requests: SaveRequests) {
        if (current?.video != video) current = Side(video, requests)
    }

    /** The engine says whether the video is in one of your playlists: that counts until they are read. */
    fun onKnown(saved: Boolean) {
        if (current?.isRead == false) show(saved)
    }

    /** The playlists, read again each time; it fails when they cannot be. */
    fun playlists(): Flow<List<PlaylistChoice>> = flow {
        val side = checkNotNull(current) { "No video of yours plays" }
        side.read()
        emitAll(side.choices.filterNotNull())
    }

    /** One of those that were read. */
    fun setSaved(playlist: PlaylistChoice, saved: Boolean) {
        current?.set(playlist.id, saved)
    }

    private inner class Side(val video: String, private val requests: SaveRequests) {
        val choices = MutableStateFlow<List<PlaylistChoice>?>(null)
        val isRead get() = choices.value != null
        private val wishes = mutableMapOf<String, Wish<Boolean>>()

        suspend fun read() {
            val read = requests.playlists()
            choices.value = read
            read.forEach { (id, _, has) -> wishes.getOrPut(id) { wish(id, has) }.learn(has) }
            showAll()
        }

        fun set(id: String, saved: Boolean) {
            wishes[id]?.set(saved)
        }

        private fun wish(id: String, has: Boolean) = Wish(has, scope, { showAll() }) { _, to ->
            requests.setSaved(id, to)
            changed(if (id == WATCH_LATER) Kind.WatchLater else Kind.Playlist)
        }

        private fun showAll() {
            val all = choices.value.orEmpty().map { it.copy(has = wishes[it.id]?.wanted ?: it.has) }
            choices.value = all
            if (current === this) show(all.any(PlaylistChoice::has))
        }
    }
}

/**
 * The engine's own requests about [item]. A change goes past its service, which ignores that the service refuses one and
 * then keeps a copy of the playlist as it should have been. [renew] sees that whoever is signed in still is.
 */
internal class EngineSaves(
    private val service: MediaItemService,
    private val item: MediaItem,
    private val renew: () -> Unit = { EngineSignIn.instance().checkAuth() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : SaveRequests {
    override suspend fun playlists(): List<PlaylistChoice> = withContext(io) {
        checkNotNull(service.getPlaylistsInfo(item.videoId)) { "The playlists are not known" }
            .mapNotNull { list -> list.playlistId.unlessBlank()?.let { PlaylistChoice(it, list.title.orEmpty(), list.isSelected) } }
            .sortedBy { it.id != WATCH_LATER }
    }

    override suspend fun setSaved(playlist: String, saved: Boolean) = withContext(io) {
        renew()
        val change =
            if (saved) PlaylistApiHelper.getAddToPlaylistQuery(playlist, item.videoId)
            else PlaylistApiHelper.getRemoveFromPlaylistsQuery(playlist, item.videoId)
        val answer = RetrofitHelper.create(PlaylistApi::class.java).editPlaylist(change).execute()
        check(answer.isSuccessful) { "The service answers ${answer.code()}" }
    }
}
