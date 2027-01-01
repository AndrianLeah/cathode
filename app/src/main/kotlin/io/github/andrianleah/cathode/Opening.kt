package io.github.andrianleah.cathode

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.LocalFullyDrawnReporterOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.andrianleah.cathode.core.designsystem.component.FAINTEST
import io.github.andrianleah.cathode.core.designsystem.component.STRONGEST
import io.github.andrianleah.cathode.core.designsystem.token.Motion
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** How long a first page that does not say that it has what it shows is waited for, in ms. */
internal const val PAGE_WAIT_MS = 3_000L

/** A frame that took longer counts as one of this many ms: the opening is slower for a moment, and does not jump. */
internal const val LATE_FRAME_MS = 50f

/** How many frames in a row have to come in time before the opening moves: what the page still makes is then made. */
internal const val CALM_FRAMES = 6

/** A frame in time took no longer than this, in ms; and for such frames the opening waits no longer than [CALM_WAIT_MS]. */
private const val IN_TIME_MS = 25f
private const val CALM_WAIT_MS = 2_000f

/** Until this much of the opening has gone by all that is outside the play is dark; then the rest of the dark lifts. */
private const val DARK_WHOLE = 0.62f

/**
 * The opening when some of it has gone by: how far the beams have turned, of what they turn in all, how much [light] they
 * still give, how much is left of the [mark], the play and the name, and how [dark] it is outside the play.
 */
internal data class OpeningFrame(val swing: Float, val light: Float, val mark: Float, val dark: Float)

private fun smooth(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** The opening when [done] of it has gone by, from 0 to 1: the beams part slowly at first, and the light only goes out. */
internal fun openingFrame(done: Float): OpeningFrame {
    val t = done.coerceIn(0f, 1f)
    return OpeningFrame(
        swing = t * t * (2f - t),
        light = 1f - t * t,
        mark = (1f - t * 3f).coerceAtLeast(0f),
        dark = 1f - smooth((t - DARK_WHOLE) / (1f - DARK_WHOLE)),
    )
}

/** How much of the opening has gone by after a frame that took [frameMs], when [done] of it had before. */
internal fun openingAfter(done: Float, frameMs: Float): Float =
    (done + frameMs.coerceAtMost(LATE_FRAME_MS) / Motion.openingBeams).coerceAtMost(1f)

/** Whether the frames come in time: while the page below still makes what it shows, they do not, and the opening waits. */
internal class InTime {
    private var row = 0
    private var waited = 0f

    /** Whether the opening may move, after a frame that came [frameMs] after the one before; [late]: one was drawn late since. */
    fun calmAfter(frameMs: Float, late: Boolean = false): Boolean {
        row = if (frameMs <= IN_TIME_MS && !late) row + 1 else 0
        waited += frameMs
        return row >= CALM_FRAMES || waited >= CALM_WAIT_MS
    }
}

/**
 * The [pages], and over them, when Cathode [opens], the opening. It stands until the first page has what it shows, so
 * that nothing of the page is made while the opening moves: that is what would make it stutter. The page has the focus
 * all along: a key does what it does there, and the opening leaves at once, for whoever pressed it to see. [onLeaving]:
 * it is about to move, so it has long drawn itself.
 */
@Composable
internal fun UnderOpening(opens: Boolean, onLeaving: () -> Unit, pages: @Composable () -> Unit) {
    if (!opens) return pages()
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent {
            // Only a key going down: one that is let go may be the launcher's OK, which opened Cathode.
            if (it.type == KeyEventType.KeyDown) pressed = true
            false
        },
    ) {
        pages()
        OpeningUntil(onLeaving) { pressed }
    }
}

/** On its own: what reads whether a key was [pressed] is made again when one is, and the pages are not. */
@Composable
private fun OpeningUntil(onLeaving: () -> Unit, pressed: () -> Boolean) = Opening(leaving = pageShows() || pressed(), onLeaving)

/**
 * Whether the first page has what it shows. A page says so with `ReportDrawnWhen`, as every page of a feed does, which is
 * also how Android hears that Cathode has started; one that does not is waited for [PAGE_WAIT_MS].
 */
@Composable
private fun pageShows(): Boolean {
    val reporter = LocalFullyDrawnReporterOwner.current?.fullyDrawnReporter
    var shows by remember { mutableStateOf(false) }
    DisposableEffect(reporter) {
        val said = { shows = true }
        reporter?.addOnReportDrawnListener(said)
        onDispose { reporter?.removeOnReportDrawnListener(said) }
    }
    LaunchedEffect(Unit) {
        delay(PAGE_WAIT_MS)
        shows = true
    }
    return shows
}

/**
 * Whether a frame of the window was late: it took too long from when it was due until it was drawn. The page below is then
 * still at work, also where the thread that composes does not see it, as when its pictures go to the graphics chip.
 */
private class LateFrames : Window.OnFrameMetricsAvailableListener {
    @Volatile private var late = false

    override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, dropped: Int) {
        if (metrics.getMetric(FrameMetrics.TOTAL_DURATION) > IN_TIME_MS * 1_000_000) late = true
    }

    /** Whether one was late since this was last asked. */
    fun take(): Boolean = late.also { late = false }
}

@Composable
private fun rememberLateFrames(): LateFrames {
    val window = LocalView.current.context.window()
    val frames = remember { LateFrames() }
    DisposableEffect(window) {
        window?.addOnFrameMetricsAvailableListener(frames, Handler(Looper.getMainLooper()))
        onDispose { window?.removeOnFrameMetricsAvailableListener(frames) }
    }
    return frames
}

private tailrec fun Context.window(): Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.window()
    else -> null
}

/**
 * The opening over the pages: the same picture, in the same place, as the window Android shows while Cathode starts
 * (`opening_window`), so going from one to the other is not seen. Nothing of it moves until it is [leaving] and the
 * frames come in time. Then the play opens onto the page below: all that is outside it stays dark, one half of the screen
 * beside each beam's sharp side, and turns away with the beams as their light goes out. Nothing is left of it after.
 * [onLeaving]: it is about to move.
 *
 * It is drawn as the graphics chip draws fastest: pictures that are turned or fade, and three rectangles. What the
 * pictures of the light are, and where the beams come from, is [OpeningLight]'s.
 */
@Composable
internal fun Opening(leaving: Boolean, onLeaving: () -> Unit = {}) {
    var gone by remember { mutableStateOf(false) }
    if (gone) return
    val context = LocalContext.current
    val window = remember { context.getDrawable(R.drawable.opening_window) as LayerDrawable }
    val lights = OpeningLight.beams.map { ImageBitmap.imageResource(it.picture) }
    val cross = ImageBitmap.imageResource(R.drawable.opening_cross)
    val done = remember { mutableFloatStateOf(0f) }
    val late = rememberLateFrames()
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        onLeaving()
        var last = withFrameNanos { it }
        suspend fun frameMs() = withFrameNanos { now -> ((now - last) / 1_000_000f).also { last = now } }
        val frames = InTime()
        late.take()
        do {
            val calm = frames.calmAfter(frameMs(), late.take())
        } while (!calm)
        while (done.floatValue < 1f) done.floatValue = openingAfter(done.floatValue, frameMs())
        gone = true
    }
    Spacer(
        Modifier.fillMaxSize().testTag("opening").drawWithCache {
            // The play and the name, drawn once, where the window has them: as a vector Android would draw them anew for
            // every step of their fading, which the first frames that move have no time for.
            window.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
            val vector = window.findDrawableByLayerId(R.id.opening_mark)
            val place = vector.copyBounds()
            val mark = ImageBitmap(place.width().coerceAtLeast(1), place.height().coerceAtLeast(1))
            android.graphics.Canvas(mark.asAndroidBitmap()).run {
                translate(-place.left.toFloat(), -place.top.toFloat())
                vector.draw(this)
            }
            val px = size.width / OpeningLight.WIDTH
            val sources = OpeningLight.beams.map { Offset(it.sourceX, it.sourceY) * px }
            onDrawBehind {
                val frame = openingFrame(done.floatValue)
                // Until it moves the dark is whole. What only comes as it moves is drawn even so, where nobody sees it: the
                // first time Android draws a kind of shape it gets a program ready, for which the first frame that moves
                // would wait, a quarter of a second on the Shield. So the dark's halves are drawn over the dark, and a
                // light that is turned in one dot of the screen.
                if (done.floatValue == 0f) {
                    drawRect(SysColor.background)
                    clipRect(right = 1f, bottom = 1f) { light(lights[0], FAINTEST, 1f, sources[0], px) }
                }
                val turned = OpeningLight.beams.map { it.turn * frame.swing }
                OpeningLight.beams.forEachIndexed { at, beam -> dark(beam.side + turned[at], sources[at], frame.dark) }
                lights.forEachIndexed { at, picture -> light(picture, frame.light, turned[at], sources[at], px) }
                if (frame.mark == 0f) return@onDrawBehind
                // What is lit where the beams cross, the play and the name: gone before the beams have parted.
                light(cross, frame.mark, 0f, Offset.Zero, px)
                drawImage(mark, Offset(place.left.toFloat(), place.top.toFloat()), alpha = frame.mark * STRONGEST)
            }
        },
    )
}

/**
 * The dark beside a beam's sharp side, which leaves from [source] at [degrees]: more than half the screen, turning with the
 * beam.
 */
private fun DrawScope.dark(degrees: Float, source: Offset, alpha: Float) {
    val far = size.width * 3
    withTransform({ rotate(degrees, source) }) {
        drawRect(SysColor.background, Offset(source.x - far, source.y), Size(far * 2, far), alpha = alpha)
    }
}

/**
 * Adds a light to what is below it, as light does, turned by [degrees] around its [source]. Never quite at its full
 * strength, for which Android has other programs than for a light that fades.
 */
private fun DrawScope.light(picture: ImageBitmap, alpha: Float, degrees: Float, source: Offset, px: Float) {
    val pad = (OpeningLight.PAD * px).roundToInt()
    withTransform({ rotate(degrees, source) }) {
        drawImage(
            picture,
            dstOffset = IntOffset(-pad, -pad),
            dstSize = IntSize(size.width.roundToInt() + 2 * pad, size.height.roundToInt() + 2 * pad),
            alpha = alpha * STRONGEST,
            blendMode = BlendMode.Plus,
            filterQuality = FilterQuality.Low,
        )
    }
}
