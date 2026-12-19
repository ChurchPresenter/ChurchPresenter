plugins {
    id("cp.jvm-module")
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
    implementation(project(":show-control"))
    implementation(project(":schedule"))
    implementation(project(":dialogs"))

    implementation(libs.kotlinx.coroutines.core)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(libs.roborazzi.composeDesktop)
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
}
