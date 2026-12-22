package io.github.andrianleah.cathode.core.designsystem.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ThemeTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `the test screen is the drawings', with a remote`() {
        var mode: InputMode? = null
        tv.show {
            mode = LocalInputModeManager.current.inputMode
            Box(Modifier.fillMaxSize().testTag("screen"))
        }

        assertEquals(1920f to 1080f, tv.bounds("screen").run { width to height })
        assertEquals(InputMode.Keyboard, mode)
    }

    @Test
    fun `both typefaces measure as drawn`() {
        tv.show {
            CathodeTheme {
                Column {
                    BasicText("You're offline", Modifier.testTag("title"), Type.displaySmallEmphasized)
                    BasicText(
                        "Cathode picks up where you left off when the connection is back.",
                        Modifier.testTag("body"),
                        Type.bodyMedium,
                    )
                }
            }
        }

        val title = tv.bounds("title")
        assertTrue(title.width in 466f..470f, "the title is ${title.width} wide, 467 in drawing 34")
        assertEquals(88f, title.height)
        val body = tv.bounds("body")
        assertTrue(body.width in 850f..857f, "the body is ${body.width} wide, 852 in drawing 34")
        assertEquals(40f, body.height)
    }

    @Test
    fun `the TV's text scale moves nothing`() {
        tv.show {
            CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = 1.3f)) {
                CathodeTheme { BasicText("You're offline", Modifier.testTag("title"), Type.displaySmallEmphasized) }
            }
        }

        assertEquals(88f, tv.bounds("title").height)
    }

    @Test
    fun `Material's own components take Cathode's colours and type`() {
        tv.show {
            CathodeTheme {
                assertEquals(SysColor.primary, MaterialTheme.colorScheme.primary)
                assertEquals(SysColor.surfaceContainerLow, MaterialTheme.colorScheme.surfaceContainerLow)
                assertEquals(Type.bodyMedium, MaterialTheme.typography.bodyMedium)
                assertEquals(Type.displaySmallEmphasized, MaterialTheme.typography.displaySmallEmphasized)
            }
        }
    }
}
