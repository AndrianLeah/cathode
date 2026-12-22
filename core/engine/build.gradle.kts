// The bridge: the only module that compiles against SmartTube's engine. Its public API names no engine type.
plugins {
    id("cathode.android.library")
    id("cathode.engine")
}

dependencies {
    api(project(":core:model"))
    api(libs.coroutines.core)
    api(libs.activity)
    implementation(libs.lifecycle.runtime)
    implementation(libs.coroutines.rx2)
}
