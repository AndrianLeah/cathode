package io.github.andrianleah.cathode.core.navigation

import androidx.activity.compose.ReportDrawn
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/**
 * A page of a feature, at [Route]. It comes out of the black it stands on, and the one before is gone at once. For two
 * that fade into each other Android draws each apart first, as large as the screen, and on the Shield that alone holds up
 * the first frame for two others. It says that it shows as soon as it is there (`ReportDrawn`), for Android and for the
 * opening over the first page; one that has to load what it shows says when it has it, as a feed does, and is waited for.
 */
inline fun <reified Route : Any> NavGraphBuilder.page(noinline content: @Composable () -> Unit) = composable<Route>(
    enterTransition = { EnterTransition.None },
    exitTransition = { ExitTransition.None },
) { OutOfBlack(content) }

@PublishedApi
@Composable
internal fun OutOfBlack(content: @Composable () -> Unit) {
    val black = remember { Animatable(1f) }
    LaunchedEffect(black) { black.animateTo(0f, Springs.defaultEffects()) }
    ReportDrawn()
    Box(
        Modifier.fillMaxSize().drawWithContent {
            drawContent()
            if (black.value > 0f) drawRect(SysColor.background, alpha = black.value.coerceAtMost(1f))
        },
    ) { content() }
}
