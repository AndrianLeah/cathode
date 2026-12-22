import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        extensions.configure<LibraryExtension> {
            namespace = cathodeNamespace()
            compileSdk {
                version = release(CathodeBuild.COMPILE_SDK) { minorApiLevel = CathodeBuild.COMPILE_SDK_MINOR }
            }
            defaultConfig {
                minSdk = CathodeBuild.MIN_SDK
            }
        }
        configureKotlin()
        enforceModuleRules()
        addTestLibraries()
    }
}
