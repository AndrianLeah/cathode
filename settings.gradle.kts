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
        maven { url = settingsDir.resolve("engine/repo").toURI() }
        google()
        mavenCentral()
        // The engine's POMs reach libraries published only there.
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "cathode"
include(":app", ":core:engine")
