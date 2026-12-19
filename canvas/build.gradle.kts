plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    // Committed, beside the module, as :composeApp's and the other tab modules' are.
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    // The renderer, the capture sources and DeckLink the editor previews with; its API names them.
    api(project(":canvas-engine"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":composables"))
    implementation(project(":ndi"))
    implementation(project(":omt"))
    implementation(project(":bible"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    // TestSingletons and the panel helpers, shared with the engine's suites.
    testImplementation(testFixtures(project(":canvas-engine")))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":ndi")))
    testImplementation(testFixtures(project(":omt")))
    testImplementation(testFixtures(project(":bible")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
}

