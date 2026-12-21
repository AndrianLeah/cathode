package io.github.andrianleah.cathode

import android.os.Bundle
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.engine.PlaybackStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The player screen: the engine's video on a surface, and one line of status. The engine opens and closes it. */
class PlaybackActivity : ComponentActivity() {
    private val playback = EnginePlayback(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playback.onCreate()
        val smoke = (application as CathodeApp).smoke
        smoke.playerScreenOpened()
        lifecycleScope.launch { playback.state.collect(smoke::publish) }
        // SmartTube stays on a video that cannot play and tries a suggestion; this first build goes back to the start
        // screen instead, once the failure has lasted long enough to read and the engine has not recovered from it.
        lifecycleScope.launch {
            playback.state.map { it.status == PlaybackStatus.Failed }.distinctUntilChanged().collectLatest { failed ->
                if (failed) {
                    delay(FAILED_CLOSE_MS)
                    finish()
                }
            }
        }
        setContent {
            val state by playback.state.collectAsStateWithLifecycle()
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(
                    factory = { context -> SurfaceView(context).also(playback::attachSurface) },
                    modifier = Modifier.fillMaxSize(),
                )
                BasicText(
                    text = listOf(state.title, state.status.name, formatPosition(state.positionMs))
                        .filter { it.isNotEmpty() }
                        .joinToString("  ·  "),
                    style = TextStyle(color = Color.White, fontSize = 20.sp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(48.dp),
                )
            }
        }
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
    }

    private fun formatPosition(ms: Long): String {
        val seconds = ms / 1000
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    private companion object {
        const val FAILED_CLOSE_MS = 4_000L
    }
}
