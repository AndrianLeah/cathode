package io.github.andrianleah.cathode.di

import android.content.Context
import androidx.core.content.edit
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.AccountSamples.livingRoom
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals

/** What each account has set, in the app's own storage. */
@RunWith(RobolectricTestRunner::class)
class KeptSettingsTest {
    private val app = RuntimeEnvironment.getApplication()
    private var settings = KeptSettings(app)

    /** As after the app has stopped: nobody has said yet who is signed in. */
    private fun startAgain() {
        settings = KeptSettings(app)
    }

    private fun assertSet(language: Language, compactCards: Boolean, vararg skipped: SegmentKind) =
        assertEquals(
            Triple(language, compactCards, skipped.toSet()),
            Triple(settings.language.value, settings.compactCards.value, settings.skipped.value),
        )

    @Test
    fun `at first it is the TV's language, large cards, and nothing skipped`() = assertSet(Language.Device, false)

    @Test
    fun `what is set is there at once, and at the next start`() {
        settings.setLanguage(Language.Korean)
        settings.setCompactCards(true)
        settings.setSkipped(SegmentKind.Sponsor, true)
        settings.setSkipped(SegmentKind.NotMusic, true)
        settings.setSkipped(SegmentKind.Intro, true)
        settings.setSkipped(SegmentKind.Intro, false)

        assertSet(Language.Korean, true, SegmentKind.Sponsor, SegmentKind.NotMusic)
        startAgain()
        assertSet(Language.Korean, true, SegmentKind.Sponsor, SegmentKind.NotMusic)
    }

    @Test
    fun `an account that has set nothing starts from what is in use, and then goes its own way`() {
        settings.setLanguage(Language.Italian)
        settings.setSkipped(SegmentKind.Sponsor, true)

        settings.of(maya)
        assertSet(Language.Italian, false, SegmentKind.Sponsor)

        settings.setLanguage(Language.German)
        settings.setCompactCards(true)
        settings.of(null)
        assertSet(Language.Italian, false, SegmentKind.Sponsor)

        settings.setSkipped(SegmentKind.Sponsor, false)
        settings.of(maya)
        assertSet(Language.German, true, SegmentKind.Sponsor)
    }

    @Test
    fun `an account that comes back finds what it had, also when that is how all begins`() {
        settings.of(maya)
        settings.of(livingRoom)
        settings.setCompactCards(true)

        settings.of(maya)

        assertSet(Language.Device, false)
    }

    @Test
    fun `it starts as whoever was there last, before anyone says who is`() {
        settings.of(maya)
        settings.setLanguage(Language.Russian)

        startAgain()
        assertSet(Language.Russian, false)

        settings.of(null)
        startAgain()
        assertSet(Language.Device, false)
    }

    @Test
    fun `Compact cards stay on for who turned them on when they were Home's alone`() {
        app.getSharedPreferences("settings", Context.MODE_PRIVATE).edit { putBoolean("nobody compact home", true) }

        startAgain()

        assertSet(Language.Device, true)
    }

    @Test
    fun `what nobody knows any more is as if it were not there`() {
        settings.setLanguage(Language.Dutch)
        settings.setSkipped(SegmentKind.Outro, true)
        val kept = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
        kept.edit {
            for ((key, value) in kept.all) when (value) {
                "nl" -> putString(key, "tlh")
                is Set<*> -> putStringSet(key, setOf("Outro", "Trailer"))
            }
        }

        startAgain()

        assertSet(Language.Device, false, SegmentKind.Outro)
    }

    @Test
    fun `what a script tries out is there for whoever is signed in, and nothing of it is kept`() {
        settings.of(maya)
        settings.setLanguage(Language.Italian)

        settings.tryOut(Language.English, compactCards = true)
        assertSet(Language.English, true)
        settings.of(maya)
        settings.of(livingRoom)
        settings.setLanguage(Language.German)
        settings.setSkipped(SegmentKind.Recap, true)
        assertSet(Language.German, true, SegmentKind.Recap)

        startAgain()
        assertSet(Language.Italian, false)
        settings.of(livingRoom)
        assertSet(Language.Italian, false)
    }
}
