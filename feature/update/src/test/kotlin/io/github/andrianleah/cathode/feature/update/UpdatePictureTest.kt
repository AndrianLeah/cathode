package io.github.andrianleah.cathode.feature.update

import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.FakeUpdates
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The question over Home, as drawing 32 and 15 to 17 of casting and updates have it, saved for scripts/compare-pictures.py. */
@RunWith(RobolectricTestRunner::class)
class UpdatePictureTest {
    @get:Rule val tv = TvRule()

    private val updates = FakeUpdates()

    private fun save(name: String, state: UpdateState) {
        tv.compose.runOnIdle { updates.state.value = state }
        tv.after(2_000)
        tv.savePicture(name)
    }

    @Test
    fun `each thing it says, over Home, whose card has the focus again after it`() {
        tv.show {
            Pages(updates, remember { Quiet() }, remember { FakeScreen() }) {
                FeedPage(remember { FeedLoader({ flowOf(Samples.home) }, FakeConnection(), CoroutineScope(Dispatchers.Main.immediate)) }, onOpen = {})
                Rail(RailSamples.signedIn, selected = 2, open = false, onSelect = {})
            }
        }
        tv.press(Key.DirectionRight)
        tv.waitForTone(Rect(701f, 400f, 710f, 420f))

        save("32-update-available", UpdateState.Ready(next))
        save("15-an-update-downloading", UpdateState.Downloading(next, 6_000_000, 14_000_000))
        save("16-an-update-android-has-to-allow-it", UpdateState.NotAllowed(next))
        save("17-an-update-that-did-not-work", UpdateState.Failed(next))
        save("an-update-installing", UpdateState.Installing(next))

        tv.compose.runOnIdle { updates.state.value = UpdateState.Unknown }
        tv.compose.onNodeWithTag("card 0 1").assertIsFocused()
    }
}
