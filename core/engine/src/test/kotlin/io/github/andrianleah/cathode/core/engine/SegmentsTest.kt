package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SegmentsTest {
    private fun marked(category: String, startS: Int, endS: Int, action: String? = SponsorSegment.ACTION_SKIP): SponsorSegment =
        fake("getCategory" to category, "getStartMs" to startS * 1_000L, "getEndMs" to endS * 1_000L, "getAction" to action)

    private fun segment(kind: SegmentKind, startS: Int, endS: Int) = Segment(kind, startS * 1_000L, endS * 1_000L)

    @Test
    fun `each kind has its name, in the order they come`() {
        val categories = listOf(
            SponsorSegment.CATEGORY_INTRO, SponsorSegment.CATEGORY_SPONSOR, SponsorSegment.CATEGORY_SELF_PROMO, SponsorSegment.CATEGORY_INTERACTION,
            SponsorSegment.CATEGORY_PREVIEW_RECAP, SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC, SponsorSegment.CATEGORY_OUTRO,
        )

        val segments = categories.mapIndexed { i, it -> marked(it, i * 100, i * 100 + 20) }.shuffled().toSegments()

        assertEquals(
            listOf(
                SegmentKind.Intro, SegmentKind.Sponsor, SegmentKind.SelfPromotion, SegmentKind.Reminder, SegmentKind.Recap, SegmentKind.NotMusic,
                SegmentKind.Outro,
            ),
            segments.map { it.kind },
        )
        assertEquals(segment(SegmentKind.Sponsor, 100, 120), segments[1])
        assertEquals(categories.toSet(), MARKED_CATEGORIES)
    }

    @Test
    fun `filler, highlights, muted parts and what is over at once are left out`() {
        val segments = listOf(
            marked(SponsorSegment.CATEGORY_FILLER, 0, 60), marked(SponsorSegment.CATEGORY_POI_HIGHLIGHT, 70, 90),
            marked(SponsorSegment.CATEGORY_INTERACTION, 100, 101), marked(SponsorSegment.CATEGORY_SPONSOR, 200, 230, SponsorSegment.ACTION_MUTE),
            marked(SponsorSegment.CATEGORY_SPONSOR, 300, 305, action = null),
            fake("getCategory" to SponsorSegment.CATEGORY_INTRO, "getStartMs" to 0L, "getEndMs" to 999L, "getAction" to SponsorSegment.ACTION_SKIP),
        ).toSegments()

        assertEquals(listOf(segment(SegmentKind.Reminder, 100, 101), segment(SegmentKind.Sponsor, 300, 305)), segments)
        assertFalse(SponsorSegment.CATEGORY_FILLER in MARKED_CATEGORIES)
    }

    @Test
    fun `parts of a kind that overlap or touch are one`() {
        val segments = listOf(
            marked(SponsorSegment.CATEGORY_SPONSOR, 10, 30), marked(SponsorSegment.CATEGORY_SPONSOR, 20, 25),
            marked(SponsorSegment.CATEGORY_SPONSOR, 30, 33), marked(SponsorSegment.CATEGORY_SELF_PROMO, 28, 40),
            marked(SponsorSegment.CATEGORY_SPONSOR, 50, 60),
        ).toSegments()

        assertEquals(
            listOf(segment(SegmentKind.Sponsor, 10, 33), segment(SegmentKind.SelfPromotion, 28, 40), segment(SegmentKind.Sponsor, 50, 60)),
            segments,
        )
    }
}
