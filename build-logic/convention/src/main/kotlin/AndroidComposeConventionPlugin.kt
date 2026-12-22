import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Adds Compose to an Android application or library module, and what its tests need to draw on the computer: Robolectric
 * with the module's resources. Apply after the module's Android plugin.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        pluginManager.withPlugin("com.android.application") {
            extensions.configure<ApplicationExtension> {
                buildFeatures.compose = true
                testOptions.unitTests.isIncludeAndroidResources = true
            }
        }
        pluginManager.withPlugin("com.android.library") {
            extensions.configure<LibraryExtension> {
                buildFeatures.compose = true
                testOptions.unitTests.isIncludeAndroidResources = true
            }
        }
        dependencies {
            val bom = platform(libs.findLibrary("compose-bom").get())
            add("implementation", bom)
            add("implementation", libs.findLibrary("compose-ui").get())
            add("implementation", libs.findLibrary("compose-foundation").get())
            add("implementation", libs.findLibrary("compose-material3").get())
            add("testImplementation", bom)
            add("testImplementation", libs.findLibrary("compose-ui-test-junit4").get())
            add("testImplementation", libs.findLibrary("robolectric").get())
            // Named because Compose's test library asks for an older one, which refuses the newer Android versions.
            add("testImplementation", libs.findLibrary("androidx-test-core").get())
            // The empty activity Compose's tests draw in.
            add("debugImplementation", bom)
            add("debugImplementation", libs.findLibrary("compose-ui-test-manifest").get())
            // Named because the empty activity brings a far older one than the app runs.
            add("debugImplementation", libs.findLibrary("activity").get())
        }
    }
}
