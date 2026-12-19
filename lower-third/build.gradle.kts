plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    // The strings and icons come from :strings and :icons; the bundled lottie fonts are
    // :lower-third-engine's.
    id("cp.compose")
    id("cp.screenshots")
    `java-test-fixtures`
}

dependencies {
    // The render cache, the sequencer and the fonts the tab drives; its API names them.
    api(project(":lower-third-engine"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":composables"))
    implementation(project(":atem"))
    implementation(project(":lottieGenerator"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.compottie)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // The tab-driving helpers, shared with :composeApp's lower-third screenshot suite.
    testFixturesImplementation(project(":theme"))
    testFixturesImplementation(project(":settings"))
    testFixturesImplementation(project(":shared-ui"))
    testFixturesImplementation(testFixtures(project(":shared-ui")))
    testFixturesImplementation(compose.desktop.currentOs)
    testFixturesImplementation(libs.compose.material3)
    testFixturesImplementation(libs.compose.uiTest)
    testFixturesImplementation(project(":atem"))
    testFixturesImplementation(testFixtures(project(":atem")))
    testFixturesImplementation(project(":core-models"))

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":atem")))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
    // The screenshot suite draws the tab with the Profiles preview-output picker, as the app does.
    testImplementation(project(":profiles"))
}

