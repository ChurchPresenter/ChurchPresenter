plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    // Committed, beside the module, as :composeApp's and the other tab modules' are.
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    // The port to the live outputs this module implements.
    implementation(project(":output-api"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":composables"))
    implementation(project(":diagnostics"))
    implementation(project(":presenter"))
    implementation(project(":live-show"))
    implementation(project(":canvas-engine"))
    implementation(project(":slides-engine"))
    implementation(project(":media-engine"))
    implementation(project(":web-engine"))
    implementation(project(":presentation-engine"))
    implementation(project(":stt-engine"))
    implementation(project(":lower-third-engine"))
    implementation(project(":song-chords"))
    implementation(project(":lottieGenerator"))
    implementation(project(":ndi"))
    implementation(project(":omt"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.compottie)
    implementation(libs.compottie.dot)
    implementation(libs.jna)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // AnnouncementsTimerControlTest drives the real tab view model against the manager.
    testImplementation(project(":announcements"))
    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":web-engine")))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(testFixtures(project(":presenter")))
    testImplementation(testFixtures(project(":presentation-engine")))
    testImplementation(testFixtures(project(":ndi")))
    testImplementation(testFixtures(project(":omt")))
    // DeckLinkComposeOutputTest drives the output over a fake card.
    testImplementation(testFixtures(project(":canvas-engine")))
    testImplementation(testFixtures(project(":slides-engine")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.pdfbox)
    testImplementation(libs.roborazzi.composeDesktop)
}

