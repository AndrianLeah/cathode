// The bridge: the only module that compiles against SmartTube's engine. Its public API names no engine type.
plugins {
    id("cathode.android.library")
    id("cathode.engine")
}

// Some of the engine's plain classes call Android's (TextUtils, the languages' names).
android.testOptions.unitTests.isIncludeAndroidResources = true

dependencies {
    api(project(":core:model"))
    api(libs.coroutines.core)
    api(libs.activity)
    implementation(libs.lifecycle.runtime)
    implementation(libs.coroutines.rx2)
    compileOnly(libs.retrofit) // It comes with the engine.
    testImplementation(libs.robolectric)
    testImplementation(libs.floor.okhttp)
    testImplementation(libs.androidx.test.core)
}
