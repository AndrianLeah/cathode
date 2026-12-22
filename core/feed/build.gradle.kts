// A page of rows of videos: how it moves with the focus, waits, fails and grows. Home and Live are two of them.
plugins {
    id("cathode.android.library")
    id("cathode.android.compose")
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(libs.lifecycle.runtime.compose)
    testImplementation(project(":core:testing"))
}
