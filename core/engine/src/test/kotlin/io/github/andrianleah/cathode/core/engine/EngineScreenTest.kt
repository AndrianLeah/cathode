package io.github.andrianleah.cathode.core.engine

import androidx.activity.ComponentActivity
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.PlayerUIController
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.YourSide
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the engine's own controllers tell the screen: it breaks when the engine tells it in another way. */
@RunWith(RobolectricTestRunner::class)
class EngineScreenTest {
    private val yours = mutableListOf<YourSide>()
    private val saved = mutableListOf<Boolean>()

    private inner class Host : ScreenHost {
        override val isReady = true
        override var isBlocked = false
        override fun onNewVideo() = Unit
        override fun onVideo() = Unit
        override fun onOpen() = Unit
        override fun onSuggestions() = Unit
        override fun onTitle(title: String?) = Unit
        override fun onAspect(ratio: Float) = Unit
        override fun onYours(yours: YourSide) { this@EngineScreenTest.yours += yours }
        override fun onSaved(saved: Boolean) { this@EngineScreenTest.saved += saved }
        override fun restart() = Unit
        override fun reload() = Unit
    }

    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    private val presenter = PlaybackPresenter.instance(activity)
    private val screen = EngineScreen(activity, ExoPlayerController(activity, presenter), Suggestions(askMore = {}), Host())
    private val buttons = presenter.getController(PlayerUIController::class.java)

    @BeforeTest
    fun `the engine has the screen`() = presenter.setView(screen)

    private fun tell(like: Int, subscribed: Boolean) =
        buttons.onMetadata(fake<MediaItemMetadata>("getLikeStatus" to like, "isSubscribed" to subscribed, "getAuthorImageUrl" to null))

    @Test
    fun `how you stand with a video is known once the service has told of it`() {
        buttons.onNewVideo(engineVideo("a"))
        assertEquals(emptyList(), yours)

        tell(MediaItemMetadata.LIKE_STATUS_LIKE, subscribed = true)
        assertEquals(listOf(YourSide(true, Opinion.Liked)), yours)

        buttons.onNewVideo(engineVideo("b"))
        assertEquals(1, yours.size)
        tell(MediaItemMetadata.LIKE_STATUS_INDIFFERENT, subscribed = false)
        tell(MediaItemMetadata.LIKE_STATUS_DISLIKE, subscribed = false)
        assertEquals(listOf(YourSide(false, Opinion.None), YourSide(false, Opinion.Disliked)), yours.drop(1))
    }

    /** As the engine does once it has the playlists, which it asks for by itself. */
    private fun tellPlaylists(vararg has: Boolean) {
        fun field(name: String) = PlayerUIController::class.java.getDeclaredField(name).apply { isAccessible = true }
        field("mPlaylistInfos").set(buttons, has.map { fake<PlaylistInfo>("isSelected" to it) })
        (field("mSetPlaylistAddButtonState").get(buttons) as Runnable).run()
    }

    @Test
    fun `a video is saved when it is in one of your playlists`() {
        buttons.onNewVideo(engineVideo("a"))
        assertEquals(false, saved.last())

        tellPlaylists(false, true)
        assertEquals(true, saved.last())
        tellPlaylists(false, false)
        assertEquals(false, saved.last())
    }
}
