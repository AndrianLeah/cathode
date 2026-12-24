package io.github.andrianleah.cathode.feature.settings

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** The places are those of the drawing "Settings · what to skip", in its px. */
@RunWith(RobolectricTestRunner::class)
class SkippingPageTest {
    @get:Rule val tv = TvRule()

    private fun show(settings: FakeSettings) = tv.show { CathodeTheme { SkippingPage(settings) } }

    private val kinds = listOf(
        SegmentKind.Sponsor to "Sponsors", SegmentKind.SelfPromotion to "Self-promotion",
        SegmentKind.Reminder to "Reminders to subscribe", SegmentKind.Intro to "Intros", SegmentKind.Outro to "Outros",
        SegmentKind.Recap to "Recaps", SegmentKind.NotMusic to "Parts without music",
    )

    /** What stands beside the rows, once the one before has gone. */
    private fun beside(): String {
        tv.settle()
        return tv.placed(hasTestTag("line 0")).single().config[SemanticsProperties.Text].single().text
    }

    @Test
    fun `each kind has a switch, in the drawing's order, and beside it stands what it is`() {
        show(FakeSettings(skipped = setOf(SegmentKind.SelfPromotion)))
        val words = kinds.mapIndexed { index, (kind, name) ->
            assertEquals(name, tv.focused())
            assertNear(Rect(176f, 152f + 96 * index, 1072f, 248f + 96 * index), tv.bounds("row $kind"))
            val row = tv.compose.onNodeWithTag("row $kind")
            if (kind == SegmentKind.SelfPromotion) row.assertIsOn() else row.assertIsOff()
            beside().also {
                assertEquals(Offset(1136f, 152f), tv.bounds("line 0").topLeft)
                tv.press(Key.DirectionDown)
            }
        }
        assertEquals(7, words.distinct().size, "$words")
        assertEquals(kinds.last().second, tv.focused())
    }

    @Test
    fun `OK turns one on, at once and for good, and the focus stays`() {
        val settings = FakeSettings()
        show(settings)
        tv.press(Key.DirectionDown, times = 4)
        tv.press(Key.DirectionCenter)
        assertEquals(setOf(SegmentKind.Outro), settings.skipped.value)
        tv.compose.onNodeWithTag("row Outro").assertIsOn()
        assertEquals("Outros", tv.focused())
        tv.press(Key.DirectionRight)
        assertEquals("Outros", tv.focused())
        tv.press(Key.DirectionCenter)
        assertEquals(emptySet(), settings.skipped.value)
    }

    @Test
    fun `it opens where it was left when the app had to stop`() {
        show(FakeSettings())
        tv.press(Key.DirectionDown, times = 2)
        tv.restore()
        assertEquals("Reminders to subscribe", tv.focused())
    }
}
