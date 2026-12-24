// Newer versions of Cathode from its own releases: looked for, downloaded, handed to Android. Neither engine nor page.
plugins {
    id("cathode.android.library")
}

// The tests use Android's own org.json, and read the manifest.
android.testOptions.unitTests.isIncludeAndroidResources = true

dependencies {
    api(project(":core:model"))
    api(libs.coroutines.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
