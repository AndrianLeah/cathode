package io.github.andrianleah.cathode.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** The rail, open, with every section's name in every language Cathode speaks. */
@RunWith(RobolectricTestRunner::class)
class RailLabelsTest {
    @get:Rule val tv = TvRule()

    private var speaks by mutableStateOf(Locale.ENGLISH)

    private val names = listOf(
        io.github.andrianleah.cathode.feature.account.R.string.sign_in_name,
        io.github.andrianleah.cathode.feature.search.R.string.search,
        io.github.andrianleah.cathode.feature.home.R.string.home_name,
        io.github.andrianleah.cathode.feature.subscriptions.R.string.subscriptions_name,
        io.github.andrianleah.cathode.feature.live.R.string.live_name,
        io.github.andrianleah.cathode.feature.library.R.string.library_name,
        io.github.andrianleah.cathode.feature.settings.R.string.settings_name,
    )

    @Test
    fun `every name fits in the rail`() {
        tv.show {
            CathodeTheme {
                WithLanguage(speaks) {
                    val items = RailSamples.english.zip(names) { item, name -> item.copy(label = stringResource(name)) }
                    Rail(items, selected = 2, open = true, onSelect = {})
                }
            }
        }
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.assertFits { speaks = it }
        listOf("de", "ru", "uk").forEach {
            speaks = Locale.forLanguageTag(it)
            tv.compose.mainClock.advanceTimeBy(500)
            tv.savePicture("rail-$it")
        }
    }
}
