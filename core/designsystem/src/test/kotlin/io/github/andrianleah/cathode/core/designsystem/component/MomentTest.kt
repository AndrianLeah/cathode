package io.github.andrianleah.cathode.core.designsystem.component

import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.util.Locale
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.assertEquals

/** A day and a time, in the language Cathode speaks and as the TV has its clock. */
@RunWith(RobolectricTestRunner::class)
class MomentTest {
    @get:Rule val tv = TvRule()

    private val zone = TimeZone.getDefault()
    private var speaks by mutableStateOf(Locale.ENGLISH)
    private var said = ""

    @BeforeTest fun inItaly() = TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
    @AfterTest fun asItWas() = TimeZone.setDefault(zone)

    private fun clock(hours: Int) {
        Settings.System.putString(
            ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver, Settings.System.TIME_12_24, "$hours",
        )
    }

    private fun show() = tv.show {
        WithLanguage(speaks) {
            val at = Instant.parse("2026-12-27T07:16:00Z")
            said = "${dayOf(at)} | ${timeOf(at)}"
        }
    }

    private fun assertSaid(expected: String) {
        tv.compose.waitForIdle()
        assertEquals(expected, said.replace('\u202F', ' '))
    }

    @Test
    fun `the day has its month in words, as each language writes the two`() {
        clock(24)
        show()
        assertSaid("December 27 | 08:16")
        mapOf(
            "it" to "27 dicembre | 08:16", "de" to "27. Dezember | 08:16", "pl" to "27 grudnia | 08:16", "ru" to "27 декабря | 08:16",
            "pt" to "27 de dezembro | 08:16", "ja" to "12月27日 | 8:16", "ko" to "12월 27일 | 08:16",
        ).forEach { (language, words) ->
            speaks = Locale.forLanguageTag(language)
            assertSaid(words)
        }
    }

    @Test
    fun `the time is of twelve hours where the TV's clock is`() {
        clock(12)
        show()
        assertSaid("December 27 | 8:16 AM")
    }
}
