plugins {
    id("cp.jvm-module")
    id("cp.test-home")
    id("cp.compose")
    // Committed, beside the module, as :composeApp's, :shared-ui's, :slides' and :media's are.
    id("cp.screenshots")
    `java-test-fixtures`
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":icons"))
    implementation(project(":composables"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    // A song that could not be saved is logged, as well as shown in the editor.
    implementation(project(":diagnostics"))
    implementation(project(":theme"))
    implementation(project(":song-chords"))
    // The song editor: its chord preview draws `ChordLine`, and its footer formats the typical
    // live time the way the calendar does. The Background button is the app's, passed in as a slot,
    // so `:profiles` is only on the test classpath below.
    implementation(project(":presenter"))
    implementation(project(":calendar-core"))

    // Mac SongPresenter `.sps` libraries are SQLite files.
    implementation(libs.sqlite.jdbc)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    // The tab-driving harness and its fixtures, shared with :composeApp's suites.
    testFixturesImplementation(project(":theme"))
    testFixturesImplementation(project(":settings"))
    testFixturesImplementation(project(":core-models"))
    testFixturesImplementation(project(":shared-ui"))
    // PinnedFonts, which every screenshot of the tab is taken inside.
    testFixturesImplementation(testFixtures(project(":shared-ui")))
    testFixturesImplementation(compose.desktop.currentOs)
    testFixturesImplementation(libs.compose.material3)
    testFixturesImplementation(libs.compose.uiTest)
    testFixturesImplementation(libs.kotlinx.coroutines.core)

    testImplementation(kotlin("test"))
    // A stand-in AWT window for the editors' keyboard focus, which no headless run can open.
    testImplementation(libs.mockk)
    testImplementation(testFixtures(project(":shared-ui")))
    // The editor's suites draw the real Background button in its slot, as the app does.
    testImplementation(project(":profiles"))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi.composeDesktop)
}

