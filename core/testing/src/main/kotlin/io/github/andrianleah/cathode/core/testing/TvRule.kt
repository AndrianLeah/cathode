package io.github.andrianleah.cathode.core.testing

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.toSize
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import kotlinx.coroutines.Dispatchers
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File

/**
 * The TV of a test: a 1920 × 1080 screen (robolectric.properties beside this), driven by a remote. Everything it
 * measures is in the drawings' px. [compose] does the rest: the clock, finding nodes, asserting.
 */
class TvRule(val compose: ComposeContentTestRule = createComposeRule()) : TestRule {
    override fun apply(base: Statement, description: Description): Statement =
        RuleChain.outerRule { inner, _ -> picturesAtOnce(inner) }.around(compose).apply(base, description)

    /** A test never waits for a picture: each is there as soon as a card asks for it. */
    @OptIn(DelicateCoilApi::class)
    private fun picturesAtOnce(inner: Statement) = object : Statement() {
        override fun evaluate() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined).build())
            inner.evaluate()
        }
    }

    fun show(content: @Composable () -> Unit) = compose.setContent {
        // Robolectric starts as if a finger were on the screen, and then nothing takes the focus.
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        content()
    }

    /** Presses and releases [key], [times] times. */
    @OptIn(ExperimentalTestApi::class)
    fun press(key: Key, times: Int = 1) = repeat(times) { compose.onRoot().performKeyInput { pressKey(key) } }

    /** Where the node tagged [tag] is drawn, in px of the screen, even past its edges. */
    fun bounds(tag: String): Rect {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        return Rect(node.positionInRoot, node.size.toSize())
    }

    /** Writes the screen as `build/pictures/<name>.png`, to set beside the drawing of that name. */
    fun savePicture(name: String) {
        val picture = File("build/pictures/$name.png").apply { parentFile!!.mkdirs() }
        picture.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
