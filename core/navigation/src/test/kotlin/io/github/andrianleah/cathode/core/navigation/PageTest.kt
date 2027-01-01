package io.github.andrianleah.cathode.core.navigation

import androidx.activity.FullyDrawnReporter
import androidx.activity.FullyDrawnReporterOwner
import androidx.activity.compose.LocalFullyDrawnReporterOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PageTest {
    @get:Rule val tv = TvRule()

    /** What hears that a page shows, as the app's screen does. */
    private val drawn = object : FullyDrawnReporterOwner {
        override val fullyDrawnReporter = FullyDrawnReporter({ it.run() }) {}
    }

    /** The opening over the first page waits for this, and Android to know that Cathode has started. */
    @Test
    fun `a page that loads nothing says that it shows as soon as it is there`() {
        tv.show {
            CompositionLocalProvider(LocalFullyDrawnReporterOwner provides drawn) {
                NavHost(rememberNavController(), startDestination = HomeRoute) {
                    page<HomeRoute> { Box(Modifier.fillMaxSize()) }
                }
            }
        }
        tv.compose.waitForIdle()
        assertTrue(drawn.fullyDrawnReporter.isFullyDrawnReported)
    }
}
