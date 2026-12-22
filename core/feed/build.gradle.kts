// Videos as pages show them, in rows and in grids beside lists: how they move with the focus, wait, fail and grow.
plugins {
    id("cathode.android.library")
    id("cathode.android.compose")
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    testImplementation(project(":core:testing"))
}
