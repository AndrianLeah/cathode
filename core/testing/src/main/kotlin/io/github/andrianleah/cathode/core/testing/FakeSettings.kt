package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Settings that last as long as a test. */
class FakeSettings(
    language: Language = Language.Device,
    compactCards: Boolean = false,
    skipped: Set<SegmentKind> = emptySet(),
) : Settings {
    override val language = MutableStateFlow(language)
    override val compactCards = MutableStateFlow(compactCards)
    override val skipped = MutableStateFlow(skipped)

    override fun setLanguage(language: Language) {
        this.language.value = language
    }

    override fun setCompactCards(on: Boolean) {
        compactCards.value = on
    }

    override fun setSkipped(kind: SegmentKind, on: Boolean) = skipped.update { if (on) it + kind else it - kind }
}
