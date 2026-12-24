package io.github.andrianleah.cathode.core.navigation

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull

/**
 * Whether something stands over the pages and the rail. While it does nothing [under] it can take the focus, whatever
 * asks for it, and so no key goes there; when it goes, what had the focus has it again.
 */
@Stable
class OverPages {
    /** Only for what is asked as a key or the focus comes: nothing is composed again for it. */
    var stands = false
        private set

    internal val pages = FocusRequester()
    private var had: Int? = null

    internal fun come(screen: RootForTest?) {
        stands = true
        had = screen?.find { it.hasFocus }?.id
    }

    internal fun go(screen: RootForTest?) {
        if (!stands) return
        stands = false
        // The first time a group on the way may have whoever comes begin elsewhere; from there it is only a step.
        for (time in 1..2) {
            val back = screen?.find { it.id == had } ?: break
            if (back.hasFocus || !back.askForFocus()) break
        }
        if (screen?.find { it.hasFocus }?.id != had) pages.requestFocus()
        had = null
    }
}

val LocalOverPages = staticCompositionLocalOf { OverPages() }

private val SemanticsNode.hasFocus get() = config.getOrNull(SemanticsProperties.Focused) == true

private fun SemanticsNode.askForFocus() = config.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke() == true

/**
 * The first node that is [wanted]. What Compose tells the services that read the screen is the only place where it says
 * which one has the focus, and lets it be given to that one again.
 */
private fun RootForTest.find(wanted: (SemanticsNode) -> Boolean): SemanticsNode? {
    fun SemanticsNode.find(): SemanticsNode? = if (wanted(this)) this else children.firstNotNullOfOrNull { it.find() }
    return semanticsOwner.unmergedRootSemanticsNode.find()
}

/** What [over] is over: all the pages, and the rail. */
fun Modifier.under(over: OverPages): Modifier = focusRequester(over.pages)
    .focusProperties { onEnter = { if (over.stands) cancelFocusChange() } }
    .focusGroup()

/**
 * Has [content] stand over the pages while it is [there]: it takes the focus itself as it comes. As it goes it still
 * stands until the focus is back, which Android would else give to the first thing it finds.
 */
@Composable
fun StandsOver(there: Boolean, content: @Composable () -> Unit) {
    val over = LocalOverPages.current
    val screen = LocalView.current as? RootForTest
    var stays by remember { mutableStateOf(false) }
    if (there || stays) {
        DisposableEffect(over) { // Before anything in it asks for the focus.
            over.come(screen)
            stays = true
            onDispose { over.go(screen) }
        }
        content()
    }
    LaunchedEffect(there) {
        if (!there && stays) {
            over.go(screen)
            stays = false
        }
    }
}
