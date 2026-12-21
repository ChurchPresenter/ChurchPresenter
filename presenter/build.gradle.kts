plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    // Committed, beside the module, as :composeApp's and the other tab modules' are.
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
    `java-test-fixtures`
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":diagnostics"))
    implementation(project(":canvas-engine"))
    implementation(project(":slides-engine"))
    implementation(project(":media-engine"))
    implementation(project(":lower-third-engine"))
    implementation(project(":lottieGenerator"))
    implementation(project(":song-chords"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.compottie)
    implementation(libs.compottie.dot)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // The generated band template the Lottie suites point the settings at, shared with :composeApp's.
    testFixturesImplementation(project(":lottieGenerator"))
    testFixturesImplementation(libs.kotlinx.serialization.json)
    testFixturesImplementation(compose.desktop.currentOs)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
}

