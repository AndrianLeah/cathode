import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleRulesTest {
    private fun check(module: String, vararg on: String) = forbiddenDependencies(module, on.toSet())

    @Test
    fun `modules depend only downwards, and only the app sees the engine`() {
        assertEquals(emptyList<String>(), check(":app", ":core:engine", ":feature:home", ":core:feed"))
        assertEquals(emptyList<String>(), check(":feature:home", ":core:feed", ":core:model"))
        assertEquals(listOf(":feature:live"), check(":feature:home", ":feature:live"))
        assertEquals(listOf(":core:engine"), check(":feature:home", ":core:engine"))
        assertEquals(listOf(":core:engine"), check(":core:feed", ":core:engine", ":core:model"))
        assertEquals(listOf(":app"), check(":core:model", ":app"))
    }

    @Test
    fun `a core module never depends on a feature`() {
        assertEquals(listOf(":feature:home"), check(":core:feed", ":feature:home"))
    }

    @Test
    fun `a module may name itself, as its own tests do`() {
        assertEquals(emptyList<String>(), check(":feature:home", ":feature:home"))
    }
}
