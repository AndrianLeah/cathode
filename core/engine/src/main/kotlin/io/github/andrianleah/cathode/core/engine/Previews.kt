package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemStoryboard
import io.github.andrianleah.cathode.core.model.Preview
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** The small picture of a moment: its sheet, and its place on it. Past the last picture of the video, the last one. */
internal fun MediaItemStoryboard.previewAt(positionMs: Long, durationMs: Long): Preview? {
    // Asked first: the engine's sheets know their addresses only after their size.
    val size = groupSize ?: return null
    val sheetMs = groupDurationMS
    if (size.durationEachMS <= 0 || sheetMs <= 0 || size.colCount <= 0) return null
    val moment = if (durationMs > 0) positionMs.coerceAtMost(durationMs - 1) else positionMs
    val at = moment.coerceAtLeast(0)
    val index = (at % sheetMs / size.durationEachMS).toInt()
    return Preview(
        sheetUrl = getGroupUrl((at / sheetMs).toInt()),
        column = index % size.colCount,
        row = index / size.colCount,
        columns = size.colCount,
        rows = size.rowCount,
    )
}

/**
 * The sheets of the video that plays, asked for once with [load], in [scope]: who seeks asks for a picture and drops the
 * question at the next step, which must not drop the sheets. A failure is not kept.
 */
internal class Storyboards(
    private val scope: CoroutineScope,
    private val load: suspend (videoId: String) -> MediaItemStoryboard?,
) {
    private var videoId: String? = null
    private var asked: Deferred<Result<MediaItemStoryboard?>>? = null

    suspend fun of(videoId: String): MediaItemStoryboard? {
        val answer = asked.takeIf { this.videoId == videoId } ?: scope.async { runCatching { load(videoId) } }
        this.videoId = videoId
        asked = answer
        val result = answer.await()
        if (result.isFailure && asked === answer) asked = null
        return result.getOrNull()
    }
}
