package io.github.andrianleah.cathode

import android.os.LocaleList
import io.github.andrianleah.cathode.core.model.Settings
import io.github.andrianleah.cathode.core.model.locale
import io.github.andrianleah.cathode.core.model.on
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * What Cathode speaks: what is set, on a TV that is itself in [device]. It is known, and the process's own, from the
 * moment this is made. When it changes the service is first [tell]ed, and only then does anybody see it: whoever asks
 * for a page again gets it in the new one.
 */
class AppLanguage(
    private val settings: Settings,
    private var device: Locale,
    scope: CoroutineScope,
    private val tell: (tag: String) -> Unit,
) {
    private val spoken = MutableStateFlow(settings.language.value.locale(device))
    val locale: StateFlow<Locale> = spoken.asStateFlow()

    /** As the service is asked in it. */
    val tag: String get() = checkNotNull(settings.language.value.on(device).tag)

    init {
        LocaleList.setDefault(LocaleList(spoken.value))
        scope.launch { settings.language.collect { settle() } }
    }

    /** The TV is in [device] now, perhaps in another country; Android has made that the process's own again. */
    @Synchronized
    fun deviceIs(device: Locale) {
        this.device = device
        speak()
    }

    /** Follows what is set now, for whoever cannot wait until this has heard of it. */
    @Synchronized
    fun settle() {
        if (settings.language.value.locale(device) != spoken.value) speak()
    }

    private fun speak() {
        val next = settings.language.value.locale(device)
        tell(tag)
        LocaleList.setDefault(LocaleList(next))
        spoken.value = next
    }
}
