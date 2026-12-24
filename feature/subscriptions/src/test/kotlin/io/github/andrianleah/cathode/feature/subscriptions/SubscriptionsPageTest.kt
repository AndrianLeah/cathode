package io.github.andrianleah.cathode.feature.subscriptions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeLists
import io.github.andrianleah.cathode.core.testing.ListSamples
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days

@RunWith(RobolectricTestRunner::class)
class SubscriptionsPageTest {
    @get:Rule val tv = TvRule()

    private var now = 1_800_000_000_000
    private val visits = Visits(RuntimeEnvironment.getApplication()) { now }
    private var lists = FakeLists(ListSamples.channels, mapOf("all" to ListSamples.all, "Quiet Hours" to ListSamples.quietHours))
    private val opened = mutableListOf<String>()
    private var signIns = 0
    private var speaks by mutableStateOf(Locale.ENGLISH)

    private fun show(vararg accounts: Account, expired: Boolean = false) {
        val fake = FakeAccounts(*accounts)
        fake.state.value = (fake.state.value as AccountsState.Known).copy(expired = expired)
        tv.show {
            CathodeTheme {
                val model = remember { SubscriptionsViewModel(lists, fake, FakeConnection(), visits) }
                WithLanguage(speaks) { SubscriptionsPage(model, onOpen = { opened += it.id }, onSignIn = { signIns++ }) }
                Rail(if (accounts.isEmpty()) RailSamples.english else RailSamples.signedIn, selected = 3, open = false, onSelect = {})
            }
        }
    }

    @Test
    fun `all the channels' videos, with the last visit between them, are drawing 09`() {
        visits.begin(maya, ListSamples.all.cards.drop(3))
        now += 2.days.inWholeMilliseconds
        show(maya)
        tv.press(Key.DirectionRight)
        tv.waitForTone(Rect(990f, 470f, 1000f, 480f))

        tv.compose.onNodeWithText("Your last visit, 2 days ago").assertExists()
        assertEquals(607f, tv.bounds("picture", inside = "card 1 0").top, 1f)
        tv.savePicture("09-subscriptions-all")
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("synth-studio"), opened)
    }

    @Test
    fun `a channel's videos beside it are drawing 10`() {
        show(maya)
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionDown, times = 8)
        tv.compose.mainClock.advanceTimeBy(1_000)

        tv.compose.onNodeWithTag("list 8").assertIsFocused()
        tv.compose.onNodeWithContentDescription("Rain all night", substring = true).assertExists()
        tv.savePicture("10-subscriptions-a-channel")
    }

    @Test
    fun `signed out it says what signing in would show, as drawing 36`() {
        show()

        tv.compose.onNodeWithText("Sign in to see your channels").assertExists()
        tv.compose.onNodeWithText("New videos from the channels you subscribe to show up here.").assertExists()
        tv.savePicture("36-signed-out-subscriptions")
        tv.press(Key.DirectionCenter)
        assertEquals(1, signIns)
        assertEquals(0, lists.asked)
    }

    @Test
    fun `with a sign-in that no longer works it asks to sign in again`() {
        show(maya, expired = true)

        tv.compose.onNodeWithText("Sign in again").assertExists()
        tv.savePicture("sign-in-again")
    }

    @Test
    fun `who follows nobody has no channels yet`() {
        lists = FakeLists(ListSamples.channels.take(1))
        show(maya)

        tv.compose.onNodeWithText("No channels yet").assertExists()
        tv.compose.onNodeWithText("New videos from the channels you subscribe to show up here.").assertExists()
        tv.savePicture("no-channels-yet")
    }

    @Test
    fun `a channel without videos says so, and so do all of them together`() {
        lists = FakeLists(ListSamples.channels)
        show(maya)
        tv.compose.onNodeWithText("No videos yet").assertExists()
        tv.compose.onNodeWithText("New videos from the channels you subscribe to show up here.").assertExists()

        tv.press(Key.DirectionDown)
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.compose.onNodeWithText("What this channel posts shows up here.").assertExists()
    }

    @Test
    fun `on the rail it stands between Home and Live`() {
        assertEquals(3, SubscriptionsFeature.entry(opener = {}).railEntry?.order)
    }

    @Test
    fun `the column and the last visit fit in every language`() {
        visits.begin(maya, ListSamples.all.cards.drop(3))
        now += 60.days.inWholeMilliseconds
        show(maya)
        tv.assertFits { speaks = it }
    }

    @Test
    fun `so does what it says of nobody followed`() {
        lists = FakeLists(ListSamples.channels.take(1))
        show(maya)
        tv.assertFits { speaks = it }
    }

    @Test
    fun `and to who has to sign in`() {
        show()
        tv.assertFits { speaks = it }
    }

    @Test
    fun `and to who has to sign in again`() {
        show(maya, expired = true)
        tv.assertFits { speaks = it }
    }
}
