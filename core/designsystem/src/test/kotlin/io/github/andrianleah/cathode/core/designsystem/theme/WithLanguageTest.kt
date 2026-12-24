package io.github.andrianleah.cathode.core.designsystem.theme

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
class WithLanguageTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `the texts change where they are, and all else stays`() {
        var locale by mutableStateOf(Locale.ENGLISH)
        val contexts = mutableListOf<Context>()
        var made = 0
        tv.show {
            val around = LocalContext.current
            WithLanguage(locale) {
                contexts += LocalContext.current
                assertSame(around, LocalContext.current)
                val count = remember { ++made }
                Column {
                    Text(stringResource(android.R.string.cancel))
                    Text("made $count")
                    Text(LocalConfiguration.current.locales[0].language)
                }
            }
        }
        listOf("Cancel", "made 1", "en").forEach { tv.compose.onNodeWithText(it).assertExists() }

        locale = Locale.ITALIAN

        listOf("Annulla", "made 1", "it").forEach { tv.compose.onNodeWithText(it).assertExists() }
        assertEquals(1, contexts.distinct().size)
    }
}
