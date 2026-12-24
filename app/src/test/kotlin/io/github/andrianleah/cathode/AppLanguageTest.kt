package io.github.andrianleah.cathode

import android.os.LocaleList
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.testing.FakeSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertEquals

/** On an Italian TV. */
@RunWith(RobolectricTestRunner::class)
class AppLanguageTest {
    private val before = LocaleList.getDefault()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val german = Locale.forLanguageTag("de")

    /** What the service was told, and what the app showed at that moment. */
    private val told = mutableListOf<Pair<String, Locale>>()

    @After
    fun `as it was`() {
        scope.cancel()
        LocaleList.setDefault(before)
    }

    private fun language(settings: FakeSettings, scope: CoroutineScope = this.scope): AppLanguage {
        lateinit var made: AppLanguage
        made = AppLanguage(settings, Locale.ITALY, scope) { told += it to made.locale.value }
        return made
    }

    private fun assertSpeaks(locale: Locale, language: AppLanguage) {
        assertEquals(locale, language.locale.value)
        assertEquals(locale, Locale.getDefault())
    }

    @Test
    fun `it is there from the first moment, for whoever makes the first request too`() {
        val language = language(FakeSettings(Language.German))

        assertSpeaks(german, language)
        assertEquals("de", language.tag)
        assertEquals(emptyList(), told)
    }

    @Test
    fun `the service is told before anything asks it again`() {
        val settings = FakeSettings()
        val language = language(settings)
        assertSpeaks(Locale.ITALY, language)

        settings.setLanguage(Language.German)
        assertSpeaks(german, language)
        settings.setLanguage(Language.Device)
        assertSpeaks(Locale.ITALY, language)

        assertEquals(listOf("de" to Locale.ITALY, "it" to german), told)
    }

    @Test
    fun `whoever cannot wait has it at once`() {
        val settings = FakeSettings()
        val language = language(settings, scope = CoroutineScope(Dispatchers.Unconfined).also { it.cancel() })
        settings.setLanguage(Language.German)
        assertSpeaks(Locale.ITALY, language)

        repeat(2) { language.settle() }

        assertSpeaks(german, language)
        assertEquals(listOf("de"), told.map { it.first })
    }

    @Test
    fun `what Android puts back when the TV changes is Cathode's again`() {
        val language = language(FakeSettings(Language.German))
        LocaleList.setDefault(LocaleList(Locale.ITALY)) // As Android does for a keyboard too.

        language.deviceIs(Locale.ITALY)

        assertSpeaks(german, language)
    }

    @Test
    fun `the TV's own language is followed where it goes, and a chosen one is not left`() {
        val settings = FakeSettings()
        val language = language(settings)

        language.deviceIs(Locale.FRANCE)
        assertSpeaks(Locale.FRANCE, language)

        settings.setLanguage(Language.German)
        language.deviceIs(Locale.ITALY)
        assertSpeaks(german, language)
        // Told each time: the country may be another.
        assertEquals(listOf("fr", "de", "de"), told.map { it.first })
    }
}
