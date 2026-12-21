import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineRulesTest {
    private val text = "# rules\n" +
        "exclude androidx.fragment:fragment\n" +
        "exclude androidx.leanback:leanback\n" +
        "\n" +
        "force com.squareup.okhttp3:okhttp:3.12.13\n" +
        "force org.jetbrains.kotlin:kotlin-stdlib:1.8.10\n"

    @Test
    fun `parse reads forces and exclusions`() {
        val rules = EngineRules.parse(text)

        assertEquals(2, rules.pins.size)
        assertEquals(2, rules.exclusions.size)
        assertTrue(Pin("com.squareup.okhttp3", "okhttp", "3.12.13") in rules.pins)
        assertTrue(Exclusion("androidx.fragment", "fragment") in rules.exclusions)
    }

    @Test
    fun `pinsToForce skips the groups Cathode owns`() {
        assertEquals(listOf(Pin("com.squareup.okhttp3", "okhttp", "3.12.13")), EngineRules.parse(text).pinsToForce())
    }

    @Test
    fun `pinsToForce skips a module that has a security floor, not the rest of its group`() {
        val rules = EngineRules.parse(text + "force com.squareup.okhttp3:logging-interceptor:3.12.13\n")

        assertEquals(
            listOf(Pin("com.squareup.okhttp3", "logging-interceptor", "3.12.13")),
            rules.pinsToForce(floored = setOf("com.squareup.okhttp3:okhttp")),
        )
    }

    @Test
    fun `parse reads a whole-group exclusion`() {
        assertEquals(listOf(Exclusion("com.52inc", null)), EngineRules.parse("exclude com.52inc:*").exclusions)
    }

    @Test
    fun `parse rejects an unknown rule`() {
        val error = assertThrows(IllegalArgumentException::class.java) { EngineRules.parse("pin a:b:1") }

        assertTrue(error.message.orEmpty().contains("pin a:b:1"))
    }
}
