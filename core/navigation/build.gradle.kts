// What a feature gives the shell, and the routes one feature opens in another.
plugins {
    id("cathode.android.library")
    id("cathode.android.compose")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.navigation.compose)
    api(libs.serialization.json)
    api(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(libs.activity.compose)
    testImplementation(project(":core:testing"))
}
