package io.github.andrianleah.cathode.feature.subscriptions

import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.NextPage
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoPage
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.AccountSamples.livingRoom
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
class VisitsTest {
    private val start = 1_800_000_000_000
    private var now = start
    private val context = RuntimeEnvironment.getApplication()

    /** Each time read anew, as after the app has stopped. */
    private val visits get() = Visits(context) { now }

    private fun after(time: Duration) {
        now += time.inWholeMilliseconds
    }

    private fun video(id: String, badge: Badge? = null) = Video(id, id, "", "", badge, null, null)
    private fun videos(vararg ids: String) = ids.map { video(it) }

    @Test
    fun `a visit knows the one before it, of the same account`() {
        assertNull(visits.begin(maya, videos("a", "b")))

        after(2.days)

        assertNull(visits.begin(livingRoom, videos("z")))
        assertEquals(Visit(start, setOf("a", "b")), visits.begin(maya, videos("c", "a")))
    }

    @Test
    fun `within half an hour it is still the same visit`() {
        visits.begin(maya, videos("a"))
        after(1.days)
        val before = visits.begin(maya, videos("b", "a"))

        after(29.minutes)
        assertEquals(before, visits.begin(maya, videos("c", "b", "a")))
        after(29.minutes)
        assertEquals(before, visits.begin(maya, videos("c", "b", "a")))

        after(1.hours)
        assertEquals(setOf("a", "b", "c"), visits.begin(maya, videos("d"))?.videos)
    }

    @Test
    fun `a visit from the future is none, as when the clock was wrong`() {
        visits.begin(maya, videos("a"))
        after((-1).days)
        assertNull(visits.begin(maya, videos("b")))

        after(1.hours)
        assertEquals(setOf("b"), visits.begin(maya, videos("c"))?.videos)
    }

    @Test
    fun `it keeps sixty videos`() {
        visits.begin(maya, List(75) { video("$it") })
        after(1.days)

        assertEquals(List(60) { "$it" }.toSet(), visits.begin(maya, videos("a"))?.videos)
    }

    private val next = NextPage { VideoPage(emptyList(), null) }

    private fun VideoRow.sections(vararg known: String) =
        since(Visit(start, known.toSet())) { "before" }.map { section -> section.title to section.cards.joinToString("") { it.id } }

    @Test
    fun `the last visit's heading stands before the first video that was there then`() {
        val row = VideoRow("", videos("n", "e", "w", "s", "a", "b"), next)

        assertEquals(listOf("" to "news", "before" to "ab"), row.sections("a", "b"))
        assertEquals(listOf(null, next), row.since(Visit(start, setOf("a"))) { "" }.map { it.next })
        assertEquals(listOf("" to "news", "before" to "ab"), row.sections("b", "a", "gone"))
    }

    @Test
    fun `streams that are still on do not count`() {
        val stream = video("L", Badge.Live)
        val fresh = VideoRow("", listOf(stream) + videos("n", "a"))
        assertEquals(listOf("" to "Ln", "before" to "a"), fresh.sections("L", "a"))

        val nothing = VideoRow("", listOf(stream) + videos("a", "b"))
        assertEquals(listOf("" to "Lab"), nothing.sections("L", "a", "b"))
        assertEquals(listOf("" to "L", "before" to "ab"), nothing.sections("a", "b"))
    }

    @Test
    fun `without a visit, or with nothing or everything new, there is no heading`() {
        val row = VideoRow("", videos("a", "b"), next)

        assertSame(row, row.since(null) { "before" }.single())
        assertSame(row, row.since(Visit(start, emptySet())) { "before" }.single())
        assertSame(row, row.since(Visit(start, setOf("a", "b"))) { "before" }.single())
    }

    @Test
    fun `it says how long ago the visit was`() {
        fun said(ago: Duration) = context.resources.lastVisit(ago)

        assertEquals("Your last visit, 45 minutes ago", said(45.minutes))
        assertEquals("Your last visit, 1 hour ago", said(1.hours + 59.minutes))
        assertEquals("Your last visit, 1 day ago", said(47.hours))
        assertEquals("Your last visit, 2 days ago", said(2.days))
        assertEquals("Your last visit, 13 days ago", said(13.days))
        assertEquals("Your last visit, 2 weeks ago", said(14.days))
        assertEquals("Your last visit, 2 months ago", said(60.days))
    }

    @Test
    fun `where a number changes the word, the word is right`() {
        // 21 is said of minutes: after 14 days it counts weeks.
        fun said(language: String, before: String, after: String): List<String> {
            RuntimeEnvironment.setQualifiers("+$language")
            return (listOf(1, 2, 5, 12).map { it.days } + listOf(1, 2, 5, 12, 21).map { it.minutes })
                .map { context.resources.lastVisit(it).removeSurrounding(before, after) }
        }

        assertEquals(
            listOf("1 день", "2 дня", "5 дней", "12 дней", "1 минуту", "2 минуты", "5 минут", "12 минут", "21 минуту"),
            said("ru", "Вы заходили ", " назад"),
        )
        assertEquals(
            listOf("1 день", "2 дні", "5 днів", "12 днів", "1 хвилину", "2 хвилини", "5 хвилин", "12 хвилин", "21 хвилину"),
            said("uk", "Ви заходили ", " тому"),
        )
        assertEquals(
            listOf("1 dzień", "2 dni", "5 dni", "12 dni", "1 minutę", "2 minuty", "5 minut", "12 minut", "21 minut"),
            said("pl", "Ostatnia wizyta: ", " temu"),
        )
    }
}
