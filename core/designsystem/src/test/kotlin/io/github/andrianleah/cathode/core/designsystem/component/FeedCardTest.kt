package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.get
import io.github.andrianleah.cathode.core.testing.isAbout
import io.github.andrianleah.cathode.core.testing.isOneToRead
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class FeedCardTest {
    @get:Rule val tv = TvRule()

    private var focus by mutableFloatStateOf(0f)
    private var squeeze by mutableFloatStateOf(0f)
    private var narrow by mutableStateOf(false)
    private var passedBy by mutableStateOf(false)
    private var video by mutableStateOf(Samples.home[0].cards[1].copy(pictureUrl = null)) // Two lines, watched.

    /** The card where drawing 01 has the one with the focus. */
    private fun show(focus: Float = 0f, video: Video = this.video) {
        this.focus = focus
        this.video = video
        tv.show {
            CathodeTheme {
                Box(Modifier.offset(356.dp, 76.dp)) { FeedCard(this@FeedCardTest.video, { this@FeedCardTest.focus }, {}, Modifier.testTag("card")) }
            }
        }
    }

    /** A Compact one where drawing 09 has the first at rest; [measured] counts how often it was. */
    private fun showCompact(card: () -> Card = { video }, measured: () -> Unit = {}) = tv.show {
        CathodeTheme {
            Box(Modifier.offset(300.dp, 24.dp)) {
                FeedCard(
                    card(), { focus }, {},
                    Modifier.testTag("card").layout { card, room -> measured(); card.measure(room).run { layout(width, height) { place(0, 0) } } },
                    CardSize.Compact, { squeeze }, narrow, { passedBy },
                )
            }
        }
    }

    private fun lines(look: String) = listOf("title", "channel", "details").map { line -> tv.bounds(line, inside = look).run { top to bottom } }

    /** It closed the app on a TV with Android 9 (issue 25): a scale worked out from the width of a card not measured yet. */
    @Test
    @Config(sdk = [28])
    fun `cards made out of others that were never measured show on Android 9, too`() {
        val kinds = listOf(video, Channel("c", "Channel", "1M", null), Playlist("p", "Playlist", "Somebody", "3 videos", null))
        tv.showMadeOutOf(kinds, then = kinds.toList()) { cards ->
            CathodeTheme {
                Row {
                    for (size in CardSize.entries) for (card in cards) FeedCard(card, { focus }, {}, Modifier.testTag("$size ${card::class.simpleName}"), size)
                }
            }
        }

        assertNear(Rect(0f, 0f, 496f, 279f), tv.bounds("picture", inside = "Default Video"))
        assertNear(Rect(0f, 0f, 380f, 214f), tv.bounds("picture", inside = "Compact Video").run { translate(-left, -top) })
    }

    @Test
    fun `a Compact one is smaller at rest and with the focus`() {
        video = video.copy(watched = null)
        showCompact()
        assertNear(Rect(600f, 48f, 980f, 262f), tv.bounds("picture"), 0.5f)
        assertEquals(listOf(282f to 362f, 370f to 402f, 402f to 434f), lines("at rest"))
        assertEquals(968f to 250f, tv.bounds("badge").run { right to bottom })

        focus = 1f
        assertNear(Rect(600f, 48f, 1060f, 307f), tv.bounds("picture"), 0.5f)
        assertEquals(listOf(327f to 407f, 415f to 447f, 447f to 479f), lines("with the focus"))
        assertEquals(620f, tv.bounds("title", inside = "with the focus").left)
        assertNear(Rect(588f, 36f, 1072f, 499f), tv.drawn(Rect(500f, 0f, 1200f, 700f)) { it == SysColor.surfaceContainer })
        assertEquals(499f - 48f, tv.bounds("card").height)
    }

    @Test
    fun `beside the one with the focus a Compact one is squeezed, its words laid out for that`() {
        video = video.copy(watched = 0.5f, title = "The lookout at the last bend, an hour before sunset")
        showCompact()
        val wide = tv.bounds("title", inside = "at rest").width

        narrow = true
        squeeze = 1f
        assertNear(Rect(600f, 48f, 940f, 239f), tv.bounds("picture"), 0.5f)
        assertEquals(380f to 340f, wide to tv.bounds("title", inside = "at rest").width)
        assertEquals(259f to 339f, lines("at rest")[0])
        assertEquals(928f to 227f, tv.bounds("badge").run { right to bottom })
        val watched = tv.drawn(Rect(500f, 200f, 1100f, 260f)) { it == SysColor.primary }
        assertNear(Rect(607f, 231f, 769f, 239f), watched, 2f) // It begins inside the picture's round corner.
    }

    @Test
    fun `nothing is measured again while a Compact one grows or is squeezed`() {
        var measured = 0
        focus = 0.1f
        showCompact { measured++ }
        tv.compose.waitForIdle()
        val before = measured

        repeat(8) { step ->
            focus = 0.2f + step / 10f
            squeeze = 0.8f - step / 10f
            tv.compose.waitForIdle()
        }

        assertEquals(before, measured)
    }

    @Test
    fun `while a card grows, a service that reads the screen does not make Compose go through all of it at every frame`() {
        tv.turnOnService()
        focus = 0.1f
        showCompact()

        val read = tv.timesReadThrough {
            repeat(8) { step ->
                focus = 0.2f + step / 10f
                squeeze = 0.8f - step / 10f
                tv.compose.waitForIdle()
            }
        }

        assertTrue(read <= 1, "$read times") // By itself it does when things have moved, ten times a second at most.
        assertTrue(tv.timesReadThrough { video = video.copy(title = "Another") } > 0)
    }

    private fun move(focus: Float) = tv.compose.runOnIdle { this.focus = focus }

    @Test
    fun `it grows from its corner, and its tone runs around picture and text`() {
        show(focus = 0f)
        val picture = Rect(712f, 152f, 1208f, 431f)
        assertNear(picture, tv.bounds("picture"), 0.5f)
        assertNear(picture, tv.drawn(picture.inflate(20f)) { it == SysColor.surfaceContainerHighest })

        move(1f)
        assertNear(Rect(712f, 152f, 1296f, 481f), tv.bounds("picture"), 0.5f)
        assertNear(
            Rect(700f, 140f, 1308f, 725f),
            tv.drawn(Rect(600f, 100f, 1400f, 800f)) { it == SysColor.surfaceContainer },
        )
    }

    @Test
    fun `its picture's corners get larger with it`() {
        fun corner(): Int {
            val screen = tv.screen()
            val edge = tv.bounds("picture").topLeft
            return (0..60).first { screen[edge + Offset(it + 0.5f, 0.5f)] == SysColor.surfaceContainerHighest }
        }
        show(focus = 0f)
        val atRest = corner()

        move(1f)
        assertTrue(corner() > atRest + 4, "from $atRest to ${corner()}")
    }

    @Test
    fun `its badge keeps to the picture's corner`() {
        show(focus = 0f)
        assertNear(Rect(0f, 379f, 1196f, 419f), tv.bounds("badge").copy(left = 0f), 0.5f)

        move(1f)
        assertNear(Rect(0f, 421f, 1276f, 461f), tv.bounds("badge").copy(left = 0f), 0.5f)
    }

    @Test
    fun `its own size never changes`() {
        show()
        listOf(0f, 0.5f, 1f).forEach {
            move(it)
            assertEquals(Rect(712f, 152f, 1208f, 725f), tv.bounds("card"), "at $it")
        }

        tv.compose.runOnIdle { video = video.copy(watched = null) }
        assertEquals(545f, tv.bounds("card").height)
    }

    @Test
    fun `while it grows its tone holds the words, and only one of their two looks shows`() {
        show()
        listOf(0.2f, 0.4f, 0.6f, 0.8f).forEach { grown ->
            move(grown)
            val words = tv.bounds("with the focus")
            val under = Rect(800f, words.bottom, 1150f, words.bottom + 2f) // Clear of the round corners.
            assertNear(under, tv.drawn(under) { it != Color.Black }, 0f)

            // The one at rest starts further left: nothing of it is there once the larger one comes.
            val aside = Rect(712f, words.top, words.left - 1f, words.bottom)
            val atRest = runCatching { tv.drawn(aside) { it.red > 0.25f } }.isSuccess
            val larger = runCatching { tv.drawn(words) { it.red > 0.25f && it.red == it.green } }.isSuccess
            assertEquals(grown < 0.4f, atRest, "at rest, at $grown")
            assertEquals(grown > 0.4f, larger && !atRest, "with the focus, at $grown")
        }
    }

    @Test
    fun `the lines stand where the drawing has them`() {
        show(focus = 0f)
        assertEquals(451f to 539f, tv.bounds("title", inside = "at rest").run { top to bottom })
        assertEquals(547f to 579f, tv.bounds("channel", inside = "at rest").run { top to bottom })
        assertEquals(579f to 611f, tv.bounds("details", inside = "at rest").run { top to bottom })

        move(1f)
        assertEquals(529f to 617f, tv.bounds("title", inside = "with the focus").run { top to bottom })
        assertEquals(625f to 665f, tv.bounds("channel", inside = "with the focus").run { top to bottom })
        assertEquals(665f to 705f, tv.bounds("details", inside = "with the focus").run { top to bottom })
        assertEquals(732f, tv.bounds("title", inside = "with the focus").left)
    }

    @Test
    fun `no title changes the card's size or its lines' height`() {
        show(focus = 1f)
        val titles = listOf(
            "🎬🔥 Best moments 🏔️🌌 of the whole year in one single video",
            "한국의 가을 산책 — 북한산 둘레길에서 만난 단풍과 바람 그리고 고요한 시간",
            "رحلة طويلة عبر الصحراء الكبرى من الشمال إلى الجنوب في ثلاثين يومًا كاملة",
            "a".repeat(200),
        )
        titles.forEach { title ->
            tv.compose.runOnIdle { video = video.copy(title = title) }
            assertEquals(573f, tv.bounds("card").height, title)
            assertEquals(88f, tv.bounds("title", inside = "with the focus").height, title)
            assertEquals(625f, tv.bounds("channel", inside = "with the focus").top, title)
        }
    }

    @Test
    fun `a line the service left out leaves no gap`() {
        show(focus = 0f, video = video.copy(title = " ", details = ""))
        assertEquals(451f, tv.bounds("channel", inside = "at rest").top)

        tv.compose.runOnIdle { video = video.copy(title = "Title", channel = "", details = "3.4K watching") }
        assertEquals(451f + 44f + 8f, tv.bounds("details", inside = "at rest").top)
    }

    @Test
    fun `it is one button, read once`() {
        show()
        tv.compose.onNodeWithTag("card")
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertContentDescriptionEquals("Sourdough from scratch, the slow way, Crumb Club, 1.8M views · 8 months ago, 16:20")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
        tv.compose.runOnIdle { video = Video("id", "", "", "", Badge.Live, null, null) }
        tv.compose.onNodeWithTag("card").assertContentDescriptionEquals("LIVE")
    }

    @Test
    fun `a service that reads the screen meets one node, not each of its parts`() {
        show(focus = 1f)
        assertTrue(tv.isOneToRead("card"))
    }

    @Test
    fun `what a card says does not change with how it looks`() {
        fun modifiers() = tv.placed(hasTestTag("card")).single().layoutInfo.getModifierInfo().map { it.modifier }
        showCompact()
        val before = modifiers()

        narrow = true // Composes it again.
        tv.compose.waitForIdle()
        assertEquals(before, modifiers())
    }

    @Test
    fun `while a held key runs past it a card only grows, and gets the rest once that stops`() {
        video = video.copy(watched = null)
        passedBy = true
        focus = 1f
        showCompact()
        assertNear(Rect(600f, 48f, 1060f, 307f), tv.bounds("picture"), 0.5f)
        tv.compose.onNodeWithTag("with the focus", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(Color.Black, tv.colorAt(Offset(594f, 150f)))

        passedBy = false
        tv.compose.waitForIdle()
        tv.compose.onNodeWithTag("with the focus", useUnmergedTree = true).assertExists()
        assertEquals(SysColor.surfaceContainer, tv.colorAt(Offset(594f, 150f)))
    }

    @Test
    fun `at rest it has none of what comes with the focus`() {
        show()
        move(0.03f) // The spring of the card beside it, a little past its end.
        tv.compose.onNodeWithTag("with the focus", useUnmergedTree = true).assertDoesNotExist()

        move(0.06f)
        tv.compose.onNodeWithTag("with the focus", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `its tone is its picture's once it has had the focus`() {
        show(focus = 1f, video = Samples.home[0].cards[1])
        val aside = Rect(700f, 500f, 712f, 640f)
        val tone = Color(0xFF2E2712)
        tv.compose.waitUntil(5_000) { runCatching { tv.drawn(aside) { it == tone } }.isSuccess }

        assertNear(aside, tv.drawn(aside) { it == tone })
    }

    // A channel's and a playlist's

    private val channel = Channel("slow timber", "Slow Timber", "412K subscribers", null)

    /** A card at the place of the first of draft 06, whose focus is [focus]. */
    private fun showOther(card: Card, focus: Float = 0f) {
        this.focus = focus
        tv.show { CathodeTheme { Box(Modifier.offset(88.dp, 104.dp)) { FeedCard(card, { this@FeedCardTest.focus }, {}, Modifier.testTag("card")) } } }
    }

    private fun isAvatar(color: Color) = color == avatarColor("Slow Timber")

    @Test
    fun `a channel's picture has the channel's own shape, in the middle of where a video has its own`() {
        showOther(channel)
        assertNear(Rect(296f, 219.5f, 552f, 475.5f), tv.bounds("picture"), 0.5f)
        val drawn = tv.drawn(Rect(176f, 208f, 672f, 487f), ::isAvatar)
        assertTrue((drawn.center - Offset(424f, 347.5f)).getDistance() < 1f, "$drawn")
        assertTrue(drawn.maxDimension > 250 && drawn.maxDimension <= 256, "$drawn")
        assertEquals(Color.Black, tv.colorAt(Offset(300f, 224f))) // What is around the shape is not drawn.

        move(1f)
        assertNear(Rect(316f, 220.5f, 620f, 524.5f), tv.bounds("picture"), 0.5f)
        assertNear(Rect(164f, 196f, 772f, 709f), tv.drawn(Rect(100f, 100f, 900f, 900f)) { it == SysColor.surfaceContainer }, 1f)
    }

    @Test
    fun `in a Compact card it is as much smaller as a video's, and clear of its name`() {
        showCompact({ channel })
        fun assertClear(picture: Rect, look: String) {
            assertNear(picture, tv.bounds("picture"), 1f)
            assertTrue(tv.bounds("title", inside = look).top > picture.bottom + 16f, look)
        }
        assertClear(Rect(691.8f, 56.8f, 888.2f, 253.2f), "at rest")

        squeeze = 1f
        assertClear(Rect(682.4f, 55.9f, 857.6f, 231.1f), "at rest")

        squeeze = 0f
        move(1f)
        assertClear(Rect(710.3f, 57.9f, 949.7f, 297.1f), "with the focus")
    }

    @Test
    fun `its shape turns while it grows, and stands as before at the end`() {
        /** What of the picture's square the shape takes, on a grid as fine whatever the picture's size. */
        fun taken() = tv.bounds("picture").run {
            val screen = tv.screen()
            List(GRID * GRID) { at -> isAvatar(screen[(left + (at % GRID + 0.5f) * width / GRID).toInt(), (top + (at / GRID + 0.5f) * height / GRID).toInt()]) }
        }
        fun List<Boolean>.unlike(other: List<Boolean>) = zip(other).count { (one, two) -> one != two }
        showOther(channel)
        val atRest = taken()

        move(0.5f)
        val halfway = taken().unlike(atRest)

        move(1f)
        val atTheEnd = taken().unlike(atRest) // Its edge, which is as thin on a larger picture.
        assertTrue(halfway > 3 * atTheEnd, "$halfway halfway, $atTheEnd at the end")
    }

    @Test
    fun `its initial is as large at rest as with the focus`() {
        fun letter() = tv.drawn(tv.bounds("picture").run { Rect(center, 60f) }) { it.isAbout(SysColor.onSurface) }
        showOther(channel)
        val atRest = letter()

        move(1f)

        assertEquals(atRest.height, letter().height, 2f)
    }

    @Test
    fun `its words are in the middle too, where a video has its own`() {
        fun middle(line: String, look: String) = tv.drawn(tv.bounds(line, inside = look)) { it.red > 0.5f }.center.x
        showOther(channel)
        assertEquals(507f to 551f, tv.bounds("title", inside = "at rest").run { top to bottom })
        assertEquals(559f to 591f, tv.bounds("channel", inside = "at rest").run { top to bottom })
        assertEquals(424f, middle("title", "at rest"), 3f)

        move(1f)
        assertEquals(557f to 601f, tv.bounds("title", inside = "with the focus").run { top to bottom })
        assertEquals(609f to 649f, tv.bounds("channel", inside = "with the focus").run { top to bottom })
        assertEquals(468f, middle("title", "with the focus"), 3f)
        assertEquals(468f, middle("channel", "with the focus"), 3f)
    }

    @Test
    fun `a channel is one button, read once, as large as a video's`() {
        showOther(channel, focus = 1f)
        tv.compose.onNodeWithTag("card").assertHasClickAction().assertContentDescriptionEquals("Slow Timber, 412K subscribers")
        assertTrue(tv.isOneToRead("card"))
        assertEquals(Rect(176f, 208f, 672f, 208f + 545f), tv.bounds("card"))
    }

    @Test
    fun `a playlist's says whose it is, that it is one and how many videos it has`() {
        showOther(Playlist("weeks", "Every week", "Slow Timber", "17 videos", null))
        assertNear(Rect(176f, 208f, 672f, 487f), tv.bounds("picture"), 0.5f)
        assertNear(Rect(0f, 435f, 660f, 475f), tv.bounds("badge").copy(left = 0f), 0.5f)
        assertEquals(559f to 591f, tv.bounds("channel", inside = "at rest").run { top to bottom })
        assertEquals(591f to 623f, tv.bounds("details", inside = "at rest").run { top to bottom })
        tv.compose.onNodeWithTag("card").assertContentDescriptionEquals("Every week, Slow Timber, Playlist, 17 videos")
    }

    @Test
    fun `a playlist that does not say how many videos it has shows no badge`() {
        showOther(Playlist("weeks", "Every week", "Slow Timber", null, null))
        tv.compose.onNodeWithTag("badge", useUnmergedTree = true).assertDoesNotExist()
        tv.compose.onNodeWithTag("card").assertContentDescriptionEquals("Every week, Slow Timber, Playlist")
    }
}

private const val GRID = 40
