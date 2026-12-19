plugins {
    id("cp.jvm-module")
    // Several of these classes read and write under `user.home`; the suite gets a home of its own under
    // build/ so a test can never touch the real ~/.churchpresenter.
    id("cp.test-home")
    // The strings and icons come from :strings and :icons; this module ships no resources of its own,
    // so it has no Res class to generate.
    id("cp.compose")
    // Committed, beside the module, for the same reason :composeApp's are: a reviewer opens and approves
    // them. The tests write paths relative to the module directory (`screenshots/...`).
    id("cp.screenshots")
    `java-test-fixtures`
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    api(project(":strings"))
    api(project(":icons"))
    implementation(project(":composables"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":theme"))
    implementation(project(":song-chords"))
    implementation(project(":bible"))
    implementation(project(":diagnostics"))

    // The file chooser: DBus for the Linux portal, FileKit for the native Windows and macOS
    // dialogs. FileKit's own native UNIX transport conflicts with the junixsocket one, so it is
    // excluded -- see the same note in composeApp/build.gradle.kts.
    implementation(libs.dbus.java.core)
    implementation(libs.dbus.java.transport.junixsocket)
    implementation(libs.filekit.dialogs) {
        exclude(group = "com.github.hypfvieh", module = "dbus-java-transport-native-unixsocket")
    }

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.zxing.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":core-models")))
    testImplementation(testFixtures(project(":bible")))
    testImplementation(libs.mockk)

    // The screenshot harness both this module's and :composeApp's `…ScreenshotTest` suites shoot through.
    testFixturesImplementation(compose.desktop.currentOs)
    testFixturesImplementation(libs.compose.material3)
    testFixturesImplementation(libs.compose.uiTest)
    testFixturesImplementation(libs.roborazzi.composeDesktop)
    testFixturesImplementation(project(":theme"))
    testFixturesImplementation(project(":settings"))
    testFixturesImplementation(kotlin("test"))
    testImplementation(libs.roborazzi.composeDesktop)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.kotlinx.coroutines.test)
}

