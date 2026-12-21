/** A version upstream forces on every configuration (`resolutionStrategy.force`). */
data class Pin(val group: String, val name: String, val version: String) {
    /** `group:name`, as a security floor names the module it holds up. */
    val module get() = "$group:$name"
}

/** A module upstream excludes from every configuration; [module] null means the whole group. */
data class Exclusion(val group: String, val module: String?)

/**
 * The rules SmartTube's root build.gradle applies to every configuration and its published POMs do not carry, as
 * scripts/build-engine.sh writes them to `engine/repo/engine-rules.txt`: one per line, `force <group>:<name>:<version>`
 * or `exclude <group>:<module>` (`*` for a whole group); blank lines and `#` comments are skipped.
 */
data class EngineRules(val pins: List<Pin>, val exclusions: List<Exclusion>) {
    /**
     * The pins Cathode applies. Upstream holds some libraries down for its old Kotlin 1.8 toolchain (the stdlib,
     * coroutines, androidx core); in [cathodeOwned] groups Cathode's newer versions win. Upstream also holds some down
     * for Android versions Cathode does not run on; a module in [floored] (`group:name`) has a security floor in the
     * version catalog, and its pin would hold it below that floor.
     */
    fun pinsToForce(cathodeOwned: Set<String> = CATHODE_OWNED_GROUPS, floored: Set<String> = emptySet()): List<Pin> =
        pins.filter { it.group !in cathodeOwned && it.module !in floored }

    companion object {
        fun parse(text: String): EngineRules {
            val pins = mutableListOf<Pin>()
            val exclusions = mutableListOf<Exclusion>()
            text.lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
                val words = line.split(Regex("\\s+"))
                val parts = words.getOrNull(1)?.split(':').orEmpty()
                when {
                    words.size == 2 && words[0] == "force" && parts.size == 3 -> pins += Pin(parts[0], parts[1], parts[2])
                    words.size == 2 && words[0] == "exclude" && parts.size == 2 ->
                        exclusions += Exclusion(parts[0], parts[1].takeUnless { it == "*" })
                    else -> throw IllegalArgumentException("Unknown engine rule: $line")
                }
            }
            return EngineRules(pins, exclusions)
        }
    }
}

/** Groups whose versions Cathode chooses itself, so upstream's pins on them are not forced. */
val CATHODE_OWNED_GROUPS = setOf(
    "org.jetbrains.kotlin", "org.jetbrains.kotlinx", "androidx.core", "androidx.annotation", "androidx.multidex",
)
