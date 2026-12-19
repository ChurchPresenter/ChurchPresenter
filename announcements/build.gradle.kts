plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    id("cp.screenshots")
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

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // The tab-driving helpers and FakeAnnouncementsOutput, shared with :composeApp's screenshot suite.
    testFixturesImplementation(project(":theme"))
    testFixturesImplementation(project(":settings"))
    testFixturesImplementation(project(":shared-ui"))
    testFixturesImplementation(testFixtures(project(":shared-ui")))
    testFixturesImplementation(compose.desktop.currentOs)
    testFixturesImplementation(libs.compose.material3)
    testFixturesImplementation(libs.compose.uiTest)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
}

