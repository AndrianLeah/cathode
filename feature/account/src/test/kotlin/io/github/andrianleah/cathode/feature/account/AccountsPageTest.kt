package io.github.andrianleah.cathode.feature.account

import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.testing.AccountSamples.livingRoom
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The places are those of drawing 27, in its px. */
@RunWith(RobolectricTestRunner::class)
class AccountsPageTest {
    @get:Rule val tv = TvRule()

    private lateinit var accounts: FakeAccounts
    private var added = 0
    private var closed = 0

    private fun show(vararg all: Account, current: Account = all.first(), slow: Boolean = false) {
        accounts = FakeAccounts(*all, current = current, slow = slow)
        tv.show {
            CathodeTheme { AccountsPage(remember { AccountsViewModel(accounts) }, onAdd = { added++ }, onClose = { closed++ }) }
        }
    }

    private val left get() = (accounts.state.value as AccountsState.Known).all

    /** What has the focus, by what it says. */
    private fun focused(): String = tv.compose.onNode(isFocused(), useUnmergedTree = false).fetchSemanticsNode().config.run {
        getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: getOrNull(SemanticsProperties.Text).orEmpty().joinToString()
    }

    private fun press(keys: List<Key>) = keys.forEach { tv.press(it) }
    private fun letters(within: Rect, color: Color) = tv.drawn(within) { it == color }

    @Test
    fun `they stand as drawn, in the middle of the page, with the focus on the one in use`() {
        show(maya, livingRoom)
        assertEquals("Maya, maya@example.com", focused())

        tv.press(Key.DirectionRight)
        tv.savePicture("27-accounts")
        assertEquals("Living room, livingroom@example.com", focused())
        assertNear(Rect(177f, 65f, 475f, 112f), letters(Rect(100f, 0f, 1900f, 130f), SysColor.onSurface), 4f)
        assertNear(Rect(177f, 145f, 787f, 171f), letters(Rect(100f, 130f, 1900f, 200f), SysColor.onSurfaceVariant), 4f)
        listOf("account 0", "account 1", "add account").forEachIndexed { index, tag ->
            assertNear(Rect(424f + 384 * index, 396f, 808f + 384 * index, 780f), tv.bounds(tag))
        }
        assertNear(Rect(948f, 833f, 1051f, 854f), letters(Rect(808f, 800f, 1192f, 900f), SysColor.onSurface), 4f)
    }

    @Test
    fun `Down goes to Remove, under the one you are on alone, and Up comes back`() {
        show(maya, livingRoom)
        press(listOf(Key.DirectionRight, Key.DirectionDown))
        assertEquals("Remove", focused())
        assertEquals(1000f, tv.bounds("remove").center.x, 1f)

        tv.press(Key.DirectionUp)
        assertEquals("Living room, livingroom@example.com", focused())

        tv.press(Key.DirectionRight)
        assertEquals("Add account", focused())
        tv.compose.onNodeWithText("Remove").assertDoesNotExist()
        tv.press(Key.DirectionDown)
        assertEquals("Add account", focused())
    }

    @Test
    fun `eight of them scroll by whole ones, there and back`() {
        val many = List(8) { Account("$it", "Account $it", "$it@example.com", pictureUrl = null) }
        show(*many.toTypedArray())
        fun assertWhole(tag: String) {
            val on = tv.bounds(tag)
            assertTrue(on.left >= 176f && on.right <= 1920f, "$tag: $on")
            val first = tv.bounds("account 0")
            assertEquals(0f, (176f - first.left) % 384f, 1f, "$tag: $first")
        }
        val tags = List(8) { "account $it" } + "add account"
        tags.forEachIndexed { index, tag ->
            if (index > 0) tv.press(Key.DirectionRight)
            tv.compose.onNodeWithTag(tag).assertIsFocused()
            assertWhole(tag)
        }
        tags.dropLast(1).reversed().forEach { tag ->
            tv.press(Key.DirectionLeft)
            tv.compose.onNodeWithTag(tag).assertIsFocused()
            assertWhole(tag)
        }
        assertEquals(176f, tv.bounds("account 0").left, 1f)
    }

    @Test
    fun `OK uses an account, once, its picture turning until that is done`() {
        tv.compose.mainClock.autoAdvance = false
        show(maya, livingRoom, slow = true)
        fun settle() = tv.compose.mainClock.advanceTimeBy(1_000)
        fun turns(): Boolean {
            val before = tv.screen()
            tv.compose.mainClock.advanceTimeBy(300)
            val after = tv.screen()
            return (880 until 1120).any { before[it, 410] != after[it, 410] }
        }
        settle()
        tv.press(Key.DirectionRight)
        settle()
        assertEquals(false, turns())

        tv.press(Key.DirectionCenter)
        settle()
        assertTrue(turns())
        press(listOf(Key.DirectionCenter, Key.DirectionLeft, Key.DirectionCenter))
        settle()
        assertEquals(1, accounts.chosen)
        assertEquals(0, closed)

        accounts.answer()
        settle()
        assertEquals(livingRoom, (accounts.state.value as AccountsState.Known).current)
        assertEquals(false, turns())
    }

    @Test
    fun `OK on the one in use only closes the page, and Add account opens the sign-in`() {
        show(maya)
        tv.press(Key.DirectionCenter)
        assertEquals(1, closed)
        assertEquals(0, accounts.chosen)

        press(listOf(Key.DirectionRight, Key.DirectionCenter))
        assertEquals(1, added)
        tv.restore()
        assertEquals("Add account", focused())
    }

    @Test
    fun `Remove asks first, and Cancel and Back leave everything as it was`() {
        show(maya, livingRoom)
        tv.press(Key.DirectionRight)
        listOf({ tv.press(Key.DirectionCenter) }, { tv.back() }).forEach { leave ->
            if (focused() != "Remove") tv.press(Key.DirectionDown)
            tv.press(Key.DirectionCenter)
            tv.compose.onNodeWithText("Remove Living room from this TV?").assertIsDisplayed()
            tv.compose.onNodeWithText(
                "This deletes only the sign-in kept on this TV: the account itself doesn't change. " +
                    "To use it here again, you sign in with a new code.",
            ).assertIsDisplayed()
            assertEquals("Cancel", focused())

            leave()
            tv.compose.onNodeWithText("Remove Living room from this TV?").assertDoesNotExist()
            assertEquals("Remove", focused())
        }
        assertEquals(listOf(maya, livingRoom), left)
        assertEquals(false, tv.left)
    }

    private fun remove() = press(listOf(Key.DirectionDown, Key.DirectionCenter, Key.DirectionRight, Key.DirectionCenter))

    @Test
    fun `an account that goes leaves the focus to the next one, or to the one before`() {
        val third = Account("third", "Third", null, pictureUrl = null)
        show(maya, livingRoom, third)
        remove()
        assertEquals(listOf(livingRoom, third), left)
        assertEquals("Living room, livingroom@example.com", focused())

        tv.press(Key.DirectionRight)
        remove()
        assertEquals(listOf(livingRoom), left)
        assertEquals("Living room, livingroom@example.com", focused())
    }

    @Test
    fun `nothing else is done while an account is being removed`() {
        tv.compose.mainClock.autoAdvance = false
        show(maya, livingRoom, slow = true)
        fun step(key: Key) {
            tv.press(key)
            tv.compose.mainClock.advanceTimeBy(1_000)
        }
        tv.compose.mainClock.advanceTimeBy(1_000)
        listOf(Key.DirectionRight, Key.DirectionDown, Key.DirectionCenter, Key.DirectionRight, Key.DirectionCenter).forEach(::step)
        listOf(Key.DirectionUp, Key.DirectionLeft, Key.DirectionCenter).forEach(::step)
        assertEquals(0, closed)
        assertEquals(0, accounts.chosen)

        accounts.answer()
        tv.compose.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(maya), left)
        assertEquals("Maya, maya@example.com", focused())
    }
}
