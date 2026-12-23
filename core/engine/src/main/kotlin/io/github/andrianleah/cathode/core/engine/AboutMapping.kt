package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.ChatMessage
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Pages
import kotlinx.coroutines.flow.Flow
import java.util.Locale

/** This without the space around it, or null when nothing else is there. */
internal fun String?.unlessBlank(): String? = this?.trim()?.takeIf(String::isNotEmpty)

/** What the service says of a video, in the TV's language; [comments] and [chat] open those of a key. */
internal fun MediaItemMetadata.toAbout(comments: (key: String) -> Pages<Comment>, chat: (key: String) -> Flow<ChatMessage>): About {
    val locale = Locale.getDefault()
    return About(
        channel = channelId.unlessBlank()?.let { Channel(it, author.orEmpty(), subscriberCount.orEmpty(), authorImageUrl.unlessBlank()) },
        likes = likeCount.unlessBlank(),
        views = viewCount.unlessBlank()?.let { countIn(it, locale) },
        published = publishedDate.unlessBlank()?.let { dateIn(it, locale) },
        description = description.unlessBlank().orEmpty(),
        comments = commentsKey.unlessBlank()?.let(comments),
        chat = liveChatKey.unlessBlank()?.takeIf { isLive || isUpcoming }?.let(chat), // The chat of a stream that is over has a key too.
    )
}
