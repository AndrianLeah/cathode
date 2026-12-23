package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.CommentsService
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Page
import io.reactivex.Observable
import io.reactivex.subjects.PublishSubject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** With what the service was seen to answer on 2026-12-23; the words are made up. */
@RunWith(RobolectricTestRunner::class)
class EngineCommentsTest {
    private val asked = mutableListOf<String>()
    private val pages = mutableMapOf<String, Observable<CommentGroup>>()
    private val service = object : CommentsService by fake<CommentsService>() {
        override fun getCommentsObserve(key: String): Observable<CommentGroup> = pages.getValue(key).also { asked += key }
    }
    private val comments = EngineComments({ service }, Dispatchers.Unconfined)

    private fun page(key: String, vararg items: CommentItem?, next: String? = null) {
        pages[key] = Observable.just(fake<CommentGroup>("getComments" to items.toList(), "getNextCommentsKey" to next))
    }

    private fun comment(
        id: String?, text: String? = "Text of $id", author: String? = "Frost and Fern", picture: String? = "picture",
        age: String? = "3 months ago", likes: String? = "1.2K", replies: String? = null, repliesKey: String? = null,
    ): CommentItem = fake(
        "getId" to id, "getMessage" to text, "getAuthorName" to author, "getAuthorPhoto" to picture, "getPublishedDate" to age,
        "getLikeCount" to likes, "getReplyCount" to replies, "getNestedCommentsKey" to repliesKey,
        "isEmpty" to (replies == null || repliesKey == null),
    )

    private suspend fun load(key: String = "first"): Page<Comment> = comments.of(key).load()

    @Test
    fun `twenty come at a time, until the last ones`() = runTest {
        page("first", *Array(20) { comment("$it") }, next = "second")
        page("second", comment("20"))

        val first = load()
        assertEquals(List(20) { "$it" }, first.items.map { it.id })
        assertEquals(listOf("first"), asked)

        val second = assertNotNull(first.next).load()
        assertEquals(listOf("20"), second.items.map { it.id })
        assertNull(second.next)
    }

    @Test
    fun `a comment is what the service says of it`() = runTest {
        page("first", comment("a", "Paused at 14:31"), next = "")

        val page = load()

        assertEquals(Comment("a", "Frost and Fern", "picture", "3 months ago", "Paused at 14:31", "1.2K", null), page.items.single())
        assertNull(page.next)
    }

    @Test
    fun `what a comment does not have is empty`() = runTest {
        page("first", comment("a", author = null, picture = "", age = null, likes = null))

        assertEquals(Comment("a", "", null, "", "Text of a", "", null), load().items.single())
    }

    @Test
    fun `a comment leads to its replies, the first of which is nothing`() = runTest {
        page("first", comment("a", replies = "24\u00A0replies", repliesKey = "replies"), comment("b", replies = "3 replies"))
        page("replies", comment(null, null, null, null, null, null), comment("c"), next = "more replies")

        val (a, b) = load().items
        assertNull(b.replies)
        val replies = assertNotNull(a.replies)
        assertEquals("24 replies", replies.count)
        assertEquals(listOf("first"), asked)

        val page = replies.pages.load()
        assertEquals(listOf("c"), page.items.map { it.id })
        assertNotNull(page.next)
    }

    @Test
    fun `what says nothing, or comes twice, is left out`() = runTest {
        page("first", comment("a"), comment("b", text = " \n"), comment("c", text = null), null, comment("a", "again"), comment(null), comment("d"))

        assertEquals(listOf("Text of a", "Text of d"), load().items.map { it.text })
    }

    @Test
    fun `no answer is a failure, and a page can be asked for again`() = runTest {
        pages["first"] = Observable.empty()
        val first = comments.of("first")
        assertFailsWith<NoSuchElementException> { first.load() }
        pages["first"] = Observable.error(IOException("Text of a"))
        assertFailsWith<IOException> { first.load() }

        page("first", comment("a"))
        assertEquals(1, first.load().items.size)
        assertTrue(ShadowLog.getLogs().none { "Text of" in it.msg.orEmpty() }, "What people write is in the log")
    }

    @Test
    fun `nobody waits any more, and it no longer asks`() = runTest {
        val answer = PublishSubject.create<CommentGroup>()
        pages["first"] = answer
        val load = async(start = CoroutineStart.UNDISPATCHED) { load() }
        assertTrue(answer.hasObservers())

        load.cancelAndJoin()

        assertFalse(answer.hasObservers())
    }
}
