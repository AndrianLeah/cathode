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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The player screen: the engine's video on a surface, and one line of status. The engine opens and closes it. */
class PlaybackActivity : ComponentActivity() {
    private val playback = EnginePlayback(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playback.onCreate()
        val smoke = (application as CathodeApp).smoke
        smoke.playerScreenOpened()
        lifecycleScope.launch { combine(playback.state, playback.progress, smoke::publish).collect() }
        setContent {
            val state by playback.state.collectAsStateWithLifecycle()
            val progress by playback.progress.collectAsStateWithLifecycle()
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(
                    factory = { context -> SurfaceView(context).also(playback::attachSurface) },
                    modifier = Modifier.fillMaxSize(),
                )
                BasicText(
                    text = listOf(state.video?.title.orEmpty(), state.phase.toString(), formatPosition(progress.positionMs))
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
}
