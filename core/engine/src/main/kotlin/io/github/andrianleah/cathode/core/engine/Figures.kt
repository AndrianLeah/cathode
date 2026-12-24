package io.github.andrianleah.cathode.core.engine

import android.icu.text.CompactDecimalFormat
import android.icu.text.CompactDecimalFormat.CompactStyle
import android.icu.text.DateFormat
import android.icu.text.SimpleDateFormat
import io.github.andrianleah.cathode.core.model.Figure
import java.text.ParsePosition
import java.util.Locale

/** Digits, with a mark between some of them; a space only before three more, as it also ends a number. */
private const val NUMBER = """\p{Nd}+(?:[.,'’٫٬]\p{Nd}+|[ \u00A0\u202F]\p{Nd}{3}(?!\p{Nd}))*"""

/** Short words for thousands, millions and billions that the service writes in any language. */
private val EVERYWHERE = listOf("K", "M", "B")

/** The number in a sentence of the service, with the short word that goes with it: "2.3M" of "2.3M views". */
internal fun countIn(text: String, locale: Locale): Figure {
    val words = (shortWords(locale) + EVERYWHERE).distinct().sortedByDescending(String::length)
    val count = Regex("$NUMBER(?:[ \\u00A0\\u202F]?(?:${words.joinToString("|", transform = ::whole)}))?")
    return Figure(text, count.find(text)?.value)
}

/** "K" of "12 Kilometres" is no short word; where a script has no capitals, words are not kept apart either. */
private fun whole(word: String): String =
    Regex.escape(word) + if (word.last().run { isUpperCase() || isLowerCase() }) "(?!\\p{L})" else ""

/** What [locale] writes after a number in place of its zeros, from the thousands on: "Mln", "億". */
private fun shortWords(locale: Locale): List<String> {
    val short = CompactDecimalFormat.getInstance(locale, CompactStyle.SHORT)
    return generateSequence(1_000L) { it * 10 }.take(10)
        .map { zeros -> short.format(zeros).dropWhile { it.isDigit() || it.isWhitespace() || it in ".,'’٫٬\u00A0\u202F" }.trim() }
        .filter { word -> word.isNotEmpty() && word.none(Char::isDigit) }
        .toList()
}

/** The day in a sentence of the service, as [locale] writes one: "Aug 21, 2026" of "Published on Aug 21, 2026". */
internal fun dateIn(text: String, locale: Locale): Figure =
    dateIn(text, DateFormat.getDateInstance(DateFormat.MEDIUM, locale) as SimpleDateFormat)

/** The service writes a day as the newest Android does: an older one's [format] may have other spaces, and no dot after a month. */
internal fun dateIn(text: String, format: SimpleDateFormat): Figure {
    format.isLenient = false
    format.applyPattern(format.toPattern().withPlainSpaces())
    val dotted = (format.clone() as SimpleDateFormat).apply {
        dateFormatSymbols = dateFormatSymbols.apply { shortMonths = shortMonths.map { it.removeSuffix(".") + "." }.toTypedArray() }
    }
    val plain = text.withPlainSpaces()
    val date = text.indices.firstNotNullOfOrNull { start ->
        listOf(format, dotted).firstNotNullOfOrNull { format ->
            val end = ParsePosition(start)
            format.parse(plain, end)?.let { text.substring(start, end.index).trim() }
        }
    }
    return Figure(text, date)
}

private fun String.withPlainSpaces() = replace('\u00A0', ' ').replace('\u202F', ' ')
