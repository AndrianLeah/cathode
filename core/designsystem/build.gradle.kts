// The look, in one place: tokens, theme, fonts, icons and components (docs/design-system.md).
plugins {
    id("cathode.android.library")
    id("cathode.android.compose")
    id("cathode.design.tokens")
}

dependencies {
    api(project(":core:model"))
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.palette)
    testImplementation(project(":core:testing"))
}
