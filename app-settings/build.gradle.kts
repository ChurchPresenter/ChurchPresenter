plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    // The strings come from :strings. The sample songs the System page copies into a new library are
    // plain JVM resources (src/main/resources/song_samples), so no resource class is generated.
    id("cp.compose")
    // Committed, beside the module, as :composeApp's and the other modules' are.
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":composables"))
    implementation(project(":core-models"))
    implementation(project(":diagnostics"))
    implementation(project(":profiles"))
    implementation(project(":server"))
    implementation(project(":live-output"))
    implementation(project(":media-engine"))
    implementation(project(":songs"))
    implementation(project(":bible-tab"))
    implementation(project(":bible-formats"))
    // AutoStartManager reads whether this is a Store install.
    implementation(project(":updater"))
    // AutoStartManager's Windows registry calls.
    implementation(libs.jna)
    implementation(libs.jna.platform)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    testImplementation(libs.mockk)
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":profiles")))
    testImplementation(testFixtures(project(":bible")))
    testImplementation(project(":diagnostics"))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi.composeDesktop)
}

