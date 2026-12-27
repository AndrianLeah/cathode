// How Cathode's last run ended, cleaned of all that is anybody's, and packed for a phone to scan. Neither engine nor page.
plugins {
    id("cathode.android.library")
}

// The tests have activities come and go.
android.testOptions.unitTests.isIncludeAndroidResources = true

dependencies {
    api(project(":core:model"))
    api(libs.coroutines.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
