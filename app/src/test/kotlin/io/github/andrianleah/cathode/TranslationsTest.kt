package io.github.andrianleah.cathode

import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertEquals

/** Every language has every text of every module, with the same arguments and the plural forms its grammar needs. */
class TranslationsTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    private val folders = listOf(
        "values-it", "values-es", "values-pt", "values-fr", "values-de", "values-nl", "values-pl", "values-tr", "values-ru",
        "values-uk", "values-ja", "values-ko", "values-b+zh+Hans", "values-b+zh+Hant",
    )

    private val modules = (listOf("core", "feature").flatMap { File(root, it).listFiles().orEmpty().toList() } + File(root, "app"))
        .map { File(it, "src/main/res") }.filter { File(it, "values/strings.xml").exists() }

    /** Its texts by name, a plural's forms by `name#form`. */
    private fun texts(module: File, folder: String): Map<String, String> {
        val file = File(module, "$folder/strings.xml")
        if (!file.exists()) return emptyMap()
        val resources = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        return resources.children().flatMap { text ->
            val name = text.getAttribute("name")
            if (text.tagName == "string") listOf(name to text.textContent)
            else text.children().map { "$name#${it.getAttribute("quantity")}" to it.textContent }
        }.toMap()
    }

    private fun Element.children() = (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }

    private fun forms(folder: String): List<String> = when (folder) {
        "values-ru", "values-uk", "values-pl" -> listOf("one", "few", "many", "other")
        "values-ja", "values-ko", "values-b+zh+Hans", "values-b+zh+Hant" -> listOf("other")
        else -> listOf("one", "other")
    }

    private fun arguments(text: String) = Regex("""%(\d\$)?[sd]""").findAll(text).map { it.value }.sorted().toList()

    private fun fail(problems: List<String>) = assertEquals("", problems.joinToString("\n"))

    @Test
    fun `every language has every text, with its arguments`() {
        assertEquals(13, modules.size, "$modules")
        fail(modules.flatMap { module ->
            val english = texts(module, "values")
            folders.flatMap { folder ->
                val expected = english.keys.filter { "#" !in it } +
                    english.keys.filter { it.endsWith("#other") }.flatMap { key -> forms(folder).map { key.substringBefore("#") + "#$it" } }
                val there = texts(module, folder)
                val wrong = there.filter { (key, text) ->
                    val original = english[key] ?: english[key.substringBefore("#") + "#other"]
                    text.isBlank() || original != null && arguments(text) != arguments(original)
                }
                listOf("missing" to expected - there.keys, "not in English" to there.keys - expected.toSet(), "wrong" to wrong.keys)
                    .filter { it.second.isNotEmpty() }.map { (what, which) -> "${module.relativeTo(root)} $folder, $what: $which" }
            }
        })
    }

    /** What is off, and all of what, is said in another gender or number: of captions, channels, kinds of part. */
    private val notOne = setOf("Off", "All")

    @Test
    fun `what is one text in English is one in every language, whichever module has it`() {
        val names = modules.flatMap { module -> texts(module, "values").entries.map { (name, text) -> text to (module to name) } }
            .groupBy({ it.first }, { it.second }).filter { (english, where) -> where.size > 1 && english !in notOne }
        fail(folders.flatMap { folder ->
            val all = modules.associateWith { texts(it, folder) }
            names.mapNotNull { (english, where) ->
                where.map { (module, name) -> all.getValue(module)[name] }.distinct().takeIf { it.size > 1 }?.let { "$folder, \"$english\": $it" }
            }
        })
    }

    @Test
    fun `no text has three dots for an ellipsis, nor straight quotes`() = fail(
        modules.flatMap { module ->
            folders.flatMap { folder ->
                texts(module, folder).filter { (_, text) -> "..." in text || "\\\"" in text }.map { (name, text) -> "$folder $name: $text" }
            }
        },
    )

    private fun quotes(folder: String) = when (folder) {
        "values-es", "values-fr", "values-ru", "values-uk" -> "«»"
        "values-de" -> "„“"
        "values-pl" -> "„”"
        "values-ja", "values-b+zh+Hant" -> "「」"
        "values-ko" -> "‘’"
        else -> "“”"
    }

    @Test
    fun `a language quotes in one way`() = fail(
        (folders + "values").flatMap { folder ->
            val others = "“”„«»「」『』‘".filter { it !in quotes(folder) } // A ’ is an apostrophe too.
            modules.flatMap { texts(it, folder).entries }.filter { (_, text) -> text.any { it in others } }
                .map { (name, text) -> "$folder $name: $text" }
        },
    )

    @Test
    fun `in French a mark keeps to its word, and a semicolon by a narrow space`() {
        val loose = Regex("""(?<!\\u202F)[;!?]|(?<!\\u00A0)[:»]|«(?!\\u00A0)""")
        fail(modules.flatMap { texts(it, "values-fr").entries }.filter { (_, text) -> loose in text }.map { (name, text) -> "$name: $text" })
    }
}
