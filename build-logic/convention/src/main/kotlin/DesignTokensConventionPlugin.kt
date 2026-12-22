import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

/** Compiles the design tokens (`design/tokens.json`) into a library module, in its `token` package. */
class DesignTokensConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val tokens = isolated.rootProject.projectDirectory.file("design/tokens.json")
        extensions.configure<LibraryAndroidComponentsExtension> {
            onVariants { variant ->
                val generate = tasks.register<GenerateTokens>("generate${variant.name.replaceFirstChar(Char::uppercase)}Tokens") {
                    export.set(tokens)
                    packageName.set("${cathodeNamespace()}.token")
                }
                variant.sources.kotlin!!.addGeneratedSourceDirectory(generate, GenerateTokens::output)
            }
        }
    }
}

@CacheableTask
internal abstract class GenerateTokens : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val export: RegularFileProperty

    @get:Input
    abstract val packageName: Property<String>

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun generate() {
        output.file("Tokens.kt").get().asFile.writeText(tokensToKotlin(export.get().asFile.readText(), packageName.get()))
    }
}
