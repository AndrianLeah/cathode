package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.ChatMessage
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Figure
import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class AboutMappingTest {
    private val before = Locale.getDefault()
    private val comments = mutableMapOf<String, Pages<Comment>>()
    private val chats = mutableMapOf<String, Flow<ChatMessage>>()

    @BeforeTest
    fun `the TV speaks Italian, and Cathode English`() = Locale.setDefault(Locale.ITALY)

    @AfterTest
    fun `and then what it spoke`() = Locale.setDefault(before)

    private fun about(
        channelId: String? = "UCpolar",
        author: String? = "Polar Notes",
        subscribers: String? = "1.2M subscribers",
        picture: String? = "picture",
        likes: String? = "84K",
        views: String? = "2.3M views",
        published: String? = "Published on Aug 21, 2026",
        description: String? = "Nine nights of cloud, and then this.",
        commentsKey: String? = "comments",
        chatKey: String? = null,
        live: Boolean = false,
        upcoming: Boolean = false,
    ): About = fake<MediaItemMetadata>(
        "getChannelId" to channelId, "getAuthor" to author, "getSubscriberCount" to subscribers, "getAuthorImageUrl" to picture,
        "getLikeCount" to likes, "getViewCount" to views, "getPublishedDate" to published, "getDescription" to description,
        "getCommentsKey" to commentsKey, "getLiveChatKey" to chatKey, "isLive" to live, "isUpcoming" to upcoming,
    ).toAbout(
        Locale.US,
        comments = { key -> comments.getOrPut(key) { Pages { Page(emptyList(), null) } } },
        chat = { key -> chats.getOrPut(key) { emptyFlow() } },
    )

    @Test
    fun `all the service says of a video`() = assertEquals(
        About(
            channel = Channel("UCpolar", "Polar Notes", "1.2M subscribers", "picture"),
            likes = "84K",
            views = Figure("2.3M views", "2.3M"),
            published = Figure("Published on Aug 21, 2026", "Aug 21, 2026"),
            description = "Nine nights of cloud, and then this.",
            comments = about().comments,
            chat = null,
        ),
        about(),
    )

    @Test
    fun `what it does not say is null, or empty`() {
        val nothing = About(null, null, null, null, "", null, null)

        assertEquals(nothing, about(null, null, null, null, null, null, null, null, null, null))
        assertEquals(nothing, about("", "", "", "", "", " ", "", "", "", ""))
    }

    @Test
    fun `comments that are turned off are null`() = assertEquals(null, about(commentsKey = null).comments)

    @Test
    fun `there is a chat only while a stream is live or about to be`() {
        assertEquals(chats.getOrPut("chat") { emptyFlow() }, about(chatKey = "chat", live = true).chat)
        assertEquals(chats["chat"], about(chatKey = "chat", upcoming = true).chat)

        val over = about(chatKey = "chat")
        assertEquals(null, over.chat)
        assertEquals(comments["comments"], over.comments)
    }

    @Test
    fun `a channel without an id leads nowhere`() = assertEquals(null, about(channelId = null).channel)

    @Test
    fun `a channel can have no name, no picture and nobody`() =
        assertEquals(Channel("UCpolar", "", "", null), about(author = null, subscribers = null, picture = null).channel)
}
