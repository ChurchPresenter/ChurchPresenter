plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":settings"))
    implementation(project(":core-models"))
    implementation(project(":diagnostics"))
    implementation(project(":profiles"))
    // What a ping counts and the device report lists: chord charts, calendar and Song Library use,
    // conversions, and the cameras, DeckLink, VLC, NDI/OMT and Chromium the machine has.
    implementation(project(":song-chords"))
    implementation(project(":calendar"))
    implementation(project(":converter"))
    implementation(project(":songlibrary"))
    implementation(project(":canvas-engine"))
    implementation(project(":media-engine"))
    implementation(project(":web-engine"))
    implementation(project(":live-output"))
    implementation(project(":ndi"))
    implementation(project(":omt"))
    // GpuInfo's Windows display-adapter enumeration.
    implementation(libs.jna)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(testFixtures(project(":diagnostics")))
}

