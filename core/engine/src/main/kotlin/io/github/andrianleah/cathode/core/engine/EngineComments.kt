package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.CommentsService
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import io.github.andrianleah.cathode.core.model.Replies
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.rx2.awaitFirst
import kotlinx.coroutines.withContext

/** What people write about a video, and their answers, from the engine. None of it is ever logged, nor who wrote it. */
internal class EngineComments(
    private val service: () -> CommentsService,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Those that [key] opens: a video's, the answers to one of them, or what follows a page. */
    fun of(key: String): Pages<Comment> = Pages {
        val group = withContext(io) { service().getCommentsObserve(key).awaitFirst() }
        Page(
            items = group.comments.orEmpty().mapNotNull { it?.toComment() }.distinctBy(Comment::id),
            next = group.nextCommentsKey.unlessBlank()?.let(::of),
        )
    }

    /** Null when it says nothing, as the first of the answers does. */
    private fun CommentItem.toComment(): Comment? {
        return Comment(
            id = id.unlessBlank() ?: return null,
            author = authorName.unlessBlank().orEmpty(),
            pictureUrl = authorPhoto.unlessBlank(),
            age = publishedDate.unlessBlank().orEmpty(),
            text = message.unlessBlank() ?: return null,
            likes = likeCount.unlessBlank().orEmpty(),
            replies = nestedCommentsKey.unlessBlank()?.takeUnless { isEmpty }
                ?.let { Replies(replyCount.unlessBlank().orEmpty().replace('\u00A0', ' '), of(it)) },
        )
    }
}
