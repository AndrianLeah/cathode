package io.github.andrianleah.cathode.core.model

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class LanguageTest {
    private fun on(device: String) = Language.Device.on(Locale.forLanguageTag(device))

    @Test
    fun `the TV's language is the one of ours that it speaks`() {
        assertEquals(Language.Italian, on("it-IT"))
        assertEquals(Language.German, on("de-CH"))
        assertEquals(Language.Ukrainian, on("uk-UA"))
        assertEquals(Language.Portuguese, on("pt-PT"))
    }

    @Test
    fun `Chinese is told by its script, or else by the place`() {
        for (traditional in listOf("zh-Hant-HK", "zh-TW", "zh-HK", "zh-MO", "zh-Hant-CN")) {
            assertEquals(Language.ChineseTraditional, on(traditional), traditional)
        }
        for (simplified in listOf("zh-Hans-SG", "zh-CN", "zh", "zh-Hans-HK")) {
            assertEquals(Language.ChineseSimplified, on(simplified), simplified)
        }
    }

    @Test
    fun `a TV in none of ours has English`() {
        for (other in listOf("sv-SE", "ar-EG", "und")) assertEquals(Language.English, on(other), other)
    }

    @Test
    fun `a chosen language is there on every TV`() {
        assertEquals(Language.German, Language.German.on(Locale.ITALY))
    }

    @Test
    fun `the TV's own way with numbers stays, as long as the language is the same`() {
        val swiss = Locale.forLanguageTag("it-CH")

        assertEquals(swiss, Language.Device.locale(swiss))
        assertEquals(swiss, Language.Italian.locale(swiss))
        assertEquals(Locale.forLanguageTag("it"), Language.Italian.locale(Locale.US))
        assertEquals(Locale.forLanguageTag("zh-TW"), Language.ChineseTraditional.locale(Locale.SIMPLIFIED_CHINESE))
        assertEquals(Locale.forLanguageTag("en"), Language.Device.locale(Locale.forLanguageTag("ar-EG")))
    }
}
