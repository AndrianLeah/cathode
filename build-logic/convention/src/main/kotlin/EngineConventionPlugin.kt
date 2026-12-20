import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import java.util.Properties

/**
 * Compiles a module against SmartTube's engine, read from `engine/repo/` (scripts/build-engine.sh), with upstream's
 * rules applied. Only the bridge, `:core:engine`, applies it.
 */
class EngineConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val engine = applyEngineRules()
        dependencies {
            // common declares its engine modules runtime-only: the bridge names the ones it compiles against.
            ENGINE_API_MODULES.forEach { module -> add("implementation", "cathode.engine:$module:${engine.version}") }
            add("implementation", libs.findLibrary("rxjava2").get())
        }
    }

    private companion object {
        val ENGINE_API_MODULES = listOf("common", "mediaserviceinterfaces", "youtubeapi", "sharedutils", "exoplayer-library-core")
    }
}

internal data class Engine(val version: String, val rules: EngineRules)

/**
 * Groups Cathode leaves out of every configuration, beyond upstream's rules:
 * - `com.android.support` and `com.52inc`: slidableactivity, a phone gesture library, pulls 52Kit and the 2018 Support
 *   Library, which SmartTube converts with Jetifier; the TV player never loads them;
 * - `org.chromium.net`: Cronet's duplicate namespaces are refused by AGP 9, so it does not ship and the player's data
 *   source is kept off it (DataSourceGuard in `:core:engine`).
 */
private val CATHODE_EXCLUDED_GROUPS = listOf("com.android.support", "com.52inc", "org.chromium.net")

/**
 * Applies upstream's exclusions and forced versions (see [EngineRules]) and Cathode's own exclusions to every
 * configuration of this module. Any module whose runtime classpath reaches the engine applies them: the bridge, and
 * the application that packages it.
 */
internal fun Project.applyEngineRules(): Engine {
    val engine = readEngine()
    val pins = engine.rules.pinsToForce()
    configurations.configureEach {
        engine.rules.exclusions.forEach { exclusion ->
            exclude(buildMap { put("group", exclusion.group); exclusion.module?.let { put("module", it) } })
        }
        CATHODE_EXCLUDED_GROUPS.forEach { group -> exclude(mapOf("group" to group)) }
        pins.forEach { pin -> resolutionStrategy.force("${pin.group}:${pin.name}:${pin.version}") }
    }
    return engine
}

private fun Project.readEngine(): Engine {
    val repo = isolated.rootProject.projectDirectory.dir("engine/repo")
    val properties = providers.fileContents(repo.file("engine.properties")).asText.orNull
    val rules = providers.fileContents(repo.file("engine-rules.txt")).asText.orNull
    if (properties == null || rules == null) throw GradleException("Engine not built: run scripts/build-engine.sh")
    val version = Properties().apply { load(properties.reader()) }.getProperty("version")
        ?: throw GradleException("engine/repo/engine.properties has no version: run scripts/build-engine.sh")
    return Engine(version, EngineRules.parse(rules))
}
