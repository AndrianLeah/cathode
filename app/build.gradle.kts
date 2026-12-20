plugins {
    id("cathode.android.application")
    id("cathode.android.compose")
}

android {
    defaultConfig {
        applicationId = "io.github.andrianleah.cathode"
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation(project(":core:engine"))
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    // The engine's version: CathodeApp provides WorkManager's configuration, so WorkManager starts lazily.
    implementation(libs.work.runtime)
}
