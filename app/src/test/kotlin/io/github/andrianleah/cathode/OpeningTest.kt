package io.github.andrianleah.cathode

import io.github.andrianleah.cathode.core.designsystem.token.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningTest {
    @Test
    fun startsAtTheSplashThenReachesBothEdgesBeforeOpening() {
        assertEquals(OpeningFrame(0f, 0f, 1f), openingFrame(0f))
        assertEquals(OpeningFrame(1f, 0f, 1f), openingFrame(185f))
        assertEquals(OpeningFrame(1f, 1f, 0f), openingFrame(520f))
        assertEquals(520, Motion.openingScreen)
    }

    @Test
    fun revealIsSymmetricAndTheLightNeverFlashesBack() {
        assertEquals(0.5f, openingFrame(92.5f).stretch, 0.001f)
        assertEquals(0.5f, openingFrame(352.5f).reveal, 0.001f)
        var previous = openingFrame(0f)
        for (ms in 1..Motion.openingScreen) {
            val frame = openingFrame(ms.toFloat())
            assertTrue(frame.stretch in previous.stretch..1f)
            assertTrue(frame.reveal in previous.reveal..1f)
            assertTrue(frame.light in 0f..previous.light)
            previous = frame
        }
    }
}
