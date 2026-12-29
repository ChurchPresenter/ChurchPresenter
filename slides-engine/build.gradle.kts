plugins {
    id("cp.jvm-module")
    id("cp.compose")
    `java-test-fixtures`
}

dependencies {
    // PresentationFrame, the frame PresentationPresenter draws, is the deck port's.
    api(project(":output-api"))
    api(project(":presentation-engine"))
    implementation(project(":shared-ui"))
    implementation(project(":strings"))
    implementation(project(":core-models"))
    implementation(project(":settings"))
    implementation(project(":diagnostics"))

    // ImageIO readers for what Skia refuses -- see PictureDecoder. jpeg covers CMYK/YCCK JPEGs, psd
    // a Photoshop file saved with a picture's name.
    implementation(libs.twelvemonkeys.imageio.core)
    implementation(libs.twelvemonkeys.imageio.jpeg)
    implementation(libs.twelvemonkeys.imageio.psd)

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.material3)

    testImplementation(kotlin("test"))
    testFixturesImplementation(project(":settings"))
    testImplementation(testFixtures(project(":shared-ui")))
    testImplementation(testFixtures(project(":diagnostics")))
    testImplementation(testFixtures(project(":presentation-engine")))
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.compose.uiTest)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
}
