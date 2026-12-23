package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.robolectric.RuntimeEnvironment

/** Lays text out as on the TV, where nothing is composed. */
internal fun measurer(density: Density) = TextMeasurer(
    createFontFamilyResolver(RuntimeEnvironment.getApplication()), LocaleList("en"), density, LayoutDirection.Ltr, cacheSize = 0,
)
