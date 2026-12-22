package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class VideoCardTest {
    @get:Rule val tv = TvRule()

    private var focus by mutableFloatStateOf(0f)
    private var video by mutableStateOf(Samples.home[0].videos[1].copy(pictureUrl = null)) // Two lines, watched.

    /** The card where drawing 01 has the one with the focus. */
    private fun show(focus: Float = 0f, video: Video = this.video) {
        this.focus = focus
        this.video = video
        tv.show {
            CathodeTheme {
                Box(Modifier.offset(356.dp, 76.dp)) { VideoCard(this@VideoCardTest.video, { this@VideoCardTest.focus }, {}, Modifier.testTag("card")) }
            }
        }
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

        fun SemanticsNode.met(): Int = 1 + if (config.isClearingSemantics) 0 else children.sumOf { it.met() }
        val card = tv.compose.onNodeWithTag("card", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(2, card.met()) // The card, and the one in it that hides its parts.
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
        show(focus = 1f, video = Samples.home[0].videos[1])
        val aside = Rect(700f, 500f, 712f, 640f)
        val tone = Color(0xFF2E2712)
        tv.compose.waitUntil(5_000) { runCatching { tv.drawn(aside) { it == tone } }.isSuccess }

        assertNear(aside, tv.drawn(aside) { it == tone })
    }
}
