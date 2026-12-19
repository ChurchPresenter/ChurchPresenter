plugins {
    id("cp.jvm-module")
    // CefManager reads and writes under `user.home` (the JCEF install dir); the suite gets a home of its
    // own under build/ so a test can never touch the real ~/.churchpresenter.
    id("cp.test-home")
    id("cp.compose")
}

dependencies {
    // The port to the live output this tab declares against.
    api(project(":output-api"))
    // JCEF and the embedded web view the tab browses with; its API names them.
    api(project(":web-engine"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":composables"))

    implementation(libs.kotlinx.coroutines.core)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(testFixtures(project(":web-engine")))

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.mockk)
}

