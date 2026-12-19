plugins {
    id("cp.jvm-module")
    id("cp.compose")
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    // The wire types and the hub of paired screens this tab shares with the companion server.
    api(project(":signage-core"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":theme"))
    implementation(project(":composables"))
    implementation(project(":diagnostics"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
}
