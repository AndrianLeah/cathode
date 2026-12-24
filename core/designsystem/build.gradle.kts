// The look, in one place: tokens, theme, fonts, icons and components (docs/design-system.md).
plugins {
    id("cathode.android.library")
    id("cathode.android.compose")
    id("cathode.design.tokens")
}

dependencies {
    api(project(":core:model"))
    implementation(libs.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.palette)
    implementation(libs.zxing.core)
    testImplementation(project(":core:testing"))
}
