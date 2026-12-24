package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.smartyoutubetv2.common.prefs.RemoteControlData
import java.lang.reflect.Proxy

/** An engine interface whose getters return the given values; any other method throws. */
internal inline fun <reified T : Any> fake(vararg getters: Pair<String, Any?>): T {
    val values = getters.toMap()
    val type = T::class.java
    return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
        when (method.name) {
            in values -> values[method.name]
            "toString" -> "fake ${type.simpleName}$values"
            "hashCode" -> System.identityHashCode(proxy)
            "equals" -> proxy === args?.firstOrNull()
            else -> throw UnsupportedOperationException("${type.simpleName}.${method.name} is not faked")
        }
    } as T
}

/** Who is signed in, as far as the feeds ask. */
internal class FakeSession : Session {
    var refused: Throwable? = null
    var overlooked = false

    /** Why the sign-in cannot be renewed. */
    var notRenewed: Throwable? = null

    override suspend fun known() = Unit
    override suspend fun ready() { notRenewed?.let { throw it } }
    override suspend fun putAside(error: Throwable) = refused != null && error.message == refused?.message
    override fun onAnswer() = check(!overlooked) { "answered as to nobody" }
}

/** An engine listener that does nothing. */
internal inline fun <reified T : Any> idle(): T {
    val type = T::class.java
    return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
        if (method.returnType == Boolean::class.javaPrimitiveType) false else null
    } as T
}

/** As at each start of the app: the engine keeps what it made in one place for all, so for the tests that come after too. */
internal fun forgetEngine() = listOf(PlaybackPresenter::class.java, ViewManager::class.java, RemoteControlData::class.java)
    .forEach { it.getDeclaredField("sInstance").apply { isAccessible = true }.set(null, null) }

/** A video as the engine gives it; the defaults are the getters' values when the service sends nothing. */
internal fun item(
    videoId: String?,
    title: String? = "Video $videoId",
    second: CharSequence? = "Channel",
    author: String? = null,
    badge: String? = null,
    percent: Int = -1,
    picture: String? = null,
    type: Int = MediaItem.TYPE_VIDEO,
    shorts: Boolean = false,
    live: Boolean = false,
    playlist: String? = null,
    index: Int = -1,
    channel: String? = null,
): MediaItem = fake(
    "getVideoId" to videoId,
    "getTitle" to title,
    "getSecondTitle" to second,
    "getAuthor" to author,
    "getBadgeText" to badge,
    "getPercentWatched" to percent,
    "getCardImageUrl" to picture,
    "getType" to type,
    "isShorts" to shorts,
    "isLive" to live,
    "getPlaylistId" to playlist,
    "getPlaylistIndex" to index,
    "getChannelId" to channel,
)

/** What the service finds has no type: a video has its id, a channel "UC…" and a playlist "VL…" in the place of a channel's. */
internal fun foundItem(
    title: String?, second: CharSequence?, videoId: String? = null, channel: String? = null, badge: String? = null, shorts: Boolean = false,
): MediaItem = item(videoId, title, second, author = second?.toString(), badge = badge, type = -1, shorts = shorts, channel = channel, picture = "picture")

/** A channel, or a playlist, among those of an account. */
internal fun listItem(
    title: String?, key: String? = null, channelId: String? = null, picture: String? = null, new: Boolean = false,
): MediaItem = fake(
    "getTitle" to title,
    "getReloadPageKey" to key,
    "getChannelId" to channelId,
    "getCardImageUrl" to picture,
    "hasNewContent" to new,
)

internal fun group(title: String?, vararg items: MediaItem, nextPage: String? = null): MediaGroup =
    fake("getTitle" to title, "getMediaItems" to items.toList(), "getNextPageKey" to nextPage)

/** A video as the engine's player keeps it. */
internal fun engineVideo(
    id: String?,
    title: String? = "Video $id",
    second: CharSequence? = "Channel",
    build: EngineVideo.() -> Unit = {},
): EngineVideo = EngineVideo().apply {
    videoId = id
    this.title = title
    secondTitle = second
    build()
}

internal fun engineChapter(title: String, startMs: Long, picture: String? = null): EngineVideo = EngineVideo().apply {
    isChapter = true
    this.title = title
    startTimeMs = startMs
    cardImageUrl = picture
}

/** A row of the engine's player; [videos] can grow afterwards, as the engine's do. */
internal fun engineGroup(
    id: Int,
    videos: List<EngineVideo>,
    title: String = "Suggestions",
    nextPage: String? = null,
): VideoGroup {
    val page = fake<MediaGroup>("getNextPageKey" to nextPage, "getMediaItems" to emptyList<MediaItem>(), "getType" to 0)
    return VideoGroup.from(VideoGroup.from(videos), page).also {
        it.id = id
        it.title = title
    }
}
