package io.github.andrianleah.cathode.feature.update

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.FakeUpdates
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertTrue

/** The question in every language Cathode speaks. */
@RunWith(RobolectricTestRunner::class)
class LanguagesTest {
    @get:Rule val tv = TvRule()

    private var speaks by mutableStateOf(Locale.ENGLISH)
    private val updates = FakeUpdates()

    private fun show() = tv.show {
        WithLanguage(speaks) {
            Pages(updates, remember { Quiet() }, remember { FakeScreen() }) { Box(Modifier.focusable()) }
        }
    }

    private val all = mapOf(
        "ready" to UpdateState.Ready(next), "downloading" to UpdateState.Downloading(next, 6_000_000, 14_000_000),
        "not-allowed" to UpdateState.NotAllowed(next), "failed" to UpdateState.Failed(next),
    )

    @Test
    fun `whatever it says fits, its answers beside each other`() {
        show()
        for ((name, state) in all) {
            tv.compose.runOnIdle { updates.state.value = state }
            tv.after(2_000)
            tv.assertFits { speaks = it }
            for (language in Language.entries.mapNotNull { it.tag }) {
                tv.compose.runOnIdle { speaks = Locale.forLanguageTag(language) }
                tv.after(1_000)
                val answers = tv.placed(hasClickAction()).map { it.boundsInRoot }
                assertTrue(answers.isNotEmpty() && answers.all { it.right <= 1296f && it.height == 80f }, "$name in $language: $answers")
                tv.savePicture("language-$language-$name")
            }
            speaks = Locale.ENGLISH
        }
    }
}
