package io.github.andrianleah.cathode

import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PlaybackActivityTest {
    @Test
    fun `opened without a video, it closes at once`() {
        val screen = Robolectric.buildActivity(PlaybackActivity::class.java).create()
        assertTrue(screen.get().isFinishing)
        screen.destroy()
    }
}
