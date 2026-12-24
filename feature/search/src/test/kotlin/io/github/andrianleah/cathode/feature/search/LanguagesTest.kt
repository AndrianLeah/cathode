package io.github.andrianleah.cathode.feature.search

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeSearch
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Search in every language Cathode speaks. */
@RunWith(RobolectricTestRunner::class)
class LanguagesTest {
    @get:Rule val tv = TvRule()

    private var speaks by mutableStateOf(Locale.ENGLISH)
    private val model = SearchModel(FakeSearch(), FakeConnection(), SavedStateHandle())

    private fun show() {
        tv.show { CathodeTheme { WithLanguage(speaks) { SearchPage(model, remember { FakeEar() }, remember { SearchKey() }, onOpen = {}) } } }
        pass()
    }

    private fun pass() {
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS)
        tv.compose.waitForIdle()
    }

    @Test
    fun `the keys fit, and what stands there when nothing is found`() {
        show()
        tv.assertFits { speaks = it }
        tv.compose.runOnIdle { model.choose("cabni bye hnad") }
        pass()
        tv.assertFits { speaks = it }
    }
}
