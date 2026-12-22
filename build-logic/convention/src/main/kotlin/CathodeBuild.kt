import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/** Values every module shares: Xtra TV's. */
internal object CathodeBuild {
    const val COMPILE_SDK = 37
    /** Compose 1.13 needs 37.1 to compile against. */
    const val COMPILE_SDK_MINOR = 1
    const val TARGET_SDK = 37
    const val MIN_SDK = 26
    const val JVM = 21
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.configureKotlin() {
    extensions.configure<KotlinProjectExtension> {
        jvmToolchain(CathodeBuild.JVM)
    }
    // A warning fails the build, so a new Kotlin or library version is dealt with when it arrives, not left to pile up.
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions.allWarningsAsErrors.set(true)
    }
}

/** What every module's tests are written with. */
internal fun Project.addTestLibraries() = dependencies {
    add("testImplementation", libs.findLibrary("junit").get())
    add("testImplementation", libs.findLibrary("kotlin-test").get())
    add("testImplementation", libs.findLibrary("coroutines-test").get())
}

/** A list file's entries (engine-rules.txt, the linkage allow-list): its trimmed lines but blanks and `#` comments. */
internal fun String.listEntries() = lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }

/** Namespace from the module path: `:core:engine` → `io.github.andrianleah.cathode.core.engine`, `:app` → the root. */
internal fun Project.cathodeNamespace(): String =
    "io.github.andrianleah.cathode" + path.replace(':', '.').let { if (it == ".app") "" else it }
