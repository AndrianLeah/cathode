package io.github.andrianleah.cathode.core.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackStatusTest {
    @Test
    fun `a video the engine marks unplayable has failed`() {
        assertEquals(PlaybackStatus.Failed, playbackStatus(true, false, false, null, PlaybackStatus.Playing))
    }

    @Test
    fun `an error SmartTube's fixer is still working on does not fail playback`() {
        // SABR holds a PoToken error while attestation is pending, and the fixer leaves it alone for the first 58 s
        // (ErrorFixerController.handleUnthrownErrors): the video keeps playing meanwhile.
        val pending = IllegalStateException("PoToken pending")
        assertEquals(PlaybackStatus.Playing, playbackStatus(false, false, true, pending, PlaybackStatus.Playing))
    }

    @Test
    fun `otherwise the status is what the engine last showed`() {
        assertEquals(PlaybackStatus.Loading, playbackStatus(false, false, false, null, PlaybackStatus.Loading))
        assertEquals(PlaybackStatus.Playing, playbackStatus(false, false, true, null, PlaybackStatus.Playing))
    }

    @Test
    fun `a video the engine marks upcoming is upcoming, not playing`() {
        assertEquals(PlaybackStatus.Upcoming, playbackStatus(false, true, false, null, PlaybackStatus.Playing))
    }

    @Test
    fun `a video the engine finished loading with nothing to play is upcoming`() {
        // A premiere or a live stream opened by id before it starts: the engine's loader gets no formats, opens no
        // media and hides its progress bar (VideoLoaderController's "future live translation" branch).
        assertEquals(PlaybackStatus.Upcoming, playbackStatus(false, false, false, null, PlaybackStatus.Playing))
    }

    @Test
    fun `an unplayable video has failed even when it is upcoming`() {
        assertEquals(PlaybackStatus.Failed, playbackStatus(true, true, false, null, PlaybackStatus.Playing))
    }
}
