package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import androidx.compose.ui.geometry.Size as Area

/** One of a few values: its label, on deep red when it is the [chosen] one. [language]: that of the label, if not the app's. */
@Composable
fun Option(label: String, chosen: Boolean, onChoose: () -> Unit, modifier: Modifier = Modifier, language: String? = null) {
    val remote = rememberRemote()
    OptionLook(label, chosen, remote, modifier.choice(remote, chosen, onChoose), language = language)
}

/** One of several that can all be on: the same, with a check after its label while it is [checked]. */
@Composable
private fun CheckOption(label: String, checked: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    val remote = rememberRemote()
    OptionLook(label, checked, remote, modifier.check(remote, checked, onToggle), checked)
}

@Composable
private fun OptionLook(
    label: String, chosen: Boolean, remote: Remote, modifier: Modifier, withCheck: Boolean = false, language: String? = null,
) {
    val color = remote.content(if (chosen) SysColor.onPrimaryContainer else SysColor.onSurface)
    Row(
        modifier = modifier
            .height(Size.buttonSmall)
            .container(
                remote,
                rest = if (chosen) SysColor.primaryContainer else null,
                corner = if (chosen) Corner.medium else Size.buttonSmall / 2,
                pressed = Corner.small,
            )
            .padding(horizontal = Space.step8),
        horizontalArrangement = Arrangement.spacedBy(Space.step3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val style = if (chosen || remote.focused) Type.titleMediumEmphasized else Type.titleMedium
        ExactText(
            text = label,
            style = if (language == null) style else style.copy(localeList = LocaleList(language)),
            color = color,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (withCheck) Icon(painterResource(R.drawable.symbol_check), contentDescription = null, Modifier.size(Size.iconButtonSmall), color)
    }
}

/** How much of a row of options fades where it goes on. */
private val ROW_FADE = 60.dp

/** A setting: its name, over its values side by side. Coming to it, the focus lands on the [chosen] one. */
@Composable
fun OptionRow(label: String, options: List<String>, chosen: Int, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) {
    var active by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val start = remember { FocusRequester() }
    val place = remember { BringIntoViewRequester() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { active = it.hasFocus }
            .focusProperties { onEnter = { start.requestFocus() } }
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(Space.step3),
    ) {
        ExactText(
            text = label,
            style = if (active) Type.titleMediumEmphasized else Type.titleMedium,
            color = if (active) SysColor.onSurface else SysColor.onSurfaceVariant,
        )
        ClearOf(ROW_FADE) {
            Row(
                Modifier.fading(scroll, Orientation.Horizontal, ROW_FADE).horizontalScroll(scroll).selectableGroup(),
                Arrangement.spacedBy(Space.step1),
            ) {
                options.forEachIndexed { index, option ->
                    val first = if (index == chosen.coerceIn(options.indices)) Modifier.focusRequester(start).bringIntoViewRequester(place) else Modifier
                    Option(option, index == chosen, { onChoose(index) }, first.widthIn(max = Size.pane - ROW_FADE * 2))
                }
            }
            LaunchedEffect(Unit) { place.bringIntoView() }
        }
    }
}

/** Values under each other: only those that show are there. Coming to it, the focus lands on the [chosen] one. */
@Composable
fun OptionColumn(options: List<String>, chosen: Int, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) =
    Options(options.size, chosen.coerceIn(0, options.lastIndex.coerceAtLeast(0)), modifier.selectableGroup()) { index, place ->
        Option(options[index], index == chosen, { onChoose(index) }, place)
    }

/** The same for values that can all be on: each of the [chosen] has a check. Coming to it, the focus lands on the first. */
@Composable
fun OptionColumn(options: List<String>, chosen: Set<Int>, onChoose: (Int) -> Unit, modifier: Modifier = Modifier) =
    Options(options.size, first = 0, modifier) { index, place ->
        CheckOption(options[index], index in chosen, { onChoose(index) }, place)
    }

/** So many options, where the focus lands on the [first]. */
@Composable
private fun Options(count: Int, first: Int, modifier: Modifier, option: @Composable (index: Int, place: Modifier) -> Unit) {
    val fade = with(LocalDensity.current) { Size.paneFade.roundToPx() }
    val list = rememberLazyListState(first, initialFirstVisibleItemScrollOffset = -fade)
    val start = remember { FocusRequester() }
    ClearOf(Size.paneFade) {
        LazyColumn(
            modifier = modifier
                .focusProperties { onEnter = { start.requestFocus() } }
                .focusGroup()
                .fading(list, Orientation.Vertical, Size.paneFade),
            state = list,
            verticalArrangement = Arrangement.spacedBy(Space.step2),
        ) {
            items(count) { index -> option(index, if (index == first) Modifier.focusRequester(start) else Modifier) }
        }
    }
}

/** What has the focus in [content]'s lists stands clear of their fades, at least [fade] from their ends. */
@Composable
private fun ClearOf(fade: Dp, content: @Composable () -> Unit) {
    val px = with(LocalDensity.current) { fade.toPx() }
    val spec = remember(px) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = when {
                offset < px -> offset - px
                offset + size > containerSize - px -> offset + size - (containerSize - px)
                else -> 0f
            }
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

/** A list that goes on past an end fades into the page's black there. */
private fun Modifier.fading(state: ScrollableState, orientation: Orientation, fade: Dp) = drawWithContent {
    drawContent()
    val horizontal = orientation == Orientation.Horizontal
    if (state.canScrollBackward) edge(horizontal, atStart = true, fade.toPx())
    if (state.canScrollForward) edge(horizontal, atStart = false, fade.toPx())
}

/** The same for what is moved by hand beside the video: [before] and [after] say how many px of it are past either end. */
fun Modifier.fadingAtEnds(before: () -> Float, after: () -> Float) = drawWithContent {
    drawContent()
    edge(horizontal = false, atStart = true, before().coerceIn(0f, Size.paneFade.toPx()))
    edge(horizontal = false, atStart = false, after().coerceIn(0f, Size.paneFade.toPx()))
}

/** Black over one end, gone after [length] px. */
private fun DrawScope.edge(horizontal: Boolean, atStart: Boolean, length: Float) {
    if (length <= 0f) return
    val end = if (horizontal) size.width else size.height
    val from = if (atStart) 0f else end
    val to = if (atStart) length else end - length
    val colors = listOf(SysColor.surface, SysColor.surface.copy(alpha = 0f))
    if (horizontal) {
        drawRect(Brush.horizontalGradient(colors, from, to), Offset(minOf(from, to), 0f), Area(length, size.height))
    } else {
        drawRect(Brush.verticalGradient(colors, from, to), Offset(0f, minOf(from, to)), Area(size.width, length))
    }
}
