import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Hilt with KSP. Apply after the module's Android plugin. */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("com.google.dagger.hilt.android")
        dependencies {
            add("implementation", libs.findLibrary("hilt-android").get())
            add("ksp", libs.findLibrary("hilt-compiler").get())
            // Hilt reads Kotlin's metadata with the reader it ships, which is older than this compiler and refuses
            // what it writes; Kotlin's own version of the reader keeps the two in step.
            add("ksp", libs.findLibrary("kotlin-metadata-jvm").get())
        }
    }
}
