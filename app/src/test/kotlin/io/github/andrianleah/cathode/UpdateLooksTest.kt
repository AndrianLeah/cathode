package io.github.andrianleah.cathode

import androidx.compose.runtime.LaunchedEffect
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.FakeUpdates
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class UpdateLooksTest {
    @get:Rule val tv = TvRule()

    private val updates = FakeUpdates()
    private val screen = FakeScreen()

    /** The looks asked for so far, [ms] later. */
    private fun after(ms: Long): List<Boolean> {
        tv.compose.waitForIdle()
        tv.compose.mainClock.advanceTimeBy(ms)
        return tv.compose.runOnIdle { updates.looks.toList() }
    }

    @Test
    fun `it looks by itself each time the pages show, once they have had the time to`() {
        tv.show { LaunchedEffect(Unit) { updates.lookAsShown(screen.lifecycle) } }
        assertEquals(emptyList(), after(2_500))
        assertEquals(listOf(false), after(1_000))
        assertEquals(listOf(false), after(60_000))

        tv.compose.runOnIdle { screen.leave() }
        assertEquals(listOf(false), after(60_000))
        tv.compose.runOnIdle { screen.comeBack() }
        assertEquals(listOf(false, false), after(3_500))
    }

    @Test
    fun `not for a moment between two videos`() {
        tv.show { LaunchedEffect(Unit) { updates.lookAsShown(screen.lifecycle) } }
        after(2_000)
        tv.compose.runOnIdle { screen.leave() }
        assertEquals(emptyList(), after(60_000))
    }
}
