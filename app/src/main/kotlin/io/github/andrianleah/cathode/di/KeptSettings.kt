package io.github.andrianleah.cathode.di

import android.content.Context
import androidx.core.content.edit
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What each account has set, in the app's own storage, and what this TV has with nobody signed in. It starts as whoever was
 * there last, read at once, so that the first frame is already right; [of] says who is there now.
 */
internal class KeptSettings(context: Context) : Settings {
    private val kept = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Whose settings are in use. */
    private var owner = kept.getString(LAST, null) ?: NOBODY
    private var tryingOut = false

    private val languages = MutableStateFlow(readLanguage())
    private val compact = MutableStateFlow(readCompactCards())
    private val kinds = MutableStateFlow(readSkipped())
    override val language: StateFlow<Language> = languages.asStateFlow()
    override val compactCards: StateFlow<Boolean> = compact.asStateFlow()
    override val skipped: StateFlow<Set<SegmentKind>> = kinds.asStateFlow()

    /**
     * Brings the settings of [account] into use, or those of nobody; when this returns, every flow has them. An account
     * that has none yet starts from those in use, so that signing in changes nothing that was chosen before.
     */
    @Synchronized
    fun of(account: Account?) {
        val next = account?.id ?: NOBODY
        if (tryingOut || next == owner) return
        owner = next
        kept.edit { putString(LAST, next) }
        if (next != NOBODY && !kept.contains(key(LANGUAGE))) keep()
        languages.value = readLanguage()
        compact.value = readCompactCards()
        kinds.value = readSkipped()
    }

    override fun setLanguage(language: Language) = set { languages.value = language }

    override fun setCompactCards(on: Boolean) = set { compact.value = on }

    override fun setSkipped(kind: SegmentKind, on: Boolean) = set { kinds.value = if (on) kinds.value + kind else kinds.value - kind }

    /** For a script: these are in use until the app stops, whoever is signed in, and nothing that is set is kept. */
    @Synchronized
    fun tryOut(language: Language, compactCards: Boolean) {
        tryingOut = true
        languages.value = language
        compact.value = compactCards
        kinds.value = emptySet()
    }

    @Synchronized
    private fun set(change: () -> Unit) {
        change()
        if (!tryingOut) keep()
    }

    private fun keep() = kept.edit {
        putString(key(LANGUAGE), languages.value.tag.orEmpty())
        putBoolean(key(COMPACT_CARDS), compact.value)
        putStringSet(key(SKIPPED), kinds.value.mapTo(mutableSetOf()) { it.name })
    }

    private fun key(which: String) = "$owner $which"

    private fun readLanguage(): Language {
        val tag = kept.getString(key(LANGUAGE), null)
        return Language.entries.find { it.tag == tag } ?: Language.Device
    }

    private fun readCompactCards(): Boolean = kept.getBoolean(key(COMPACT_CARDS), false)

    private fun readSkipped(): Set<SegmentKind> {
        val names = kept.getStringSet(key(SKIPPED), null).orEmpty()
        return SegmentKind.entries.filterTo(mutableSetOf()) { it.name in names }
    }

    private companion object {
        const val LAST = "last"
        const val NOBODY = "nobody"
        const val LANGUAGE = "language"
        const val COMPACT_CARDS = "compact home" // Its first name: what was set then stays set.
        const val SKIPPED = "skipped"
    }
}
