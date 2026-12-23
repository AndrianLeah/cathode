// For tests only: a TV-sized screen to draw on, and the drawings' own videos to fill it with.
plugins {
    id("cathode.android.library")
    id("cathode.android.compose")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:designsystem"))
    api(platform(libs.compose.bom))
    api(libs.compose.ui.test.junit4)
    implementation(libs.activity)
    implementation(libs.androidx.test.core)
    implementation(libs.coil.compose)
    implementation(libs.robolectric)
    implementation(libs.zxing.core)
}
