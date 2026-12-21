import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        extensions.configure<ApplicationExtension> {
            namespace = cathodeNamespace()
            compileSdk {
                version = release(CathodeBuild.COMPILE_SDK) { minorApiLevel = CathodeBuild.COMPILE_SDK_MINOR }
            }
            defaultConfig {
                minSdk = CathodeBuild.MIN_SDK
                targetSdk = CathodeBuild.TARGET_SDK
            }
        }
        configureKotlin()
        // The application packages the engine through :core:engine, so its classpath needs upstream's rules too.
        applyEngineRules()
        // The engine and its libraries were compiled against older versions than some it gets: check every call.
        registerLinkageChecks()
        dependencies {
            add("testImplementation", libs.findLibrary("junit").get())
        }
    }
}
