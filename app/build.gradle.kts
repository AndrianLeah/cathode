plugins {
    id("cathode.android.application")
    id("cathode.android.compose")
    id("cathode.hilt")
    alias(libs.plugins.kotlin.serialization)
}

// One release APK per ABI: the two ARM ones by default; -Pcathode.abis=x86 builds one for the emulator.
val releaseAbis = (findProperty("cathode.abis") as String? ?: "arm64-v8a,armeabi-v7a").split(',').map(String::trim)
// Splits apply to every variant, so they are on only when a release is built: the debug APK stays one file for
// every ABI, app-debug.apk, which the emulator and scripts/smoke.sh install.
val buildingRelease = gradle.startParameter.taskNames.any { it.contains("Release") }
// A release's tag gives the version (-Pcathode.version=1.0.0 from the tag v1.0.0); other builds are 0.1.0.
val cathodeVersion = providers.gradleProperty("cathode.version").getOrElse("0.1.0")
val releaseKey = releaseKey(providers, rootProject.layout.projectDirectory.file("signing.properties"))

android {
    defaultConfig {
        applicationId = "io.github.andrianleah.cathode"
        versionCode = versionCodeOf(cathodeVersion)
        versionName = cathodeVersion
    }
    splits {
        abi {
            isEnable = buildingRelease
            reset()
            include(*releaseAbis.toTypedArray())
            isUniversalApk = false
        }
    }
    // J2V8's native library compressed: 23 MB stored otherwise.
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
    signingConfigs {
        if (releaseKey != null) {
            create("release") {
                storeType = "pkcs12"
                storeFile = releaseKey.store
                storePassword = releaseKey.password
                keyAlias = releaseKey.alias
                keyPassword = releaseKey.password
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (releaseKey != null) {
                signingConfigs.getByName("release")
            } else {
                if (buildingRelease) {
                    logger.warn(
                        "Cathode's release is signed with the debug key: not for publishing " +
                            "(no CATHODE_KEYSTORE or signing.properties, see RELEASING.md)",
                    )
                }
                signingConfigs.getByName("debug")
            }
        }
    }
}

// :core:engine's manifest takes the permission to install from the engine's libraries, and with that from every library:
// only a manifest of the app's own can still ask for it (UpdatePermissionTest).
androidComponents {
    onVariants { it.sources.manifests.addStaticManifestFile("src/updates/AndroidManifest.xml") }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:engine"))
    implementation(project(":core:model"))
    implementation(project(":core:navigation"))
    implementation(project(":core:update"))
    implementation(project(":feature:account"))
    implementation(project(":feature:channel"))
    implementation(project(":feature:home"))
    implementation(project(":feature:library"))
    implementation(project(":feature:live"))
    implementation(project(":feature:player"))
    implementation(project(":feature:search"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:subscriptions"))
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    // The engine's version: CathodeApp provides WorkManager's configuration, so WorkManager starts lazily.
    implementation(libs.work.runtime)
    testImplementation(project(":core:feed"))
    testImplementation(project(":core:testing"))
}
