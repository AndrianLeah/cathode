import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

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
            // The engine and its libraries speak eighty languages: these are Cathode's, with the ways a TV may ask for them.
            androidResources.localeFilters += LANGUAGES
        }
        configureKotlin()
        enforceModuleRules()
        // The application packages the engine through :core:engine, so its classpath needs upstream's rules too.
        applyEngineRules()
        // The engine and its libraries were compiled against older versions than some it gets: check every call.
        registerLinkageChecks()
        addTestLibraries()
    }

    private companion object {
        val LANGUAGES = listOf(
            "en", "it", "es", "pt", "pt-rBR", "fr", "de", "nl", "pl", "tr", "ru", "uk", "ja", "ko",
            "zh", "zh-rCN", "zh-rTW", "zh-rHK", "b+zh+Hans", "b+zh+Hant",
        )
    }
}
