package io.github.andrianleah.cathode.core.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackStatusTest {
    @Test
    fun `a video the engine marks unplayable has failed`() {
        assertEquals(PlaybackStatus.Failed, playbackStatus(true, null, PlaybackStatus.Playing))
    }

    @Test
    fun `an error SmartTube's fixer is still working on does not fail playback`() {
        // SABR holds a PoToken error while attestation is pending, and the fixer leaves it alone for the first 58 s
        // (ErrorFixerController.handleUnthrownErrors): the video keeps playing meanwhile.
        assertEquals(PlaybackStatus.Playing, playbackStatus(false, IllegalStateException("PoToken pending"), PlaybackStatus.Playing))
    }

    @Test
    fun `otherwise the status is what the engine last showed`() {
        assertEquals(PlaybackStatus.Loading, playbackStatus(false, null, PlaybackStatus.Loading))
    }
}
