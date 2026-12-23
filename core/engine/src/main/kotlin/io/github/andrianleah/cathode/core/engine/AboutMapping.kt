package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.ChatMessage
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Pages
import kotlinx.coroutines.flow.Flow
import java.util.Locale

private fun String?.orNull(): String? = this?.trim()?.takeIf(String::isNotEmpty)

/** What the service says of a video, in the TV's language; [comments] and [chat] open those of a key. */
internal fun MediaItemMetadata.toAbout(comments: (key: String) -> Pages<Comment>, chat: (key: String) -> Flow<ChatMessage>): About {
    val locale = Locale.getDefault()
    return About(
        channel = channelId.orNull()?.let { Channel(it, author.orEmpty(), subscriberCount.orEmpty(), authorImageUrl.orNull()) },
        likes = likeCount.orNull(),
        views = viewCount.orNull()?.let { countIn(it, locale) },
        published = publishedDate.orNull()?.let { dateIn(it, locale) },
        description = description.orNull().orEmpty(),
        comments = commentsKey.orNull()?.let(comments),
        chat = liveChatKey.orNull()?.takeIf { isLive || isUpcoming }?.let(chat), // The chat of a stream that is over has a key too.
    )
}
