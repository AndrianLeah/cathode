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

android {
    defaultConfig {
        applicationId = "io.github.andrianleah.cathode"
        versionCode = 1
        versionName = "0.1.0"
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
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Local builds only: the release key comes with the releases plan.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:engine"))
    implementation(project(":core:model"))
    implementation(project(":core:navigation"))
    implementation(project(":feature:account"))
    implementation(project(":feature:channel"))
    implementation(project(":feature:home"))
    implementation(project(":feature:library"))
    implementation(project(":feature:live"))
    implementation(project(":feature:player"))
    implementation(project(":feature:search"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:subscriptions"))
    implementation(project(":feature:update"))
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    // The engine's version: CathodeApp provides WorkManager's configuration, so WorkManager starts lazily.
    implementation(libs.work.runtime)
    testImplementation(project(":core:feed"))
    testImplementation(project(":core:testing"))
}
