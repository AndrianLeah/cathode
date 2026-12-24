package io.github.andrianleah.cathode.core.engine

import android.content.Context
import android.content.res.Resources
import com.liskovsoft.googlecommon.common.locale.LocaleManager
import com.liskovsoft.sharedutils.locale.LocaleUpdater
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import java.util.Locale

/** The language the service is asked in, Cathode's own; the country stays the TV's, whatever the language. */
object EngineLanguage {
    private class Asked(val tag: String, val region: String) {
        val locale: Locale = Locale.forLanguageTag(tag)
    }

    @Volatile private var asked: Asked? = null

    /** What the service's sentences are written in. */
    internal val locale: Locale get() = asked?.locale ?: Locale.getDefault()

    /** From the next request on, the service answers in [tag]. */
    fun set(context: Context, tag: String) {
        // Of the TV itself: an activity's resources are in Cathode's language.
        val region = Resources.getSystem().configuration.locales[0].country
        asked = Asked(tag, region)
        // What the engine reads again when it begins anew, "pt_BR" as it writes one. It takes the country from some of them.
        LocaleUpdater(context).run {
            setPreferredLanguage(tag.replace('-', '_'))
            setPreferredCountry(region)
        }
        LocaleUpdater.clearCache()
        keep(context)
        // The names of the captions are in the old one.
        YouTubeServiceManager.instance().invalidateFormatCache()
    }

    /**
     * After an error the engine makes its languages anew, and not quite as they were: "de-IT" of "de", Brazil for
     * Portuguese. For another account it reads its own settings anew. To be called at every open, as
     * [DataSourceGuard.enforce] is.
     */
    internal fun keep(context: Context) {
        val asked = asked ?: return
        LocaleManager.instance().run {
            language = asked.tag
            country = asked.region
        }
        hear(context, asked.locale.language)
    }

    /** Of a dubbed video the engine plays the track in the TV's [language]: Cathode's, until one is chosen by hand. */
    private fun hear(context: Context, language: String) {
        val kept = PlayerData.instance(context)
        if (kept.lastAudioLanguages.isNotEmpty() || kept.audioLanguage == language) return
        kept.audioLanguage = language
        // The engine lists there what was chosen, and this was not.
        kept.lastAudioLanguages.clear()
    }
}
