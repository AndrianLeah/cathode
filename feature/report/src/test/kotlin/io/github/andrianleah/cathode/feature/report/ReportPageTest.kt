package io.github.andrianleah.cathode.feature.report

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Report
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.scan
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.assertEquals

/** The places are those of the drawings under "Crash reports", in their px. */
@RunWith(RobolectricTestRunner::class)
class ReportPageTest {
    @get:Rule val tv = TvRule()

    private val zone = TimeZone.getDefault()
    private val code = Rect(1016f, 152f, 1792f, 928f)
    private var left = 0
    private var shown = 0

    @BeforeTest
    fun inItaly() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
        Settings.System.putString(
            ApplicationProvider.getApplicationContext<Context>().contentResolver, Settings.System.TIME_12_24, "24",
        )
    }

    @AfterTest fun asItWas() = TimeZone.setDefault(zone)

    private fun show(report: Report, afterCrash: Boolean) {
        tv.show { CathodeTheme { ReportPage(report, afterCrash, onShown = { shown++ }, onLeave = { left++ }) } }
        tv.compose.waitUntil(5_000) { shown > 0 }
    }

    private fun assertTop(expected: Float, text: String) {
        val place = tv.compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        assertEquals(expected, place.top, 1f, text)
    }

    private fun assertButton(place: Rect, label: String) {
        tv.compose.onNodeWithText(label).assertIsFocused()
        assertNear(place, tv.drawn(Rect(100f, 700f, 1000f, 1000f)) { it == SysColor.inverseSurface }, 2f)
    }

    @Test
    fun `after a crash it says so, and what to do with the code`() {
        show(FakeReports.CRASHED, afterCrash = true)
        assertTop(244f, "Cathode closed unexpectedly")
        assertTop(444f + 16, "Scan the code with your phone")
        assertTop(532f + 16, "Read the report there, then choose how to send it")
        assertTop(636f, "Nothing is sent until you do. The report says nothing about your account, your videos or your searches.")
        assertButton(Rect(176f, 756f, 367f, 836f), "Continue")
        assertNear(code, tv.drawn(code.inflate(20f)) { it == SysColor.onSurface })
        assertEquals(FakeReports.CRASHED.link, tv.scan(code))
    }

    @Test
    fun `from Settings it says which crash it has`() {
        show(FakeReports.CRASHED, afterCrash = false)
        assertTop(284f, "Report a problem")
        assertTop(492f + 16, "Read the report there, then choose how to send it")
        assertTop(
            596f, "It has the crash of December 27 at 08:16. It says nothing about your account, your videos or your searches.",
        )
        assertButton(Rect(176f, 716f, 313f, 796f), "Done")
        assertEquals(FakeReports.CRASHED.link, tv.scan(code))
    }

    @Test
    fun `without a crash it asks what is wrong`() {
        show(FakeReports.NOTHING_CRASHED, afterCrash = false)
        assertTop(264f, "Report a problem")
        assertTop(472f + 16, "Write what is wrong, then choose how to send it")
        assertTop(
            576f,
            "The report has the version of Cathode and the model of this TV. It says nothing about your account, your videos or your searches.",
        )
        assertButton(Rect(176f, 736f, 313f, 816f), "Done")
        assertEquals(FakeReports.NOTHING_CRASHED.link, tv.scan(code))
    }

    @Test
    fun `OK leaves it, and so does Back`() {
        show(FakeReports.CRASHED, afterCrash = true)
        tv.press(Key.DirectionCenter)
        assertEquals(1, left)
        tv.back()
        assertEquals(2, left)
        assertEquals(1, shown)
    }

    @Test
    fun `no other key takes the focus from the button`() {
        show(FakeReports.CRASHED, afterCrash = true)
        listOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown).forEach {
            tv.press(it)
            tv.compose.onNodeWithText("Continue").assertIsFocused()
        }
        assertEquals(0, left)
    }
}
