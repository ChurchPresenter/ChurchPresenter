plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    // Committed, beside the module, as :composeApp's, :shared-ui's, :slides', :media's and :songs' are.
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
    implementation(project(":composables"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":bible"))
    // The Bible editor's saved corrections, laid over each translation as it loads (dev mode only).
    implementation(project(":bible-edits"))
    implementation(project(":diagnostics"))
    implementation(project(":stt-engine"))
    implementation(project(":bible-formats"))
    // BibleEngineClient: the speech engine it starts, and the WebSocket it reads the engine on.
    implementation(project(":bible-engine"))
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.websockets)
    implementation(libs.org.json)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // The tab-driving harness and its fixtures, shared with :composeApp's suites.
    testFixturesImplementation(project(":theme"))
    testFixturesImplementation(project(":settings"))
    testFixturesImplementation(project(":core-models"))
    testFixturesImplementation(project(":shared-ui"))
    testFixturesImplementation(project(":bible"))
    testFixturesImplementation(project(":stt-engine"))
    testFixturesImplementation(testFixtures(project(":bible")))
    testFixturesImplementation(testFixtures(project(":shared-ui")))
    testFixturesImplementation(compose.desktop.currentOs)
    testFixturesImplementation(libs.compose.material3)
    testFixturesImplementation(libs.compose.uiTest)
    testFixturesImplementation(libs.kotlinx.coroutines.core)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":bible")))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(testFixtures(project(":stt-engine")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi.composeDesktop)
    // BibleEngineClientLinkTest stands up a real engine socket to talk to.
    testImplementation(libs.ktor.server.core)
    testImplementation(libs.ktor.server.netty)
    testImplementation(libs.ktor.server.websockets)
}

