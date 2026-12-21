plugins {
    id("cp.jvm-module")
    // QAManager keeps its question history under `user.home`; the suite gets a home of its own under
    // build/ so a test can never touch the real ~/.churchpresenter.
    id("cp.test-home")
    id("cp.compose")
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
    `java-test-fixtures`
}

dependencies {
    // The port to the live output this tab declares against.
    api(project(":output-api"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":composables"))
    implementation(project(":diagnostics"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // The tab-driving helpers and FakeQAOutput, shared with :composeApp's QA screenshot suite.
    testFixturesImplementation(project(":core-models"))
    testFixturesImplementation(project(":settings"))
    testFixturesImplementation(project(":theme"))
    testFixturesImplementation(project(":shared-ui"))
    // PinnedFonts, which every screenshot of the tab is taken inside.
    testFixturesImplementation(testFixtures(project(":shared-ui")))
    testFixturesImplementation(compose.desktop.currentOs)
    testFixturesImplementation(libs.compose.material3)
    testFixturesImplementation(libs.compose.uiTest)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
}

