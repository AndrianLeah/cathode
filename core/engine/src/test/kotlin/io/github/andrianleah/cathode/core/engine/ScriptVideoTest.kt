package io.github.andrianleah.cathode.core.engine

import androidx.activity.ComponentActivity
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoStateController
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a script plays must not join the history of who is signed in, and what they play themselves after it must. */
@RunWith(RobolectricTestRunner::class)
class ScriptVideoTest {
    private val presenter = PlaybackPresenter.instance(Robolectric.buildActivity(ComponentActivity::class.java).setup().get())
        .apply { onViewInitialized() }

    /** The one of the engine's controllers that keeps the history. The others would ask the service for the video. */
    private val history = presenter.getController(VideoStateController::class.java)

    private fun isKeptOut() = VideoStateController::class.java.getDeclaredField("mIncognito").apply { isAccessible = true }.getBoolean(history)

    @Test
    fun `it is kept out of the history until the player is left for good`() {
        history.onNewVideo(forScript("a script's"))
        assertEquals(true, isKeptOut())

        presenter.leave(forGood = false)
        assertEquals(true, isKeptOut())

        presenter.leave(forGood = true)
        assertEquals(false, isKeptOut())
        history.onNewVideo(EngineVideo.from("somebody's own"))
        assertEquals(false, isKeptOut())
    }
}
