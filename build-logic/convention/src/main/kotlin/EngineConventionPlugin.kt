import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ComponentMetadataContext
import org.gradle.api.artifacts.ComponentMetadataRule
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
        val ENGINE_API_MODULES =
            listOf("common", "mediaserviceinterfaces", "serviceapi", "sharedutils", "exoplayer-library-core")
    }
}

internal data class Engine(val version: String, val rules: EngineRules)

/**
 * What Cathode leaves out of every configuration, beyond upstream's rules:
 * - `com.android.support` and `com.52inc`: slidableactivity, a phone gesture library, pulls 52Kit and the 2018 Support
 *   Library, which SmartTube converts with Jetifier; the TV player never loads them;
 * - Cronet's engine (`cronet-embedded`, `cronet-common`: native code, and namespaces AGP 9 refuses as duplicates), so
 *   the player's data source is kept off Cronet (DataSourceGuard in `:core:engine`). Its API classes (`cronet-api`)
 *   stay: the engine checks every connection error against `org.chromium.net.NetworkException`.
 */
private val CATHODE_EXCLUSIONS = listOf(
    Exclusion("com.android.support", null),
    Exclusion("com.52inc", null),
    Exclusion("org.chromium.net", "cronet-embedded"),
    Exclusion("org.chromium.net", "cronet-common"),
)

/**
 * The engine's AppCompat, both halves at one version. Coil asks for a newer `appcompat-resources`, which no longer has
 * the class (`graphics.drawable.DrawableWrapper`) that the engine's Material library and this AppCompat extend.
 */
private val CATHODE_PINS = listOf("appcompat", "appcompat-resources").map { Pin("androidx.appcompat", it, "1.2.0") }

/**
 * Groups whose modules only work together at one version: OkHttp's call each other's internals, so the engine's
 * logging, DNS-over-HTTPS and brotli modules follow its OkHttp floor up instead of breaking against it.
 */
private val SAME_VERSION_GROUPS = setOf("com.squareup.okhttp3")

/** Resolves every module of a [SAME_VERSION_GROUPS] group to one version, the highest any of them asks for. */
internal abstract class SameVersionGroupRule : ComponentMetadataRule {
    override fun execute(context: ComponentMetadataContext) = with(context.details) {
        if (id.group in SAME_VERSION_GROUPS) belongsTo("${id.group}:same-version:${id.version}", true)
    }
}

/**
 * Applies upstream's exclusions and forced versions (see [EngineRules]) and Cathode's own ones to every
 * configuration of this module, and requires the security floors (the catalog's `engine-floors` bundle). Any module
 * whose runtime classpath reaches the engine applies them: the bridge, and the application that packages it.
 */
internal fun Project.applyEngineRules(): Engine {
    val engine = readEngine()
    val floors = libs.findBundle("engine-floors").get().get()
    val pins = engine.rules.pinsToForce(floored = floors.map { it.module.toString() }.toSet()) + CATHODE_PINS
    dependencies.components.all(SameVersionGroupRule::class.java)
    configurations.configureEach {
        (engine.rules.exclusions + CATHODE_EXCLUSIONS).forEach { exclusion ->
            exclude(buildMap { put("group", exclusion.group); exclusion.module?.let { put("module", it) } })
        }
        pins.forEach { pin -> resolutionStrategy.force("${pin.group}:${pin.name}:${pin.version}") }
    }
    floors.forEach { floor ->
        dependencies.constraints.add("implementation", "${floor.module}:${floor.versionConstraint.requiredVersion}") {
            because("security floor: versions below it have a published advisory")
        }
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
