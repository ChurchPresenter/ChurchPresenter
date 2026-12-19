import java.time.Duration

plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    // Committed, beside the module, as :composeApp's and the other tab modules' are.
    id("cp.screenshots")
    alias(libs.plugins.kotlinx.serialization)
    `java-test-fixtures`
}

// The strings and icons come from :strings and :icons. This module's own resources are the bundled
// stock backgrounds the local library offers.
compose.resources {
    packageOfResClass = "org.churchpresenter.profiles.generated.resources"
    publicResClass = false
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":composables"))
    implementation(project(":presenter"))
    implementation(project(":canvas-engine"))
    implementation(project(":media"))
    implementation(project(":media-engine"))
    implementation(project(":slides-engine"))
    implementation(project(":bible"))
    implementation(project(":bible-tab"))
    implementation(project(":lottieGenerator"))
    implementation(project(":atem"))
    implementation(project(":dictionary"))
    implementation(project(":qa"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.compottie)
    implementation(libs.compottie.dot)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // The colour-field helpers the settings suites and :composeApp's dialog suites share.
    testFixturesImplementation(testFixtures(project(":shared-ui")))
    testFixturesImplementation(compose.desktop.currentOs)
    testFixturesImplementation(libs.compose.uiTest)
    testFixturesImplementation(kotlin("test"))
    testFixturesImplementation(project(":settings"))
    testFixturesImplementation(project(":media-engine"))

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(testFixtures(project(":presenter")))
    testImplementation(testFixtures(project(":bible")))
    testImplementation(testFixtures(project(":atem")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.roborazzi.composeDesktop)
}

// `cp.test` ends any test task at 10 minutes, on the assumption that a module suite runs in seconds to
// a couple of minutes. This module's screenshot suites do not: on CI's Linux runners the screenshots job
// records all of them (more than a hundred, drawn in software) in this one task, and it took 7m23s in the
// last run that finished and passed the 10 minutes in five runs that did not. A task that times out stores
// nothing in the build cache, so every later run that has to execute it fails the same way and the job
// stays red. The limit here is the same watchdog with room for that; a test that really hangs is still
// ended by HungTestReporter, which halts the fork with a thread dump long before either limit.
tasks.withType<Test>().configureEach {
    timeout.set(Duration.ofMinutes(25))
}
