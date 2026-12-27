package io.github.andrianleah.cathode.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.component.Choice
import io.github.andrianleah.cathode.core.designsystem.component.Question
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.locale
import io.github.andrianleah.cathode.core.navigation.LocalOverPages
import io.github.andrianleah.cathode.core.navigation.OverPages
import io.github.andrianleah.cathode.core.navigation.StandsOver
import io.github.andrianleah.cathode.core.navigation.under
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The places are those of drawings 28 and 29, in their px. */
@RunWith(RobolectricTestRunner::class)
class SettingsPageTest {
    @get:Rule val tv = TvRule()

    private lateinit var settings: FakeSettings
    private lateinit var accounts: FakeAccounts
    private val reports = FakeReports()
    private val opened = mutableListOf<String>()

    private val zone = TimeZone.getDefault()

    @BeforeTest fun inItaly() = TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
    @AfterTest fun asItWas() = TimeZone.setDefault(zone)

    /** The page in the language that is set, as the app shows it, on a TV in English. */
    private fun show(settings: FakeSettings = FakeSettings(), vararg all: Account = arrayOf(maya)) {
        this.settings = settings
        accounts = FakeAccounts(*all)
        tv.show {
            val language by settings.language.collectAsState()
            CathodeTheme {
                WithLanguage(language.locale(Locale.ENGLISH)) {
                    Page(settings, accounts, reports = reports, onOpen = { opened += it })
                }
            }
        }
    }

    private fun press(keys: List<Key>) = keys.forEach { tv.press(it) }
    private fun letters(within: Rect, color: Color = SysColor.onSurface) = tv.drawn(within) { it == color }

    private fun beside() = tv.beside()

    @Test
    fun `everything is where it is drawn`() {
        show()
        tv.settle()
        assertNear(Rect(177f, 65f, 441f, 118f), letters(Rect(100f, 0f, 1900f, 140f)), 6f)
        listOf("Accounts", "Language", "Compact", "Skipping", "Link", "Wake", "Updates", "Report", "About").forEachIndexed { index, row ->
            assertNear(Rect(176f, 152f + 96 * index, 1072f, 248f + 96 * index), tv.bounds("row $row"))
        }
        assertTrue(tv.bounds("row About").bottom <= 1080f - 64f, "the last row is as far from the edge as the title")
        assertEquals(Offset(1136f, 152f), tv.bounds("line 0").topLeft)
        tv.press(Key.DirectionDown)
        assertNear(Rect(1136f, 160f, 1448f, 240f), tv.bounds("language Device"), 12f)
        assertEquals(1136f, tv.bounds("language Dutch").left)
        assertEquals(832f, tv.bounds("language Dutch").top)
        assertEquals(1480f, tv.bounds("language Polish").left) // Past "Português (Brasil)" in bold.
        assertEquals(160f, tv.bounds("language Polish").top)
    }

    @Test
    fun `the rows say what is set, and beside each stands what it is`() {
        show(FakeSettings(skipped = setOf(SegmentKind.Sponsor, SegmentKind.Outro)))
        assertEquals("Accounts, Maya", tv.focused())
        assertEquals(listOf("Change account, add one, or remove one from this TV.", "Each account has its own settings."), beside())

        tv.press(Key.DirectionDown)
        assertEquals("Language, English", tv.focused())
        assertEquals(16, beside().size)

        tv.press(Key.DirectionDown)
        assertEquals("Compact cards", tv.focused())
        assertEquals(listOf("Smaller cards, four in a row instead of three, wherever videos stand in rows."), beside())

        tv.press(Key.DirectionDown)
        assertEquals("Skip automatically, 2 of 7", tv.focused())
        assertEquals(listOf("Goes past the parts of a video that its viewers have marked. You choose which."), beside())

        tv.press(Key.DirectionDown)
        assertEquals("Link a phone", tv.focused())
        assertEquals(1, beside().size)

        tv.press(Key.DirectionDown)
        assertEquals("Wake up for a cast", tv.focused())
        assertEquals("Link a phone first.", beside().last())

        tv.press(Key.DirectionDown)
        assertEquals("Updates, Version 1.0", tv.focused())
        assertEquals(1, beside().size)

        tv.press(Key.DirectionDown)
        assertEquals("Report a problem", tv.focused())
        assertEquals(listOf("Shows a code to scan with your phone. The report opens there, and you choose how to send it."), beside())

        tv.press(Key.DirectionDown)
        assertEquals("About", tv.focused())
        assertEquals("Cathode 1.0", beside().first())
        assertTrue(beside().any { "SponsorBlock" in it && "CC BY-NC-SA 4.0" in it })
        assertTrue(beside().any { "SmartTube" in it })

        tv.press(Key.DirectionDown)
        assertEquals("About", tv.focused())
    }

    @Test
    fun `OK opens Accounts, what to skip and the report, and nothing on About`() {
        show()
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("accounts"), opened)
        tv.press(Key.DirectionDown, times = 3)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("accounts", "skipping"), opened)
        tv.press(Key.DirectionDown, times = 4)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("accounts", "skipping", "report"), opened)
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("accounts", "skipping", "report"), opened)
        assertEquals("About", tv.focused())
    }

    @Test
    fun `beside the report stands when the last crash was, once there is one`() {
        show()
        tv.press(Key.DirectionDown, times = 7)
        assertEquals(1, beside().size)

        tv.compose.runOnIdle { reports.last.value = FakeReports.CRASHED }
        assertEquals("The last crash was on December 27 at 8:16 AM.", beside().last().replace('\u202F', ' '))
        assertEquals(2, beside().size)
    }

    @Test
    fun `nobody signed in can sign in, and while that is still being read the row says nothing`() {
        show(all = emptyArray())
        assertEquals("Accounts, Sign in", tv.focused())
        assertEquals(listOf("Sign in to see your subscriptions, playlists and history, and a Home of your own."), beside())

        tv.compose.runOnIdle { accounts.state.value = AccountsState.Reading }
        assertEquals("Accounts", tv.focused())
        assertEquals(emptyList(), beside())
    }

    @Test
    fun `a long name ends before the arrow, which stays where it is`() {
        show(all = arrayOf(maya.copy(name = "Maya ".repeat(12).trim())))
        tv.press(Key.DirectionDown)
        val short = letters(Rect(1000f, 250f, 1072f, 340f), SysColor.inverseOnSurface)
        tv.press(Key.DirectionUp)
        val long = letters(Rect(1000f, 154f, 1072f, 244f), SysColor.inverseOnSurface)
        assertNear(short.translate(0f, -96f), long)
    }

    @Test
    fun `all or none of the parts have words of their own`() {
        show()
        tv.press(Key.DirectionDown, times = 3)
        assertEquals("Skip automatically, Off", tv.focused())
        tv.compose.runOnIdle { SegmentKind.entries.forEach { settings.setSkipped(it, true) } }
        assertEquals("Skip automatically, All", tv.focused())
    }

    @Test
    fun `Compact cards are on or off at once, and the small Home with them`() {
        show()
        tv.press(Key.DirectionDown, times = 2)
        tv.compose.onNodeWithTag("row Compact").assertIsOff()
        val off = tv.screen().run { List(20) { this[1136 + it * 36, 300] } }
        tv.press(Key.DirectionCenter)
        tv.compose.onNodeWithTag("row Compact").assertIsOn()
        assertTrue(settings.compactCards.value)
        assertTrue(off != tv.screen().run { List(20) { this[1136 + it * 36, 300] } })
        tv.press(Key.DirectionRight)
        assertEquals("Compact cards", tv.focused())
        tv.press(Key.DirectionCenter)
        assertEquals(false, settings.compactCards.value)
    }

    @Test
    fun `OK and Right go to the language in use, Left and Back return to its row`() {
        show(FakeSettings(Language.Polish))
        press(listOf(Key.DirectionDown, Key.DirectionCenter))
        assertEquals("Polski", tv.focused())
        tv.press(Key.DirectionLeft)
        assertEquals("Język telewizora", tv.focused())
        tv.press(Key.DirectionLeft)
        assertEquals("Język, Polski", tv.focused())

        tv.press(Key.DirectionRight)
        assertEquals("Polski", tv.focused())
        tv.press(Key.DirectionRight)
        assertEquals("Polski", tv.focused())
        tv.back()
        assertEquals("Język, Polski", tv.focused())
        assertEquals(false, tv.left)
    }

    @Test
    fun `a language is chosen at once, and keeps the focus`() {
        show()
        press(listOf(Key.DirectionDown, Key.DirectionCenter))
        tv.compose.onNodeWithTag("language Device").assertIsSelected()
        press(listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionCenter))
        assertEquals(Language.Italian, settings.language.value)
        assertEquals("Italiano", tv.focused())
        tv.compose.onNodeWithTag("language Italian").assertIsSelected()
        tv.press(Key.DirectionRight)
        assertEquals("Русский", tv.focused())
    }

    @Test
    fun `the device's language has the row name the one it is`() {
        show()
        tv.press(Key.DirectionDown)
        assertEquals("Language, English", tv.focused())
        tv.compose.onNodeWithTag("language Device").assertIsSelected()
    }

    @Test
    fun `the second column stays, whatever is chosen or has the focus in the first`() {
        show()
        press(listOf(Key.DirectionDown, Key.DirectionCenter))
        val places = List(8) {
            tv.press(Key.DirectionCenter)
            val place = tv.bounds("language Polish")
            tv.press(Key.DirectionDown)
            place
        }
        assertEquals(1, places.distinct().size, "$places")
    }

    @Test
    fun `a held Left stops at the rows`() {
        show(FakeSettings(Language.Korean))
        press(listOf(Key.DirectionDown, Key.DirectionRight))
        assertEquals("한국어", tv.focused())
        tv.hold(Key.DirectionLeft, 2_000)
        assertEquals("언어, 한국어", tv.focused())
    }

    @Test
    fun `the languages take the focus from their own row alone, also while they fade`() {
        show()
        tv.press(Key.DirectionRight) // In the first second they are drawn already, though nobody sees them.
        assertEquals("Accounts, Maya", tv.focused())
        tv.press(Key.DirectionDown)
        tv.compose.waitForIdle()
        tv.compose.mainClock.autoAdvance = false
        press(listOf(Key.DirectionDown, Key.DirectionRight))
        tv.compose.mainClock.autoAdvance = true
        assertEquals("Compact cards", tv.focused())
    }

    @Test
    fun `it opens where it was left, also after the app had to stop`() {
        show()
        tv.press(Key.DirectionDown, times = 2)
        tv.restore()
        assertEquals("Compact cards", tv.focused())
        press(listOf(Key.DirectionUp, Key.DirectionRight))
        tv.restore()
        assertEquals("Language, English", tv.focused())
    }

    @Test
    fun `a step makes again only the row it leaves and the one it comes to`() {
        show()
        tv.settle()
        repeat(7) { step ->
            val made = tv.composed("ListRow") {
                tv.press(Key.DirectionDown)
                tv.settle()
            }
            assertTrue(made <= 2, "$made rows with step ${step + 1}")
        }
    }

    @Test
    fun `another language changes the words where they are`() {
        show()
        tv.press(Key.DirectionDown)
        tv.compose.runOnIdle { settings.setLanguage(Language.Japanese) }
        assertEquals("日本語", tv.focused().substringAfter(", "))
        assertEquals("日本語", beside().single { it == "日本語" })
    }

    /** Whoever comes to the languages begins with the chosen one; whoever comes back to them does not. */
    @Test
    fun `what stood over the page gives the focus back to the very language it was on`() {
        var asks by mutableStateOf(false)
        settings = FakeSettings()
        tv.show {
            val over = remember { OverPages() }
            CompositionLocalProvider(LocalOverPages provides over) {
                CathodeTheme {
                    Box(Modifier.under(over)) { Page(settings) }
                    StandsOver(asks) { Question("Now?", "", Choice("Yes") {}, null, onDismiss = {}) }
                }
            }
        }
        press(listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionDown, Key.DirectionDown))
        tv.settle()
        val on = tv.focused()
        assertTrue("(" !in on && on != "Yes", on)

        tv.compose.runOnIdle { asks = true }
        tv.settle()
        assertEquals("Yes", tv.focused())
        tv.compose.runOnIdle { asks = false }
        tv.settle()
        assertEquals(on, tv.focused())
        assertEquals(Language.Device, settings.language.value)
        tv.back()
        assertEquals("Language, English", tv.focused())
    }
}
