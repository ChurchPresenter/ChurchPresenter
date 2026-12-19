plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    id("cp.screenshots")
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":composables"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":telemetry"))
    implementation(project(":live-show"))
    implementation(project(":live-output"))
    implementation(project(":control-in"))
    implementation(project(":schedule"))
    implementation(project(":helper"))
    implementation(project(":server"))
    implementation(project(":calendar"))
    implementation(project(":profiles"))
    implementation(project(":songs"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    // The color-field, number-field and key-event helpers the dialogs' suites drive them with.
    testImplementation(testFixtures(project(":profiles")))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
}

