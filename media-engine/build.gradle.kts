plugins {
    id("cp.jvm-module")
    // VideoFirstFrame and the player's caches read and write under `user.home`; the suite gets a home
    // of its own under build/ so a test can never touch the real ~/.churchpresenter.
    id("cp.test-home")
    id("cp.compose")
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":diagnostics"))
    // SoundtrackPlayer is the Pictures tab's SoundtrackOutput (#1175).
    implementation(project(":output-api"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)

    // VLC does the decoding; the app finds the system's libvlc through JNA.
    api(libs.vlcj)
    implementation(libs.jna)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
}
