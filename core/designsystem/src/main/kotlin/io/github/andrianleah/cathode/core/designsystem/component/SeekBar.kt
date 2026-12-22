package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.SegmentKind
import kotlin.math.round
import androidx.compose.ui.geometry.Size as Area

/** A part of a video that its viewers marked, from [start] to [end] of its length, 0 to 1. */
@Immutable
data class Mark(val start: Float, val end: Float, val kind: SegmentKind)

/**
 * Where you are in a video: a wave for what you have watched, still as all of Cathode's, then a track, lighter up to where
 * the video is loaded. Chapters, which begin at [edges], are gaps in it, and [marks] colour it. [position] and [loaded] go
 * from 0 to 1, or are NaN when nobody knows; they are read as the bar is drawn, so nothing is composed while they move.
 */
@Composable
fun SeekBar(
    position: () -> Float,
    loaded: () -> Float,
    edges: List<Float>,
    marks: List<Mark>,
    handle: Boolean,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier.height(Size.seekHandleHeight).drawWithCache {
            val chapters = chapters(edges)
            val runs = runs(marks)
            val stroke = Stroke(Size.seekThickness.toPx(), cap = StrokeCap.Round)
            onDrawBehind {
                val middle = handleMiddle(position(), size.width)
                val gap = Size.progressGap.toPx()
                val clear = if (handle) Size.seekHandleWidth.toPx() / 2 + gap else gap / 2
                val upTo = loaded().fraction() * size.width
                chapters.forEach { chapter(it, runs, stroke, middle, clear, upTo, handle) }
                if (handle) handle(middle)
            }
        },
    )
}

/** Where the handle's middle is on a bar [width] wide: on whole pixels, and never past the bar's ends. */
internal fun Density.handleMiddle(position: Float, width: Float): Float {
    val half = Size.seekHandleWidth.toPx() / 2
    return round(position.fraction() * width).coerceIn(half, width - half)
}

private fun Float.fraction() = if (isNaN()) 0f else coerceIn(0f, 1f)

private val SegmentKind.color: Color
    get() = when (this) {
        SegmentKind.Sponsor, SegmentKind.SelfPromotion, SegmentKind.Reminder -> CathodeColor.markPromotion
        SegmentKind.Intro, SegmentKind.Outro, SegmentKind.Recap -> CathodeColor.markBookend
        SegmentKind.NotMusic -> CathodeColor.markNotMusic
    }

/** A stretch of the bar between two gaps, in px, and the wave last drawn along it. */
private class Chapter(val start: Float, val end: Float) {
    val wave = Path()
    var waveEnd = Float.NaN
}

/** The chapter's wave from its start to [end], round ends included: made again only when it ends somewhere else. */
private fun DrawScope.wave(chapter: Chapter, end: Float): Path {
    if (chapter.waveEnd != end) {
        val round = Size.seekThickness.toPx() / 2
        chapter.wave.rewind()
        chapter.wave.swing(chapter.start + round, end - round, size.height / 2, Size.seekWavelength.toPx() / 2, Size.seekAmplitude.toPx())
        chapter.waveEnd = end
    }
    return chapter.wave
}

/** A sine around [middle]: one bend for each half of a wave, [half] wide, and the last cut where it has to end. */
private fun Path.swing(from: Float, to: Float, middle: Float, half: Float, amplitude: Float) {
    moveTo(from, middle)
    var x = from
    var top = -amplitude * BEND_HEIGHT
    while (x < to) {
        // De Casteljau: the part up to t of the bend through (0, 0), (BEND, top), (1 - BEND, top) and (1, 0).
        val t = bendAt((to - x) / half)
        val x1 = BEND * t
        val x2 = lerp(x1, lerp(BEND, 1 - BEND, t), t)
        val y1 = top * t
        val y2 = lerp(y1, top, t)
        val y3 = lerp(y2, lerp(top, top * (1 - t), t), t)
        cubicTo(x + x1 * half, middle + y1, x + x2 * half, middle + y2, minOf(x + half, to), middle + y3)
        x += half
        top = -top
    }
}

/** How far along a bend its point at [across] of its width is. */
private fun bendAt(across: Float): Float {
    if (across >= 1f) return 1f
    var low = 0f
    var high = 1f
    repeat(BEND_STEPS) {
        val t = (low + high) / 2
        val x = 3 * (1 - t) * t * ((1 - t) * BEND + t * (1 - BEND)) + t * t * t
        if (x < across) low = t else high = t
    }
    return low
}

/** Half a sine as a cubic: how far in its two handles stand, and how much higher than the sine they are. */
private const val BEND = 0.3642f
private const val BEND_HEIGHT = 4f / 3
private const val BEND_STEPS = 12

/** A stretch of the bar in one colour of [kind], or in the bar's own when null. */
private class Run(val start: Float, val end: Float, val kind: SegmentKind?)

/** The stretches between the [edges], but for those too near each other, or to an end, to have one between them. */
private fun CacheDrawScope.chapters(edges: List<Float>): List<Chapter> {
    val gap = Size.progressGap.toPx()
    val least = gap + Size.seekThickness.toPx()
    val inside = mutableListOf(0f)
    for (edge in edges.map { round(it.fraction() * size.width) }.sorted()) {
        if (edge - inside.last() >= least && size.width - edge >= least) inside += edge
    }
    return inside.mapIndexed { index, edge ->
        Chapter(
            start = if (index == 0) 0f else edge + gap / 2,
            end = inside.getOrNull(index + 1)?.let { it - gap / 2 } ?: size.width,
        )
    }
}

/** The whole bar in stretches of one colour. Where marks overlap, the one that began last shows. */
private fun CacheDrawScope.runs(marks: List<Mark>): List<Run> {
    val least = Size.seekThickness.toPx()
    val placed = marks.filter { it.start < it.end && it.start < 1f && it.end > 0f }.sortedBy { it.start }.map {
        var start = round(it.start.fraction() * size.width)
        var end = round(it.end.fraction() * size.width)
        if (end - start < least) {
            start = round((start + end - least) / 2).coerceIn(0f, size.width - least)
            end = start + least
        }
        Run(start, end, it.kind)
    }
    val cuts = (placed.flatMap { listOf(it.start, it.end) } + 0f + size.width).distinct().sorted()
    return cuts.zipWithNext { start, end -> Run(start, end, placed.lastOrNull { it.start <= start && it.end >= end }?.kind) }
}

/**
 * One chapter: the wave up to [clear] before [middle], the track from [clear] after it. Of the two, one that would be too
 * short to have round ends leaves its place to the other, but not under a handle.
 */
private fun DrawScope.chapter(
    chapter: Chapter, runs: List<Run>, stroke: Stroke, middle: Float, clear: Float, loaded: Float, handle: Boolean,
) {
    val least = Size.seekThickness.toPx()
    var watched = (middle - clear).coerceAtMost(chapter.end)
    var rest = (middle + clear).coerceAtLeast(chapter.start)
    if (watched - chapter.start < least) {
        watched = chapter.start
        if (!handle) rest = chapter.start
    }
    if (chapter.end - rest < least) {
        rest = chapter.end
        if (!handle && watched > chapter.start) watched = chapter.end
    }
    if (watched > chapter.start) {
        val wave = wave(chapter, watched)
        along(runs, chapter.start, watched) { kind -> drawPath(wave, kind?.color ?: SysColor.primary, style = stroke) }
    }
    if (rest < chapter.end) {
        val lighter = round(loaded).coerceAtMost(chapter.end)
        along(runs, rest, chapter.end) { kind ->
            line(kind?.color ?: CathodeColor.track, rest, chapter.end)
            if (kind == null && lighter - rest >= least) line(CathodeColor.loaded, rest, lighter)
        }
    }
}

/** Draws each run's own stretch of what lies between [start] and [end], cut straight where the next one begins. */
private inline fun DrawScope.along(runs: List<Run>, start: Float, end: Float, draw: DrawScope.(SegmentKind?) -> Unit) {
    for (run in runs) {
        if (run.end <= start || run.start >= end) continue
        if (run.start <= start && run.end >= end) draw(run.kind) else clipRect(run.start, 0f, run.end, size.height) { draw(run.kind) }
    }
}

private fun DrawScope.line(color: Color, from: Float, to: Float) {
    val thickness = Size.seekThickness.toPx()
    drawRoundRect(color, Offset(from, (size.height - thickness) / 2), Area(to - from, thickness), CornerRadius(thickness / 2))
}

private fun DrawScope.handle(middle: Float) {
    val width = Size.seekHandleWidth.toPx()
    drawRoundRect(SysColor.inverseSurface, Offset(middle - width / 2, 0f), Area(width, size.height), CornerRadius(width / 2))
}
