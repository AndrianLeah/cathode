package io.github.andrianleah.cathode.feature.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.Choice
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.component.HomePreview
import io.github.andrianleah.cathode.core.designsystem.component.LoadingLine
import io.github.andrianleah.cathode.core.designsystem.component.Option
import io.github.andrianleah.cathode.core.designsystem.component.TextButton
import io.github.andrianleah.cathode.core.designsystem.component.dayOf
import io.github.andrianleah.cathode.core.designsystem.component.timeOf
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.model.Updates

/**
 * A page of settings: its [title], a [row] under the other for each of [all], and [beside] them what the one you are [on]
 * is about. The focus comes to that row, from wherever; [onInside] says whether it is in what stands beside them.
 */
@Composable
internal fun <T : Any> Rows(
    title: String,
    all: List<T>,
    on: T,
    onOn: (T) -> Unit,
    place: FocusRequester,
    row: @Composable (T, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    onInside: (Boolean) -> Unit = {},
    beside: @Composable (T) -> Unit,
) = Box(modifier.fillMaxSize().padding(top = Space.pageTop)) {
    LaunchedEffect(Unit) { place.requestFocus() }
    ExactText(title, Type.headlineLargeEmphasized, SysColor.onSurface, Modifier.padding(start = Space.pageStart).semantics { heading() })
    val places = remember(all) { all.associateWith { FocusRequester() } }
    Column(
        Modifier
            .offset(Space.pageStart, TOP)
            .focusRequester(place)
            .focusProperties { onEnter = { places.getValue(on).requestFocus() } }
            .focusGroup(),
    ) {
        all.forEach { one ->
            row(one, Modifier.testTag("row $one").focusRequester(places.getValue(one)).onFocusChanged { if (it.isFocused) onOn(one) })
        }
    }
    // Not with the page's first frame, which has enough to do, but one by one after it.
    val ready by produceState(0, all) { while (value < all.size) withFrameNanos { value++ } }
    Box(
        Modifier
            .offset(Space.pageStart + Size.list + Space.stage, TOP)
            .width(Size.pane)
            .testTag("pane")
            .onFocusChanged { onInside(it.hasFocus) },
    ) {
        all.forEachIndexed { index, one -> Fading(on == one, ahead = index < ready) { beside(one) } }
    }
}

/** From the title's top to the rows'. */
private val TOP = Space.step20 + Space.step6

/** What a setting does, in a few [lines], under a [title] or not. */
@Composable
internal fun Lines(vararg lines: String, title: String? = null) = Column {
    if (title != null) Title(title, Modifier.padding(bottom = Space.step8))
    Column(verticalArrangement = Arrangement.spacedBy(Space.step4)) {
        lines.forEachIndexed { index, line ->
            ExactText(line, Type.bodyMedium, SysColor.onSurfaceVariant, Modifier.testTag("line $index"), maxLines = Int.MAX_VALUE)
        }
    }
}

/** What a pane is about, where its words alone do not say it. */
@Composable
internal fun Title(text: String, modifier: Modifier = Modifier) =
    ExactText(text, Type.headlineSmallEmphasized, SysColor.onSurface, modifier)

/**
 * What there is to press under a pane's words. [entry] gives the focus to the first of the [choices], but only while they
 * are what is [open]: they are also there before they show, and as they fade. Up and down do not lead out of them, since
 * there is nothing above or below, and the rows are where one leaves for on purpose.
 */
@Composable
internal fun Answers(entry: FocusRequester, open: () -> Boolean, vararg choices: Choice) {
    val first = remember { FocusRequester() }
    Row(
        Modifier
            .focusRequester(entry)
            .focusProperties {
                onEnter = { if (open()) first.requestFocus() else cancelFocusChange() }
                onExit = { if (requestedFocusDirection in listOf(FocusDirection.Up, FocusDirection.Down)) cancelFocusChange() }
            }
            .focusGroup(),
        Arrangement.spacedBy(Space.step4),
    ) {
        choices.forEachIndexed { index, choice ->
            TextButton(choice.label, choice.onChoose, if (index == 0) Modifier.focusRequester(first) else Modifier)
        }
    }
}

/** A small Home as it is now, and what the setting does to it. */
@Composable
internal fun CompactPane(compact: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(Space.step8)) {
    HomePreview(cards = if (compact) 4 else 3)
    Lines(stringResource(R.string.settings_compact_body))
}

/** Whether there is a newer version, as far as is known. A question over the page offers one, so nothing is said of it here. */
@Composable
internal fun UpdatesPane(updates: Updates, open: () -> Boolean) {
    val state = updates.state.collectAsStateWithLifecycle()
    // A download says how far it is many times a second.
    val looked by remember(state) { derivedStateOf { state.value.takeUnless { it is UpdateState.Offer } ?: UpdateState.Unknown } }
    val turns by remember { derivedStateOf { looked == UpdateState.Looking && open() } }
    Fading(looked.takeIf { it != UpdateState.Looking }) {
        Lines(
            stringResource(
                when (it) {
                    UpdateState.UpToDate -> R.string.settings_updates_none
                    UpdateState.NoAnswer -> R.string.settings_updates_no_answer
                    else -> R.string.settings_updates_body
                },
            ),
        )
    }
    Fading(turns) { LoadingLine(stringResource(R.string.settings_updates_looking)) }
}

/** What the project is, whose work it stands on, and where all of it is. */
@Composable
internal fun AboutPane(version: String) = Lines(
    stringResource(R.string.settings_about_licence),
    stringResource(R.string.settings_about_engine),
    stringResource(R.string.settings_about_parts),
    stringResource(R.string.settings_about_looks),
    stringResource(R.string.settings_about_source),
    title = stringResource(R.string.settings_about_version, version),
)

/**
 * The languages in two columns, each level with a row. [entry] gives the focus to the [chosen] one, but only while the
 * languages are what is [open]: they are also there before they show, and as they fade.
 */
@Composable
internal fun LanguagesPane(chosen: Language, open: () -> Boolean, entry: FocusRequester, onChoose: (Language) -> Unit) {
    val places = remember { Language.entries.associateWith { FocusRequester() } }
    Box(
        Modifier
            .focusRequester(entry)
            .focusProperties { onEnter = { if (open()) places.getValue(chosen).requestFocus() else cancelFocusChange() } }
            .focusGroup()
            .selectableGroup(),
    ) {
        Language.entries.chunked(Language.entries.size / 2).forEachIndexed { column, languages ->
            Column(Modifier.offset(x = SECOND * column)) {
                languages.forEach { language ->
                    Box(Modifier.height(Size.listRow), Alignment.CenterStart) {
                        Option(
                            language.ownName ?: stringResource(R.string.settings_language_device),
                            chosen = language == chosen, onChoose = { onChoose(language) },
                            Modifier.testTag("language $language").focusRequester(places.getValue(language)).widthIn(max = SECOND - Space.step1),
                            language = language.tag, // So that Chinese and Japanese keep their own shapes.
                        )
                    }
                }
            }
        }
    }
}

/** Where the second column stands, whichever is chosen: a little before the middle, past the longest name in bold. */
private val SECOND = Size.pane / 2 - Space.step4

/** What the report is for, and when the last crash was. */
@Composable
internal fun ReportPane(reports: Reports) {
    val last by reports.last.collectAsStateWithLifecycle()
    val crashed = last?.crashedAt?.let { stringResource(R.string.settings_report_last, dayOf(it), timeOf(it)) }
    Lines(*listOfNotNull(stringResource(R.string.settings_report_body), crashed).toTypedArray())
}
