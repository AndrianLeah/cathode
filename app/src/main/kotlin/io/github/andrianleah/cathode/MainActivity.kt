package io.github.andrianleah.cathode

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andrianleah.cathode.core.engine.DataSourceGuard
import io.github.andrianleah.cathode.core.engine.EngineFeeds
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.flow.catch

/**
 * The start screen of this first build: the test videos, then Home's rows. Intent extras (scripts/smoke.sh):
 * [EXTRA_VIDEO_ID] plays a video at once, [EXTRA_SMOKE] starts the smoke run, [EXTRA_DATA_SOURCE] stores a player data
 * source without the guard first, as if SmartTube had stored it.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Cathode)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        val showOpening = savedInstanceState == null && !intent.hasExtra(EXTRA_VIDEO_ID) &&
            !intent.getBooleanExtra(EXTRA_SMOKE, false)
        setContent {
            Box(Modifier.fillMaxSize()) {
                StartScreen(onOpen = ::play)
                if (showOpening) Opening()
            }
        }
    }

    private fun handle(intent: Intent) {
        if (intent.hasExtra(EXTRA_DATA_SOURCE)) DataSourceGuard.storeRaw(this, intent.getIntExtra(EXTRA_DATA_SOURCE, 0))
        intent.getStringExtra(EXTRA_VIDEO_ID)?.let(::play)
        if (intent.getBooleanExtra(EXTRA_SMOKE, false)) (application as CathodeApp).smoke.start(this)
    }

    private fun play(videoId: String) = EnginePlayback.open(this, videoId)

    companion object {
        const val EXTRA_VIDEO_ID = "videoId"
        const val EXTRA_SMOKE = "smoke"
        const val EXTRA_DATA_SOURCE = "dataSource"
    }
}

private sealed interface HomeState {
    data object Loading : HomeState
    data class Loaded(val rows: List<VideoRow>) : HomeState
    data class Failed(val message: String) : HomeState
}

@Composable
private fun StartScreen(onOpen: (String) -> Unit) {
    val home by produceState<HomeState>(HomeState.Loading) {
        EngineFeeds().home()
            .catch { error -> value = HomeState.Failed(error.message ?: error.toString()) }
            .collect { rows -> value = HomeState.Loaded(rows) }
    }
    val firstItem = remember { FocusRequester() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(horizontal = 64.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { Heading("Test videos") }
        item { Item("Big Buck Bunny", Modifier.focusRequester(firstItem)) { onOpen(TestVideos.BIG_BUCK_BUNNY) } }
        item { Item("A live stream") { onOpen(TestVideos.LIVE) } }
        item { Item("A video that does not exist") { onOpen(TestVideos.MISSING) } }
        when (val state = home) {
            HomeState.Loading -> item { Heading("Loading Home…") }
            is HomeState.Failed -> item { Heading(state.message) }
            // The service sometimes sends a visitor who is not signed in an empty Home.
            is HomeState.Loaded if state.rows.isEmpty() -> item { Heading("Home is empty") }
            is HomeState.Loaded -> state.rows.forEach { row ->
                item { Heading(row.title) }
                row.videos.take(5).forEach { video ->
                    item { Item(video.title) { onOpen(video.id) } }
                }
            }
        }
    }
    LaunchedEffect(Unit) { firstItem.requestFocus() }
}

@Composable
private fun Heading(text: String) {
    BasicText(
        text = text,
        style = TextStyle(color = Color.Gray, fontSize = 18.sp),
        modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 4.dp),
    )
}

@Composable
private fun Item(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    BasicText(
        text = text,
        style = TextStyle(color = if (focused) Color.Black else Color.White, fontSize = 22.sp),
        maxLines = 1,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .background(if (focused) colorResource(R.color.delta_accent) else Color.Transparent, RoundedCornerShape(50))
            .padding(horizontal = 24.dp, vertical = 10.dp),
    )
}
