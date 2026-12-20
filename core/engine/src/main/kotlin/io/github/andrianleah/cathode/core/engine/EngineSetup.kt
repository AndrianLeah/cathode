package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.app.Application
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.ExoMediaSourceFactory

/**
 * What SmartTube's MainApplication sets up that the player needs. Not ported: the Conscrypt provider for old Android
 * versions, the global exception handler, and the views Cathode does not draw yet.
 */
object EngineSetup {
    /** Call from `Application.onCreate`: [root] is the start screen, [playback] the activity that hosts [EnginePlayback]. */
    fun install(app: Application, root: Class<out Activity>, playback: Class<out Activity>) {
        // As MainApplication: connections are not reused across YouTube's endpoints.
        System.setProperty("http.keepAlive", "false")
        ViewManager.instance(app).apply {
            setRoot(root)
            register(PlaybackView::class.java, playback, root)
        }
        ExoMediaSourceFactory.installSabrLiveHead()
        DataSourceGuard.enforce(app)
    }
}
