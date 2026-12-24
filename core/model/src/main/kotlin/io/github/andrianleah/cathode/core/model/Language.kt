package io.github.andrianleah.cathode.core.model

import java.util.Locale

/**
 * What Cathode can speak, in the order it is shown; [Device] is whatever the TV does. [tag] is what is kept, and what the
 * service is asked in; [ownName] is a language's name in itself, and is never translated.
 */
enum class Language(val tag: String?, val ownName: String?) {
    Device(null, null),
    English("en", "English"),
    Italian("it", "Italiano"),
    Spanish("es", "Español"),
    Portuguese("pt-BR", "Português (Brasil)"),
    French("fr", "Français"),
    German("de", "Deutsch"),
    Dutch("nl", "Nederlands"),
    Polish("pl", "Polski"),
    Turkish("tr", "Türkçe"),
    Russian("ru", "Русский"),
    Ukrainian("uk", "Українська"),
    Japanese("ja", "日本語"),
    Korean("ko", "한국어"),
    ChineseSimplified("zh-CN", "简体中文"),
    ChineseTraditional("zh-TW", "繁體中文"),
}

/** The one Cathode speaks for this choice on a TV in [device]; never [Language.Device]. */
fun Language.on(device: Locale): Language = if (this == Language.Device) device.language() ?: Language.English else this

/** What texts and numbers follow: the TV's own [device] when it is in that language, for it knows how they are written there. */
fun Language.locale(device: Locale): Locale {
    val spoken = on(device)
    return if (device.language() == spoken) device else Locale.forLanguageTag(checkNotNull(spoken.tag))
}

/** Which of ours this is, wherever it is spoken; Chinese is two, told apart by the script or else by the place. */
private fun Locale.language(): Language? = when {
    language != "zh" -> Language.entries.find { it.tag?.substringBefore('-') == language }
    if (script.isEmpty()) country in TRADITIONAL else script == "Hant" -> Language.ChineseTraditional
    else -> Language.ChineseSimplified
}

private val TRADITIONAL = setOf("TW", "HK", "MO")
