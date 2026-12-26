package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.cathode.core.designsystem.component.ChapterCard
import io.github.andrianleah.cathode.core.designsystem.component.chapterGrowth
import io.github.andrianleah.cathode.core.designsystem.component.chapterHeight
import io.github.andrianleah.cathode.core.designsystem.component.chapterWidth
import io.github.andrianleah.cathode.core.designsystem.component.handleMiddle
import io.github.andrianleah.cathode.core.designsystem.picture.CardPicture
import io.github.andrianleah.cathode.core.designsystem.picture.PreviewPicture
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.feed.CardStrip
import io.github.andrianleah.cathode.core.feed.StripSizes
import io.github.andrianleah.cathode.core.model.Chapter
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Preview
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import kotlinx.coroutines.flow.collectLatest

/** From the screen's bottom to what stands over the seek bar while you seek. */
private val OVER_BAR = UNDER_SEEKING + Size.seekHandleHeight + Space.step10

private val CHAPTERS = StripSizes(chapterWidth, chapterGrowth, Space.cardGap, Space.playerSide)

/** Where in the video you aim: at its chapters, or, when it has none, at the moment's own picture. */
@Composable
internal fun BoxScope.Aim(player: Player, state: PlayerState, aim: () -> Progress) =
    if (state.chapters.isEmpty()) MomentPicture(player, state, aim, Modifier.align(Alignment.BottomStart).padding(bottom = OVER_BAR))
    else ChapterStrip(state.chapters, aim, Modifier.align(Alignment.BottomStart).padding(bottom = OVER_BAR))

/** The chapters side by side, the one you aim at larger. */
@Composable
private fun ChapterStrip(chapters: List<Chapter>, aim: () -> Progress, modifier: Modifier) = key(chapters) {
    val current by remember { derivedStateOf { chapters.indexOfLast { it.startMs <= aim().positionMs }.coerceAtLeast(0) } }
    CardStrip(chapters.size, current, CHAPTERS, chapterHeight, modifier) { index, isCurrent, place ->
        val chapter = chapters[index]
        ChapterCard(
            chapter.title, chapter.startMs, { CardPicture(chapter.pictureUrl, it.testTag("picture")) }, isCurrent,
            place.testTag("chapter $index"),
        )
    }
}

/** The picture of the moment you aim at, over the seek bar's handle but never past the bar's ends. */
@Composable
private fun MomentPicture(player: Player, state: PlayerState, aim: () -> Progress, modifier: Modifier) {
    val aimed by rememberUpdatedState(aim)
    var preview by remember { mutableStateOf<Preview?>(null) }
    LaunchedEffect(player) { snapshotFlow { aimed().positionMs }.collectLatest { preview = player.preview(it) } }
    val inset = rememberBarInset(state, aim)
    Box(modifier.padding(horizontal = Space.playerSide + inset)) {
        PreviewPicture(
            preview,
            Modifier
                .graphicsLayer {
                    val bar = (Size.player - inset * 2).toPx()
                    translationX = (handleMiddle(aimed().part, bar) - size.width / 2).coerceIn(0f, bar - size.width)
                }
                .testTag("preview")
                .size(Size.momentWidth, Size.momentHeight),
        )
    }
}

/** Below this, a part is over before you find the button that skips it. */
private const val SHORTEST_MS = 5_000L

/** The parts that show, by a colour and a button: a shorter one is only ever skipped by itself. */
internal fun List<Segment>.shown(): List<Segment> = filter { it.endMs - it.startMs >= SHORTEST_MS }

/** The marked part at [positionMs]: of two that meet or overlap, the one that began last. */
internal fun List<Segment>.at(positionMs: Long): Segment? = lastOrNull { positionMs >= it.startMs && positionMs < it.endMs }

internal val SegmentKind.partName: Int
    get() = when (this) {
        SegmentKind.Sponsor -> R.string.player_part_sponsor
        SegmentKind.SelfPromotion -> R.string.player_part_self_promotion
        SegmentKind.Reminder -> R.string.player_part_reminder
        SegmentKind.Intro -> R.string.player_part_intro
        SegmentKind.Outro -> R.string.player_part_outro
        SegmentKind.Recap -> R.string.player_part_recap
        SegmentKind.NotMusic -> R.string.player_part_not_music
    }
