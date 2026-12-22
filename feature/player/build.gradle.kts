// The player's screen, over whatever plays. The engine opens it, no page navigates to it, so it has no FeatureEntry.
plugins {
    id("cathode.android.library")
    id("cathode.android.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:feed"))
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    testImplementation(project(":core:testing"))
}
