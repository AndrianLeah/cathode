package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ListeningTest {
    @get:Rule val tv = TvRule()

    private var level by mutableFloatStateOf(0f)
    private var words by mutableStateOf("")

    private fun show() = tv.show {
        CathodeTheme { Listening({ level }, words.ifEmpty { "Listening" }, "Say a title".takeIf { words.isEmpty() }) }
    }

    @Test
    fun `the shape behind swells with the voice and goes back with silence, around the same middle`() {
        show()
        val quiet = tv.bounds("swell")
        assertNear(Rect(quiet.center, 128f), quiet)

        level = 1f
        tv.compose.waitForIdle()
        assertNear(Rect(quiet.center, 160f), tv.bounds("swell"))
        assertEquals(1000f, quiet.center.x)

        level = 0f
        tv.compose.waitForIdle()
        assertNear(quiet, tv.bounds("swell"))
    }

    @Test
    fun `words take the title's place, and nothing moves for want of a hint`() {
        show()
        val before = tv.bounds("message title") to tv.bounds("swell")
        words = "cabin in the"
        tv.compose.onNodeWithText("cabin in the").assertExists()
        tv.compose.onNodeWithText("Say a title").assertDoesNotExist()
        assertEquals(before.first.top to before.second, tv.bounds("message title").top to tv.bounds("swell"))
    }
}
