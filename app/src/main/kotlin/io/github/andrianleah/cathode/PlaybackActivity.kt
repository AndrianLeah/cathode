package io.github.andrianleah.cathode

import android.content.Intent
import android.os.Bundle
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.feature.player.PlayerScreen
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Hosts the player: the engine opens and closes it, and draws the video on the surface under [PlayerScreen]. */
class PlaybackActivity : ComponentActivity() {
    private val playback = EnginePlayback(this)
    private var session: PlayerSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!playback.onCreate()) return finish()
        val session = PlayerSession(this, playback).also { session = it }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { session.follow() } }
        val app = application as CathodeApp
        val smoke = app.smoke
        smoke.playerScreenOpened()
        lifecycleScope.launch { combine(playback.state, playback.progress, smoke::publish).collect() }
        setContent {
            val locale by app.language.locale.collectAsState()
            CathodeTheme {
                WithLanguage(locale) {
                    PlayerScreen(playback, app.connection, onLeave = ::finish, onChannel = ::leaveFor, skips = app.settings.skipped::value) { modifier ->
                        AndroidView({ SurfaceView(it).also(playback::attachSurface) }, modifier)
                    }
                }
            }
        }
    }

    /** Another video, or a phone has asked for this one again: the engine has it by now. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        playback.onNewIntent()
    }

    private fun leaveFor(channel: Channel) {
        startActivity(pageOf(channel))
        finish()
    }

    override fun onStart() {
        super.onStart()
        playback.onStart()
    }

    override fun onResume() {
        super.onResume()
        playback.onResume()
    }

    override fun onPause() {
        super.onPause()
        playback.onPause()
    }

    override fun onStop() {
        super.onStop()
        playback.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        playback.onDestroy()
        session?.release()
    }
}
