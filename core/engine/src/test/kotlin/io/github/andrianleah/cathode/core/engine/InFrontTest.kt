package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class InFrontTest {
    private val front = InFront(ApplicationProvider.getApplicationContext<Application>())

    @Test
    fun `Cathode is in front while it shows an activity, and for a moment more`() = runTest(UnconfinedTestDispatcher()) {
        val told = mutableListOf<Boolean>()
        backgroundScope.launch { front.now.collect { told += it } }
        assertEquals(listOf(false), told)

        val first = Robolectric.buildActivity(Activity::class.java).setup()
        val second = Robolectric.buildActivity(Activity::class.java).setup()
        first.stop()
        advanceTimeBy(4.seconds)
        assertEquals(listOf(false, true), told)

        second.stop()
        advanceTimeBy(2.seconds)
        val again = Robolectric.buildActivity(Activity::class.java).setup() // Android has made it again, say.
        advanceTimeBy(4.seconds)
        assertEquals(listOf(false, true), told)

        again.stop()
        advanceTimeBy(4.seconds)
        assertEquals(listOf(false, true, false), told)
    }
}
