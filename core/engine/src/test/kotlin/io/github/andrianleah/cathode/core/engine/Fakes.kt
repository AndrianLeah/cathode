package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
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
)

internal fun group(title: String?, vararg items: MediaItem, nextPage: String? = null): MediaGroup =
    fake("getTitle" to title, "getMediaItems" to items.toList(), "getNextPageKey" to nextPage)
