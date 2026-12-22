import org.gradle.api.Plugin
import org.gradle.api.Project

/** A plain Kotlin module, with no Android in it. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        configureKotlin()
        enforceModuleRules()
        addTestLibraries()
    }
}
