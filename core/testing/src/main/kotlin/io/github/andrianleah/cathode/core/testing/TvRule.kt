package io.github.andrianleah.cathode.core.testing

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeLayoutState
import androidx.compose.ui.layout.SubcomposeSlotReusePolicy
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.Dispatchers
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowBuild
import org.robolectric.shadows.ShadowTrace
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.robolectric.util.ReflectionHelpers

/**
 * The TV of a test: a 1920 × 1080 screen (robolectric.properties beside this), driven by a remote. Everything it
 * measures is in the drawings' px. [compose] does the rest: the clock, finding nodes, asserting.
 */
@OptIn(ExperimentalTestApi::class)
class TvRule(
    // A test starts as if a finger were on the screen: then nothing takes the focus, and Android does not find it a new
    // place by itself when what had it goes, as it does on a TV.
    val compose: ComposeContentTestRule = createComposeRule(ComposeUiTestConfig(inputMode = InputMode.Keyboard)),
) : TestRule {
    private val restorer = StateRestorationTester(compose)
    private lateinit var activity: ComponentActivity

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

    /** Draws [content] on the black every page of Cathode stands on. */
    fun show(content: @Composable () -> Unit) = restorer.setContent {
        activity = LocalContext.current as ComponentActivity
        Box(Modifier.fillMaxSize().background(Color.Black).then(OnAskedIntoView { askedIntoView++ })) { content() }
    }

    /** How often something has asked the window to bring it into view: on a TV Android's window manager then answers. */
    var askedIntoView = 0
        private set

    /** Ends what is shown and starts it again from what it saved, as Android does to an app it had to stop. */
    fun restore() = restorer.emulateSavedInstanceStateRestore()

    /** Presses and releases [key], [times] times. */
    fun press(key: Key, times: Int = 1) = repeat(times) { compose.onRoot().performKeyInput { pressKey(key) } }

    /** Holds [key] down for [ms], which repeats it as a remote does. */
    fun hold(key: Key, ms: Long) = compose.onRoot().performKeyInput {
        keyDown(key)
        advanceEventTime(ms)
        keyUp(key)
    }

    /** Presses Back as a remote does: a key, which what has the focus hears before the app does. */
    fun back() = compose.runOnIdle {
        listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { activity.dispatchKeyEvent(KeyEvent(it, KeyEvent.KEYCODE_BACK)) }
    }

    /** Whether Back has left the app. */
    val left: Boolean get() = activity.isFinishing

    /** The nodes on the screen or past its edges: one that is only ready to come, and has no place yet, is not among them. */
    fun placed(matcher: SemanticsMatcher): List<SemanticsNode> =
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false).filter { it.layoutInfo.isPlaced }

    /**
     * Where the node tagged [tag] is drawn, in px of the screen, even past its edges; [inside] says which one when
     * several share the tag. A tag written after a `graphicsLayer` is measured as that layer draws it.
     */
    fun bounds(tag: String, inside: String? = null): Rect {
        val nodes = placed(if (inside == null) hasTestTag(tag) else hasTestTag(tag) and hasAnyAncestor(hasTestTag(inside)))
        val tagged = checkNotNull(nodes.singleOrNull()) { "${nodes.size} nodes are \"$tag\", in $inside" }.layoutInfo.getModifierInfo()
            .first { (it.modifier as? InspectableValue)?.nameFallback == "testTag" }.coordinates
        return tagged.findRootCoordinates().localBoundingBoxOf(tagged, clipBounds = false)
    }

    /** What is on the screen now. */
    fun screen(): PixelMap = compose.onRoot().captureToImage().toPixelMap()

    fun colorAt(point: Offset): Color = screen()[point]

    /** The smallest rectangle around the pixels of [within] whose colour is [wanted], in px of the screen. */
    fun drawn(within: Rect, wanted: (Color) -> Boolean): Rect {
        val screen = screen()
        val area = within.intersect(Rect(0f, 0f, screen.width.toFloat(), screen.height.toFloat()))
        var found: Rect? = null
        for (y in area.top.toInt() until area.bottom.toInt()) {
            for (x in area.left.toInt() until area.right.toInt()) {
                if (!wanted(screen[x, y])) continue
                val pixel = Rect(x.toFloat(), y.toFloat(), x + 1f, y + 1f)
                found = found?.run {
                    Rect(minOf(left, pixel.left), top, maxOf(right, pixel.right), pixel.bottom)
                } ?: pixel
            }
        }
        return checkNotNull(found) { "Nothing of that colour is drawn in $within" }
    }

    /** Waits until the focused card has its picture's tone, which shows in [within], somewhere on it beside picture and text. */
    fun waitForTone(within: Rect) {
        compose.waitUntil(10_000) { runCatching { drawn(within) { it != SysColor.surfaceContainer } }.isSuccess }
        compose.waitForIdle()
    }

    /**
     * Turns on a service that reads the screen, as many a TV has one for its remote's keys: before anything is shown. A
     * screen reader is one that [speaks], a magnifier one that [magnifies].
     */
    fun turnOnService(speaks: Boolean = false, magnifies: Boolean = false) {
        val services = ApplicationProvider.getApplicationContext<Context>().getSystemService(AccessibilityManager::class.java)
        val service = AccessibilityServiceInfo().apply {
            feedbackType = if (speaks) AccessibilityServiceInfo.FEEDBACK_SPOKEN else AccessibilityServiceInfo.FEEDBACK_HAPTIC
            // Android reads it from the service's own file, and lets nobody else say it.
            if (magnifies) ReflectionHelpers.setField(this, "mCapabilities", AccessibilityServiceInfo.CAPABILITY_CAN_CONTROL_MAGNIFICATION)
        }
        shadowOf(services).run {
            setEnabledAccessibilityServiceList(listOf(service))
            setEnabled(true)
        }
    }

    /** Whether that service hears of the node tagged [tag]: not when something else lies over all of it. */
    fun isHeard(tag: String): Boolean {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        return compose.runOnIdle { (node.root as ViewRootForTest).view.accessibilityNodeProvider.createAccessibilityNodeInfo(node.id) != null }
    }

    /**
     * Lists make ready what is past the screen's edges, as on a TV: before anything is shown. In a test they do not, unless
     * Compose is told another name than that of the tests' own Android. And as it puts off to the next frame what took
     * longer than one, on a busy PC that would be for ever: here a frame lasts long enough for anything.
     */
    fun makeAhead() {
        ShadowBuild.setFingerprint("a TV's")
        Class.forName("androidx.compose.foundation.lazy.layout.AndroidPrefetchScheduler").getDeclaredField("frameIntervalNs")
            .apply { isAccessible = true }.setLong(null, TimeUnit.SECONDS.toNanos(10))
    }

    /**
     * Makes [first] ahead, as a list does with what is past the screen's edge, gives it up before it was measured, as when a
     * slow TV has no time left in its frame, and shows [then], which Compose makes out of what is left of the first. In a test
     * on Android 9 (`@Config(sdk = [28])`): there a layer may be a view, which closes the app for a number that is none.
     */
    fun <T : Any> showMadeOutOf(first: T, then: T, content: @Composable (T) -> Unit) {
        layersAsViews()
        val list = SubcomposeLayoutState(SubcomposeSlotReusePolicy(1))
        var shown by mutableStateOf<T?>(null)
        // Written once: Compose makes nothing out of what comes from another place of the code.
        val made = { of: T -> @Composable { content(of) } }
        show {
            SubcomposeLayout(state = list) { room ->
                val parts = shown?.let { subcompose("shown", made(it)) }.orEmpty().map { it.measure(room) }
                layout(room.maxWidth, room.maxHeight) { parts.forEach { it.place(0, 0) } }
            }
        }
        compose.runOnIdle {
            list.precompose("ahead", made(first)).dispose()
            shown = then
        }
        compose.waitForIdle()
    }

    /** As on the TVs with Android 9 that let Compose have nothing better. */
    private fun layersAsViews() {
        check(Build.VERSION.SDK_INT == Build.VERSION_CODES.P) { "Only on Android 9 are layers views that refuse such numbers" }
        Class.forName("androidx.compose.ui.graphics.layer.GraphicsLayerV23").getDeclaredField("testFailCreateRenderNode")
            .apply { isAccessible = true }.setBoolean(null, true)
    }

    /** How often Compose goes through everything on the screen for that service, during [moving]: time that frames need. */
    fun timesReadThrough(moving: () -> Unit): Int {
        compose.waitForIdle()
        val before = readThrough()
        moving()
        compose.waitForIdle()
        return readThrough() - before
    }

    private fun readThrough() = ShadowTrace.getPreviousSections().count { it == "Compose:semantics:checkForSemanticsChanges" }

    /** How often it does so within the next frame, which then waits for it: with a clock that does not go on by itself. */
    fun timesReadInFrame(): Int {
        fun times() = ShadowTrace.getPreviousSections().count { it == "getAllUncoveredSemanticsNodesToIntObjectMap" }
        shadowOf(Looper.getMainLooper()).idle() // What Android does between two frames.
        val before = times()
        compose.mainClock.advanceTimeByFrame()
        return times() - before
    }

    /** How often Compose makes [what], new or again, during [moving]. */
    @OptIn(InternalComposeTracingApi::class)
    fun composed(what: String, moving: () -> Unit): Int {
        var made = 0
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                if (".$what (" in info) made++
            }

            override fun traceEventEnd() = Unit

            override fun isTraceInProgress() = true
        })
        try {
            moving()
        } finally {
            Composer.setTracer(null)
        }
        return made
    }

    /** Writes the screen as `build/pictures/<name>.png`, to set beside the drawing of that name. */
    fun savePicture(name: String) {
        val picture = File("build/pictures/$name.png").apply { parentFile!!.mkdirs() }
        picture.outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

operator fun PixelMap.get(point: Offset): Color = this[point.x.toInt(), point.y.toInt()]

/** The point at [degrees] clockwise from the top, at [reach] of the way from the middle to the edge. */
fun Rect.along(degrees: Float, reach: Float): Offset {
    val angle = Math.toRadians(degrees.toDouble())
    return center + Offset((sin(angle) * width / 2 * reach).toFloat(), (-cos(angle) * height / 2 * reach).toFloat())
}

/** Whether a colour that is drawn is [other], but for a step or two of 255: what fades in stops one before its own. */
fun Color.isAbout(other: Color): Boolean =
    listOf(red - other.red, green - other.green, blue - other.blue).all { abs(it) < 0.01f }

/** Whether a service that reads the screen finds the one thing tagged [tag] whole, and nothing more inside it. */
fun TvRule.isOneToRead(tag: String): Boolean = placed(hasTestTag(tag)).single().config.isClearingSemantics

/** Fails unless each side of [actual] is within [px] of [expected]'s: a drawn edge fades over a pixel. */
fun assertNear(expected: Rect, actual: Rect, px: Float = 1f) {
    val furthest = listOf(
        expected.left - actual.left, expected.top - actual.top, expected.right - actual.right, expected.bottom - actual.bottom,
    ).maxOf(::abs)
    if (furthest > px) throw AssertionError("Expected $expected within $px px, got $actual")
}
