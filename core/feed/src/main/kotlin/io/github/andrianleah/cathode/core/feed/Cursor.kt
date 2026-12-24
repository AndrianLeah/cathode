package io.github.andrianleah.cathode.core.feed

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Where the focus is along a list, as a number that moves to each new place on one spring and keeps its speed when it is
 * sent elsewhere on the way. How far the list is scrolled, how large its items are and how far they move aside are all
 * worked out from it, so they move as one.
 */
@Stable
internal class Cursor(place: Int) {
    private val motion = Animatable(place.toFloat())

    val value: Float get() = motion.value

    val moves: Boolean get() = motion.isRunning

    /** 1 for the item the focus is on, 0 for the others, and in between while it goes from one to the next. */
    fun nearness(item: Int): Float = (1f - abs(value - item)).coerceAtLeast(0f)

    /** Moves to [place]; [onMove] runs at each step, before the frame is laid out. */
    fun go(place: Int, scope: CoroutineScope, onMove: () -> Unit) {
        val speed = motion.velocity // Read before the new motion stops the old one, which clears it.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            motion.animateTo(place.toFloat(), SPRING, speed) { onMove() }
            onMove()
        }
    }
}

/** The spring of the cards, as fine as a fraction of a px: a whole card is 1. */
private val SPRING = Springs.defaultSpatial<Float>().run { spring(dampingRatio, stiffness, visibilityThreshold = 0.0005f) }
