package io.github.andrianleah.cathode.core.designsystem.theme

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import java.util.Locale

/**
 * Shows [content] in the language of [locale], whatever the TV's. Another one changes the texts where they are, and
 * nothing else: the context stays the activity's, for with another one all would be made again, and every picture asked
 * for anew.
 */
@Composable
fun WithLanguage(locale: Locale, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val device = LocalConfiguration.current
    val configuration = remember(device, locale) { Configuration(device).apply { setLocale(locale) } }
    val resources = remember(context, configuration) { context.createConfigurationContext(configuration).resources }
    CompositionLocalProvider(LocalConfiguration provides configuration, LocalResources provides resources, content = content)
}
