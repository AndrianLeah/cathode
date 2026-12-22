import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** A `:feature:*` module: an Android library with Compose and Hilt, on top of the core modules every page uses. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("cathode.android.library")
        pluginManager.apply("cathode.android.compose")
        pluginManager.apply("cathode.hilt")
        dependencies {
            listOf(":core:model", ":core:designsystem", ":core:navigation", ":core:feed").forEach { module ->
                add("implementation", project(module))
            }
            add("implementation", libs.findLibrary("hilt-lifecycle-viewmodel-compose").get())
            add("implementation", libs.findLibrary("lifecycle-viewmodel-compose").get())
            add("implementation", libs.findLibrary("lifecycle-runtime-compose").get())
            add("testImplementation", project(":core:testing"))
        }
    }
}
