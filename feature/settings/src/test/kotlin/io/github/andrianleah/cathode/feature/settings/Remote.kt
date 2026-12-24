package io.github.andrianleah.cathode.feature.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isFocused
import io.github.andrianleah.cathode.core.testing.TvRule

/** Waits until what is made ahead is out of sight: for its first second it is drawn, though nobody sees it. */
internal fun TvRule.settle() {
    compose.mainClock.advanceTimeBy(1_500)
    compose.waitForIdle()
}

/** What has the focus, by what it says. */
internal fun TvRule.focused(): String = compose.onNode(isFocused()).fetchSemanticsNode().config.run {
    getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: getOrNull(SemanticsProperties.Text).orEmpty().joinToString()
}
