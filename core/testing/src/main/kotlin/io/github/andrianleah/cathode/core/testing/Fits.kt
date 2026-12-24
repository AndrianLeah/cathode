package io.github.andrianleah.cathode.core.testing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import io.github.andrianleah.cathode.core.model.Language
import java.util.Locale

/** The languages Cathode speaks, as Android names them. */
private val languages: List<Locale> = Language.entries.mapNotNull { it.tag }.map(Locale::forLanguageTag)

/**
 * Whether some of it is not seen: a line ends early or is longer than its place, or lines are missing. Its own
 * `hasVisualOverflow` is true of letters a little taller than their line, and of a line shorter than the room it was given.
 */
private val TextLayoutResult.isCut: Boolean
    get() = multiParagraph.didExceedMaxLines || (0 until lineCount).any { isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > size.width + 1 } ||
        multiParagraph.height - size.height > multiParagraph.height / lineCount / 2

/** The texts that are cut off where they stand, or end in an ellipsis. */
private fun TvRule.cutTexts(): Set<String> = compose.runOnIdle {
    placed(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)).mapNotNull { node ->
        val laidOut = mutableListOf<TextLayoutResult>()
        val isKnown = node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(laidOut) == true
        laidOut.singleOrNull()?.takeIf { isKnown && it.isCut }?.layoutInput?.text?.text
    }.toSet()
}

/** Nothing that shows is cut, not even a name. */
fun TvRule.assertWhole() = cutTexts().let { if (it.isNotEmpty()) throw AssertionError("Cut: $it") }

/** Whatever shows is as whole in every language as it is in English, in which [speak] has it now; names may be cut in all. */
fun TvRule.assertFits(speak: (Locale) -> Unit) {
    fun cut(language: Locale): Set<String> {
        compose.runOnIdle { speak(language) }
        compose.mainClock.advanceTimeBy(1_000)
        return cutTexts()
    }
    val names = cut(Locale.ENGLISH)
    val cut = languages.associateWith { cut(it) - names }.filterValues { it.isNotEmpty() }
    cut(Locale.ENGLISH)
    if (cut.isNotEmpty()) throw AssertionError("Cut: $cut")
}
