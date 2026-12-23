package io.github.andrianleah.cathode.core.engine

import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.Format
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.ExoFormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track.SubtitleTrack
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Tracks
import io.github.andrianleah.cathode.core.model.on
import java.text.Collator
import java.util.Locale

// Heights

/** The height a picture is known by: 1080 for a very wide one of 1920 × 800, and for an upright one of 1080 × 1920. */
private val FormatItem.standardHeight: Int?
    get() {
        val format = track?.format ?: return null
        val height = TrackSelectorUtil.getRealHeight(if (isUpright) format.onItsSide() else format)
        return height.takeIf { it > 0 }
    }

private val FormatItem.isUpright: Boolean get() = height > width

/** The engine measures an upright picture by its longer side. */
private fun Format.onItsSide(): Format =
    Format.createVideoSampleFormat(null, null, null, -1, -1, height, width, frameRate, null, null)

/**
 * What a video can play in. [default] is the engine's format for this device, the best it plays: Auto. [held] is the one
 * the engine keeps for every video, the default or what was chosen.
 */
internal fun quality(formats: List<FormatItem>?, held: FormatItem?, default: FormatItem): Quality {
    val all = formats.orEmpty().mapNotNull { it.standardHeight }.distinct().sortedDescending()
    val limit = default.standardHeight ?: Int.MAX_VALUE
    val auto = all.firstOrNull { it <= limit } ?: all.lastOrNull() ?: return Quality()
    val heights = all.filter { it < auto }
    val asked = held.takeIf { it != default }?.standardHeight
    val chosen = if (asked == null || asked >= auto) null else heights.firstOrNull { it <= asked } ?: heights.lastOrNull()
    return Quality(auto, heights, chosen)
}

/** The kind of format to ask the engine for, in every video: as the device's default, but of that height. */
internal fun heightPreset(height: Int, like: FormatItem): FormatItem {
    val width = height * 16 / 9
    return ExoFormatItem.fromVideoSpec("$width,$height,${like.frameRate},${like.track.format.codecs}", false)
}

/** The best format of an upright video at that height, which the engine would not find by itself; null in the others. */
internal fun List<FormatItem>.uprightAt(height: Int): FormatItem? =
    filter { it.isUpright && it.standardHeight == height }.maxByOrNull { it.frameRate }

// Languages to hear

/** A spoken language as the service writes it: "en-US (original)", with a hyphen of its own. */
private class Spoken(val id: String) {
    private val kind = id.substringAfter(" (", "").removeSuffix(")")
    val locale: Locale = Locale.forLanguageTag(id.substringBefore(" (").replace('\u2010', '-'))
    val isOriginal = kind == "original"
    val isAutomatic = kind == "dubbed-auto"

    /** What it is when it is not the video's speech in a language: a description, a commentary. */
    private val other = kind.takeUnless { it.isEmpty() || isOriginal || it.startsWith("dubbed") }

    fun name(language: String) = if (other == null) language else "$language ($other)"
}

internal val String.isOriginalLanguage: Boolean get() = Spoken(this).isOriginal

/** The language alone, "en", as the engine keeps the one to prefer. */
internal val String.languageCode: String get() = Spoken(this).locale.language

/** The languages to hear, the video's own first, named in the app's language, [locale]. */
internal fun audioTracks(formats: List<FormatItem>?, playing: FormatItem?, locale: Locale): Tracks {
    val spoken = formats.orEmpty().mapNotNull { it.language }.distinct().map(::Spoken)
    val names = spoken.associateWith { it.name(it.locale.getDisplayLanguage(locale).titled(locale).ifEmpty { it.id }) }
    val tracks = spoken.map { one ->
        val shared = spoken.any { it !== one && names[it] == names[one] && it.locale.country != one.locale.country }
        val name = if (shared) one.name(one.locale.getDisplayName(locale).titled(locale)) else names.getValue(one)
        Track(one.id, name, one.isAutomatic)
    }
    val byName = compareBy(Collator.getInstance(locale), Track::name)
    val all = tracks.sortedWith(compareByDescending<Track> { it.id.isOriginalLanguage }.then(byName))
    return Tracks(all, all.firstOrNull { it.id == playing?.language })
}

private fun String.titled(locale: Locale) = replaceFirstChar { it.titlecase(locale) }

/** The format of a language like the one that [playing]s, else the best: the first asks for no new decoder. */
internal fun List<FormatItem>.inLanguage(language: String, playing: FormatItem?): FormatItem? =
    filter { it.language == language }.maxWithOrNull(
        compareBy(
            { it.formatId == playing?.formatId && it.track.format.isDrc == playing?.track?.format?.isDrc },
            { !it.track.format.isDrc },
            { it.track.format.bitrate },
        ),
    )

// Languages to read

/** A word, for ExoPlayer writes every language in small letters. */
private val WORD = Regex("\\p{L}[\\p{L}'’]*")

/** What the service puts in brackets after an automatic one's language. */
private val BRACKETS = Regex(" ?[(（]([^()（）]*)[)）]\\*?$")
private const val OWN_AUTOMATIC = C.ROLE_FLAG_ALTERNATE or C.ROLE_FLAG_DUB

/**
 * The languages to read: the written ones as the service names them, each with the automatic one of its language after it. Of
 * the hundred the service translates into, only the app's own, [own] in the service's words, when the video has no
 * other in it, and the one [showing].
 */
internal fun captionTracks(
    formats: List<FormatItem>?,
    showing: String?,
    locale: Locale,
    own: String = locale.getDisplayLanguage(locale),
): Tracks {
    val named = formats.orEmpty().filter { it.language != null }
    val (automatic, written) = named.partition { SubtitleTrack.isAuto(it.language) }
    val (spoken, translated) = automatic.partition { it.track.format.roleFlags and OWN_AUTOMATIC != 0 }
    val all = written.map { Track(it.language, it.language.named(locale)) }.toMutableList()
    spoken.forEach {
        val track = Track(it.language, it.language.replace(BRACKETS, "").named(locale), automatic = true)
        val sameLanguage = all.indexOfLast { other -> other.name == track.name }
        if (sameLanguage < 0) all += track else all.add(sameLanguage + 1, track)
    }
    translated.map { Track(it.language, it.language.named(locale), automatic = true) }
        .filter { track -> track.id == showing || track.name.isIn(own, locale) && all.none { it.name.isIn(own, locale) } }
        .forEach(all::add)
    val tracks = all.distinctBy { it.name to it.automatic }
    return Tracks(tracks, tracks.firstOrNull { it.id == showing })
}

/** Without the star of an automatic one. */
private fun String.named(locale: Locale) = removeSuffix("*").replace(WORD) { it.value.titled(locale) }

/** "Portuguese (Brazil)" is in Portuguese; Chinese is one's own only when it is written as in [locale]. */
private fun String.isIn(language: String, locale: Locale): Boolean {
    if (!replace(BRACKETS, "").equals(language, ignoreCase = true)) return false
    if (locale.language != "zh") return true
    val script = BRACKETS.find(this)?.groupValues?.get(1).orEmpty()
    return if (Language.Device.on(locale) == Language.ChineseTraditional) '繁' in script else script.any { it in "简簡" }
}
