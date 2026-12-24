package io.github.andrianleah.cathode.feature.home

import io.github.andrianleah.cathode.core.feed.FeedState
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.Samples
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private var liveAsked = 0

    @Before fun runAtOnce() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun runAsBefore() = Dispatchers.resetMain()

    private fun model(home: Flow<List<VideoRow>>, live: Flow<List<VideoRow>> = flowOf(Samples.live), accounts: Accounts = FakeAccounts()): HomeViewModel {
        val feeds = object : Feeds {
            override fun home() = home
            override fun live() = flow { liveAsked++; live.collect(::emit) }
        }
        return HomeViewModel(feeds, accounts, FakeConnection(), FakeSettings())
    }

    private fun page(home: Flow<List<VideoRow>>, live: Flow<List<VideoRow>> = flowOf(Samples.live)): () -> FeedState<Video> =
        model(home, live).feed.state::value

    @Test
    fun `it shows Home's rows`() {
        assertEquals(FeedState.Rows(Samples.home), page(home = flowOf(Samples.home))())
        assertEquals(0, liveAsked)
    }

    @Test
    fun `an empty Home shows what is live, and waits until that comes`() {
        val answer = CompletableDeferred<List<VideoRow>>()
        val page = page(home = flowOf(emptyList()), live = flow { emit(answer.await()) })
        assertEquals(FeedState.Loading, page())

        answer.complete(Samples.live)
        assertEquals(FeedState.Rows(Samples.live), page())
    }

    private val nothing = flowOf(emptyList<VideoRow>())

    @Test
    fun `with nothing suggested it invites to sign in, and who has signed in it does not`() {
        assertEquals(Invitation.SignIn, model(home = nothing).invitation.value)
        assertEquals(null, model(home = flowOf(Samples.home)).invitation.value)
        assertEquals(null, model(home = nothing, accounts = FakeAccounts(maya)).invitation.value)
    }

    @Test
    fun `an account whose sign-in no longer works is asked for again, whatever Home shows`() {
        val accounts = FakeAccounts(maya)
        val model = model(home = flowOf(Samples.home), accounts = accounts)

        accounts.state.value = AccountsState.Known(listOf(maya), maya, expired = true)
        assertEquals(Invitation.Again, model.invitation.value)
        assertEquals(Invitation.Again, model(home = nothing, accounts = accounts).invitation.value)
    }

    @Test
    fun `it invites only for as long as nothing is suggested`() {
        val home = MutableStateFlow(emptyList<VideoRow>())
        val model = model(home = flow { emit(home.value) })
        home.value = Samples.home

        model.feed.reload()

        assertEquals(null, model.invitation.value)
    }

    @Test
    fun `an error of Home's is not hidden by what is live`() {
        assertEquals(FeedState.Error, page(home = flow { throw IOException("500") })())
        assertEquals(0, liveAsked)
    }
}
