import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

/**
 * The references that code on the classpath may make to what it lacks, each because that code can never run: one
 * [LinkageProblem.entry] a line, under a `#` comment that says why.
 */
private const val ALLOW_LIST = "gradle/linkage-allowed.txt"

/** AGP's artifact type for a dependency's classes as one jar: a library's jar, an AAR's classes, a module's. */
private const val CLASSES_JAR = "android-classes-jar"

/**
 * Registers `check<Variant>Linkage` for each of the application's variants: it fails when code on the variant's
 * runtime classpath names a class, method or field the resolved libraries lack (see [Linkage]). `scripts/check.sh`
 * runs the release one.
 */
internal fun Project.registerLinkageChecks() {
    val androidComponents = extensions.getByType<ApplicationAndroidComponentsExtension>()
    val allowList = isolated.rootProject.projectDirectory.file(ALLOW_LIST)
    androidComponents.onVariants { variant ->
        val classes = variant.runtimeConfiguration.incoming.artifactView {
            attributes { attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, CLASSES_JAR) }
        }.files
        tasks.register<LinkageCheckTask>("check${variant.name.replaceFirstChar(Char::uppercaseChar)}Linkage") {
            classpath.from(classes)
            platform.from(androidComponents.sdkComponents.bootClasspath)
            this.allowList.set(allowList)
            report.set(layout.buildDirectory.file("reports/linkage/${variant.name}.txt"))
        }
    }
}

/** Runs [Linkage] on [classpath], judges the result against [allowList], and keeps the verdict in [report]. */
@CacheableTask
abstract class LinkageCheckTask : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    /** android.jar: the framework, whose classes resolve but are not judged. */
    @get:Classpath
    abstract val platform: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val allowList: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val problems = Linkage.problems(classpath.files.toList(), platform.files.toList())
        val verdict = LinkageVerdict(problems, allowList.get().asFile.readText())
        val message = verdict.message(ALLOW_LIST)
        report.get().asFile.writeText(message)
        if (!verdict.passed) throw GradleException(message)
    }
}

/**
 * The check's verdict on [problems], given the allow-list's text ([ALLOW_LIST]). It fails on a problem the list does
 * not allow, and on an entry that matches no problem, so the list holds only what still happens.
 */
class LinkageVerdict(problems: List<LinkageProblem>, allowList: String) {
    private val allowed = allowList.listEntries().toSet()
    private val unexpected = problems.filter { it.entry !in allowed }
    private val stale = allowed - problems.map(LinkageProblem::entry).toSet()

    val passed get() = unexpected.isEmpty() && stale.isEmpty()

    /** What failed and what to do about it, naming the allow-list as [allowListName]; a PASS line when nothing did. */
    fun message(allowListName: String) = buildString {
        if (unexpected.isNotEmpty()) {
            appendLine(
                "Code on the classpath names classes, methods or fields that its resolved libraries lack: each is a " +
                    "NoClassDefFoundError, NoSuchMethodError or NoSuchFieldError when it runs.",
            )
            unexpected.groupBy(LinkageProblem::jar).forEach { (jar, inJar) ->
                appendLine("  $jar")
                inJar.forEach { appendLine("    ${it.entry}") }
            }
            appendLine(
                "Move the calling library to a version built against the one resolved, or keep the one it was built " +
                    "against; if that code can never run, add its line to $allowListName with the reason.",
            )
        }
        if (stale.isNotEmpty()) {
            appendLine("$allowListName allows what no longer happens; remove:")
            stale.forEach { appendLine("  $it") }
        }
        if (passed) appendLine("Linkage: PASS (${allowed.size} allowed)")
    }
}
