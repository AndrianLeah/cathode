package io.github.andrianleah.cathode

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Settings

/** All that Cathode shows, the pages as well as what stands over a video: in the [language] and with the cards that are set. */
@Composable
internal fun AsSet(language: AppLanguage, settings: Settings, content: @Composable () -> Unit) {
    val locale by language.locale.collectAsState()
    val compact by settings.compactCards.collectAsState()
    CathodeTheme {
        WithLanguage(locale) {
            CompositionLocalProvider(LocalCardSize provides if (compact) CardSize.Compact else CardSize.Default, content = content)
        }
    }
}
