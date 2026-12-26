package io.github.andrianleah.cathode

import android.os.LocaleList
import androidx.compose.ui.platform.LocalConfiguration
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class AsSetTest {
    @get:Rule val tv = TvRule()

    private val before = LocaleList.getDefault()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val settings = FakeSettings(Language.German, compactCards = true)
    private val seen = mutableListOf<Pair<CardSize, String>>()

    @After
    fun `as it was`() {
        scope.cancel()
        LocaleList.setDefault(before)
    }

    @Test
    fun `what shows has its cards and its language as they are set, from the first frame on`() {
        val language = AppLanguage(settings, Locale.ITALY, scope) {}
        tv.show {
            AsSet(language, settings) { seen += LocalCardSize.current to LocalConfiguration.current.locales[0].language }
        }
        tv.compose.runOnIdle { assertEquals(listOf(CardSize.Compact to "de"), seen.toList()) }

        settings.setCompactCards(false)
        tv.compose.runOnIdle { assertEquals(CardSize.Default to "de", seen.last()) }
    }
}
