import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

/** The application: it wires every module together, so it is the one that may see the features and the engine. */
private const val APP = ":app"

/** The bridge, the only module that compiles against the engine. */
private const val ENGINE = ":core:engine"

/**
 * Which of [dependencies] (module paths) [module] must not have. Dependencies point downwards only (`:app` →
 * `:feature:*` → `:core:*`), features never depend on each other, and only the application sees the engine's bridge:
 * the others know its work through the interfaces of `:core:model`.
 */
internal fun forbiddenDependencies(module: String, dependencies: Set<String>): List<String> =
    dependencies.filter { target ->
        target != module && module != APP && (target == APP || target == ENGINE || target.startsWith(":feature:"))
    }

/** Fails the build when this module depends on one it must not (see [forbiddenDependencies]). */
internal fun Project.enforceModuleRules() {
    afterEvaluate {
        val dependencies = configurations.flatMap { configuration ->
            configuration.dependencies.withType(ProjectDependency::class.java).map { it.path }
        }.toSet()
        val forbidden = forbiddenDependencies(path, dependencies)
        if (forbidden.isNotEmpty()) {
            throw GradleException(
                "$path must not depend on ${forbidden.joinToString()}: modules depend downwards only " +
                    "($APP → :feature:* → :core:*), features never on each other, and only $APP on $ENGINE.",
            )
        }
    }
}
