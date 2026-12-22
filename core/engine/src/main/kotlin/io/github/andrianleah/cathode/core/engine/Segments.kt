package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind

/** The marked parts Cathode shows. Left out: filler, which is a matter of taste, and highlights, which are not a part. */
private val KINDS = mapOf(
    SponsorSegment.CATEGORY_SPONSOR to SegmentKind.Sponsor,
    SponsorSegment.CATEGORY_SELF_PROMO to SegmentKind.SelfPromotion,
    SponsorSegment.CATEGORY_INTRO to SegmentKind.Intro,
    SponsorSegment.CATEGORY_OUTRO to SegmentKind.Outro,
    SponsorSegment.CATEGORY_INTERACTION to SegmentKind.Reminder,
    SponsorSegment.CATEGORY_PREVIEW_RECAP to SegmentKind.Recap,
    SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC to SegmentKind.NotMusic,
)

/** What to ask the service of marked parts for. */
internal val MARKED_CATEGORIES: Set<String> = KINDS.keys

/** Below this, a part is over before you find the button that skips it. */
private const val SHORTEST_MS = 5_000L

/** The parts to skip, in order: of a kind, those that overlap or touch are one. */
internal fun List<SponsorSegment>.toSegments(): List<Segment> = filterNot { it.action == SponsorSegment.ACTION_MUTE }
    .mapNotNull { part -> KINDS[part.category]?.let { Segment(it, part.startMs, part.endMs) } }
    .groupBy { it.kind }
    .flatMap { (_, parts) -> parts.sortedBy { it.startMs }.joined() }
    .filter { it.endMs - it.startMs >= SHORTEST_MS }
    .sortedBy { it.startMs }

private fun List<Segment>.joined(): List<Segment> = fold(emptyList()) { joined, part ->
    val last = joined.lastOrNull()
    if (last == null || part.startMs > last.endMs) {
        joined + part
    } else {
        joined.dropLast(1) + last.copy(endMs = maxOf(last.endMs, part.endMs))
    }
}
