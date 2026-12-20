// The bridge: the only module that compiles against SmartTube's engine. Its public API names no engine type.
plugins {
    id("cathode.android.library")
    id("cathode.engine")
}

dependencies {
    api(libs.coroutines.core)
    implementation(libs.coroutines.rx2)
    testImplementation(libs.coroutines.test)
}
