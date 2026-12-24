package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.app.Application
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.ExoMediaSourceFactory
import com.liskovsoft.smartyoutubetv2.common.prefs.SponsorBlockData
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager

/**
 * What SmartTube sets up at start that the player and the feeds need: from SplashPresenter's run-once tasks, RxJava's
 * global error handler and GlobalPreferences; from MainApplication, the rest. Not ported: the Conscrypt provider for old
 * Android versions, the global exception handler, the proxy, reminders and backups, and the views Cathode does not draw
 * yet.
 */
object EngineSetup {
    /**
     * Call from `Application.onCreate`: [root] is the start screen, [playback] the activity that hosts [EnginePlayback],
     * [language] what the service is asked in, as in [EngineLanguage.set].
     */
    fun install(app: Application, root: Class<out Activity>, playback: Class<out Activity>, language: String) {
        // An RxJava error with no subscriber left (a request cancelled by Back, say) would otherwise crash the app.
        RxHelper.setupGlobalErrorHandler()
        // Before any media service call (SplashPresenter.initGlobalPrefs): the sign-in storage and the language the
        // engine asks the service for. Without it, the first service call throws.
        GlobalPreferences.instance(app)
        EngineLanguage.set(app, language)
        // As MainApplication: connections are not reused across the service's endpoints.
        System.setProperty("http.keepAlive", "false")
        screens(app, root, playback)
        ExoMediaSourceFactory.installSabrLiveHead()
        DataSourceGuard.enforce(app)
        // The engine would skip the marked parts by itself, and say so in its own look: Cathode shows them, and skips them
        // itself or has a button for it.
        SponsorBlockData.instance(app).isSponsorBlockEnabled = false
        // As SplashPresenter, before any screen asks for content: fetches the app info, the player data and the
        // PoToken in the background.
        YouTubeServiceManager.instance().warmUpCacheIfNeeded()
    }

    /** What the engine opens by itself: the player, while [PlayerGate] lets it. */
    internal fun screens(app: Application, root: Class<out Activity>, playback: Class<out Activity>) {
        val views = ViewManager.instance(app)
        views.setRoot(root)
        EnginePlayback.gate.allow = { on ->
            if (on) views.register(PlaybackView::class.java, playback, root) else views.unregister(PlaybackView::class.java)
        }
    }
}
