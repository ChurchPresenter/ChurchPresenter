plugins {
    id("cp.jvm-module")
    // Several of these classes read and write under `user.home` (recent media files); the suite
    // gets a home of its own under build/ so a test can never touch the real ~/.churchpresenter.
    id("cp.test-home")
    id("cp.compose")
    // Committed, beside the module, as :composeApp's, :shared-ui's and :slides' are.
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    // The port to the live output this tab declares against.
    api(project(":output-api"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":composables"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":diagnostics"))
    // The players, MediaViewModel and subtitles the tab drives; its API names them.
    api(project(":media-engine"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
}

