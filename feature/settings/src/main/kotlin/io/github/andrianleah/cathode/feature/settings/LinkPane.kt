package io.github.andrianleah.cathode.feature.settings

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.Choice
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.component.LoadingShape
import io.github.andrianleah.cathode.core.designsystem.component.Step
import io.github.andrianleah.cathode.core.designsystem.component.WaitingLine
import io.github.andrianleah.cathode.core.designsystem.component.line
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.Linking
import io.github.andrianleah.cathode.core.navigation.Undisturbed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Where linking a phone has come to. */
@Immutable
internal sealed interface LinkStep {
    /** What to do on the phone. The [code] is null while it is on its way; [another]: a phone was linked before. */
    data class Enter(val another: Boolean, val code: String?) : LinkStep
    data object NoCode : LinkStep
    data object Linked : LinkStep
}

/** Links a phone, for as long as the row or what it shows has the focus. */
@Stable
internal class PhoneLink(private val casting: Casting, private val scope: CoroutineScope) {
    /** Null until a code is asked for. */
    var step by mutableStateOf<LinkStep?>(null)
        private set

    /** Whether the code is still on its way. */
    val asking: Boolean get() = step.let { it is LinkStep.Enter && it.code == null }

    private var link: Job? = null

    fun ask() {
        if (asking) return
        link?.cancel()
        val first = LinkStep.Enter(another = casting.linked.value, code = null)
        step = first
        link = scope.launch {
            casting.link()
                .catch {
                    // Its kind only: the text of what the service answers can have the code in it.
                    Log.w("CathodeSettings", "There is no code to link a phone with: ${it.javaClass.simpleName}")
                    step = LinkStep.NoCode
                }
                .collect {
                    step = when (it) {
                        is Linking.Code -> first.copy(code = it.text)
                        Linking.Linked -> LinkStep.Linked
                    }
                }
        }
    }

    fun end() {
        link?.cancel()
        step = null
    }

    /** Forgets every phone, once nobody waits for one any more. */
    fun unlink() {
        val before = link
        end()
        scope.launch {
            before?.join()
            casting.unlink()
        }
    }
}

/**
 * What linking a phone is for, and once a code is asked for each step of it. What comes takes the focus, if that is still
 * [here]: it may be in a question over the page. [onRow] gives it back to the row.
 */
@Composable
internal fun LinkPane(link: PhoneLink, linked: Boolean, here: () -> Boolean, onDone: () -> Unit, onRow: () -> Unit) {
    val step = link.step
    val underCode = remember { FocusRequester() }
    val underWords = remember { FocusRequester() }
    if (step is LinkStep.Enter) Undisturbed() // It is read, and typed on the phone.
    LaunchedEffect(step) {
        when {
            step == null || link.asking || !here() -> Unit
            step is LinkStep.Enter -> underCode.requestFocus()
            else -> underWords.requestFocus()
        }
    }
    Fading(linked.takeIf { step == null }) {
        Lines(stringResource(if (it) R.string.settings_linked_body else R.string.settings_link_body))
    }
    Fading(step as? LinkStep.Enter, ahead = AHEAD) { enter ->
        Column(verticalArrangement = Arrangement.spacedBy(Space.step8)) {
            Title(stringResource(R.string.settings_link_title))
            Column(verticalArrangement = Arrangement.spacedBy(Space.step4)) {
                Step(1, stringResource(R.string.settings_link_open))
                Step(2, stringResource(R.string.settings_link_choose))
                Step(3, stringResource(R.string.settings_link_enter))
            }
            // As tall without the code as with it.
            Box(Modifier.padding(start = Space.step16).height(Type.displaySmallEmphasized.line), Alignment.CenterStart) {
                Fading(link.asking) { LoadingShape() }
                Fading(enter.code) { ExactText(it, Type.displaySmallEmphasized, SysColor.onSurface) }
            }
            Fading(enter.code != null) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.step8)) {
                    WaitingLine(stringResource(R.string.settings_link_waiting))
                    Answers(
                        underCode, open = { link.step is LinkStep.Enter },
                        *listOfNotNull(
                            Choice(stringResource(R.string.settings_link_done), onDone),
                            Choice(stringResource(R.string.settings_link_unlink)) {
                                onRow()
                                link.unlink()
                            }.takeIf { enter.another },
                        ).toTypedArray(),
                    )
                }
            }
        }
    }
    Fading(step.takeIf { it == LinkStep.NoCode || it == LinkStep.Linked }) { end ->
        val came = end == LinkStep.Linked
        Column(verticalArrangement = Arrangement.spacedBy(Space.step8)) {
            Lines(
                stringResource(if (came) R.string.settings_link_came_body else R.string.settings_no_code_body),
                title = stringResource(if (came) R.string.settings_link_came else R.string.settings_no_code),
            )
            Answers(
                underWords, open = { link.step == end },
                if (came) {
                    Choice(stringResource(R.string.settings_link_done), onDone)
                } else {
                    Choice(stringResource(R.string.settings_no_code_again)) {
                        onRow() // First, since to come to the row ends what went before.
                        link.ask()
                    }
                },
            )
        }
    }
}

/** What is made before a code is asked for: all but what turns while it waits. */
private val AHEAD = LinkStep.Enter(another = false, code = null)
