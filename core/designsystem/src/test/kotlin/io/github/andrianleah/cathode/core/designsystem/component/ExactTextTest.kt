package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ExactTextTest {
    @get:Rule val tv = TvRule()

    /** Android draws most of these in fonts taller than Cathode's own. */
    private val scripts = listOf("Video", "한국어 제목", "عنوان بالعربية", "ชื่อวิดีโอภาษาไทย", "🎬🔥", "")

    @Test
    fun `a line is as tall as its style says in any script`() {
        tv.show {
            Column { scripts.forEach { ExactText(it, Type.titleMediumIncreased, SysColor.onSurface, Modifier.width(400.dp).testTag(it)) } }
        }

        scripts.forEach { assertEquals(44f, tv.bounds(it).height, "the height of \"$it\"") }
    }

    @Test
    fun `it takes only the lines it needs, up to its limit`() {
        val texts = listOf("short" to 1, "한국어 제목 ".repeat(3) to 2, "long ".repeat(40) to 2)
        tv.show {
            Column {
                texts.forEach { (text, _) ->
                    ExactText(text, Type.titleMediumIncreased, SysColor.onSurface, Modifier.width(150.dp).testTag(text), maxLines = 2)
                }
            }
        }

        texts.forEach { (text, lines) -> assertEquals(lines * 44f, tv.bounds(text).height, "the height of \"$text\"") }
    }
}
