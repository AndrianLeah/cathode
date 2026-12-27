pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // SmartTube's engine, built by scripts/build-engine.sh.
        maven {
            url = settingsDir.resolve("engine/repo").toURI()
            content { includeGroup("cathode.engine") }
        }
        google()
        mavenCentral()
        // The engine's POMs reach libraries published only there, all under com.github.
        maven {
            url = uri("https://jitpack.io")
            content { includeGroupByRegex("com\\.github\\..*") }
        }
    }
}

rootProject.name = "cathode"
include(
    ":app",
    ":core:designsystem",
    ":core:engine",
    ":core:feed",
    ":core:model",
    ":core:navigation",
    ":core:report",
    ":core:testing",
    ":core:update",
    ":feature:account",
    ":feature:channel",
    ":feature:home",
    ":feature:library",
    ":feature:live",
    ":feature:player",
    ":feature:report",
    ":feature:search",
    ":feature:settings",
    ":feature:subscriptions",
    ":feature:update",
)
