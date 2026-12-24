package io.github.andrianleah.cathode.core.engine

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.googlecommon.common.locale.LocaleManager
import com.liskovsoft.sharedutils.locale.LocaleUpdater
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import okhttp3.Request
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Locale
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** In which language, and for which country, the engine really asks the service: on an Italian TV in Italy. */
@RunWith(RobolectricTestRunner::class)
class EngineLanguageTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val wire = EngineWire()
    private val door = EngineSearchDoor()

    @Before
    fun `an Italian TV`() {
        RuntimeEnvironment.setQualifiers("it-rIT")
        GlobalPreferences.instance(app)
        wire.account()["Authorization"] = "Bearer made-up"
    }

    /** The engine keeps its language for as long as the tests run. */
    @After
    fun `as if nobody had said`() {
        wire.account().clear()
        LocaleUpdater(app).run { setPreferredLanguage(null); setPreferredCountry(null) }
        LocaleUpdater.clearCache()
        LocaleManager.unhold()
        PlayerData.instance(app).lastAudioLanguages.clear()
    }

    private fun Request.text() = Buffer().also { body!!.writeTo(it) }.readUtf8()

    private fun search(): Request {
        wire.sent.clear()
        door.results("cab", asYou = true)
        return wire.sent.single { "search" in it.url.toString() }
    }

    private fun assertAsks(language: String, region: String) = search().text().let {
        assertContains(it, "\"acceptLanguage\":\"$language\"")
        assertContains(it, "\"acceptRegion\":\"$region\"")
    }

    @Test
    fun `the service is asked in Cathode's language, for the TV's country`() {
        for (tag in listOf("zh-CN", "pt-BR", "zh-TW", "en")) {
            EngineLanguage.set(app, tag)

            assertAsks(tag, "IT")
            assertEquals(Locale.forLanguageTag(tag), EngineLanguage.locale)
        }
    }

    @Test
    fun `suggestions are the country's`() {
        EngineLanguage.set(app, "ja")
        wire.sent.clear()

        door.suggestions("cab")

        assertContains(wire.sent.single().url.toString(), "gl=IT")
    }

    @Test
    fun `another language signs nobody out, and asks nothing`() {
        search()
        wire.sent.clear()

        EngineLanguage.set(app, "de")

        assertEquals(emptyList<Request>(), wire.sent)
        assertEquals("Bearer made-up", search().header("Authorization"))
    }

    @Test
    fun `it stays when the engine has begun anew after an error`() {
        for (tag in listOf("de", "pt-BR", "zh-CN", "zh-TW")) {
            EngineLanguage.set(app, tag)
            YouTubeServiceManager.instance().invalidateCache()

            EngineLanguage.keep(app)

            assertAsks(tag, "IT")
        }
    }

    @Test
    fun `until then the language is the right one at least`() {
        for ((tag, language) in listOf("de" to "de", "pt-BR" to "pt", "zh-TW" to "zh")) {
            EngineLanguage.set(app, tag)

            YouTubeServiceManager.instance().invalidateCache()

            assertContains(search().text(), "\"acceptLanguage\":\"$language-")
        }
    }

    @Test
    fun `a dubbed video is heard in Cathode's language, whatever the TV's`() {
        val kept = PlayerData.instance(app)
        for ((tag, language) in listOf("en" to "en", "pt-BR" to "pt", "zh-TW" to "zh")) {
            EngineLanguage.set(app, tag)

            assertEquals(language, kept.audioLanguage)
        }
        // As for another account, of which the engine keeps this apart.
        kept.onProfileChanged()

        EngineLanguage.keep(app)

        assertEquals("zh", kept.audioLanguage)
    }

    @Test
    fun `once a track was chosen by hand, the language leaves it alone`() {
        val kept = PlayerData.instance(app)
        for (chosen in listOf("ja", "")) { // The second: every video in its own language.
            EngineLanguage.set(app, "en")
            kept.audioLanguage = chosen

            EngineLanguage.set(app, "de")

            assertEquals(chosen, kept.audioLanguage)
            kept.lastAudioLanguages.clear()
        }
    }

    @Test
    fun `the TV moves to another country`() {
        EngineLanguage.set(app, "en")
        RuntimeEnvironment.setQualifiers("fr-rFR")

        EngineLanguage.set(app, "en")

        assertAsks("en", "FR")
    }
}
