package io.github.andrianleah.cathode.core.model

/** What a part of a video is, that its viewers marked for others to skip. Kept by name: never rename one. */
enum class SegmentKind { Sponsor, SelfPromotion, Intro, Outro, Reminder, Recap, NotMusic }

/** A marked part of a video. */
data class Segment(val kind: SegmentKind, val startMs: Long, val endMs: Long)
