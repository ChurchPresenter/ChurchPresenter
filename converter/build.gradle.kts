import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("cp.jvm-module")
    id("cp.compose")
}

// The default exclude only: the Compose UI and `main` are measured like everything else.
extra["coverageExcludes"] = listOf("**/ComposableSingletons*")

dependencies {
    // The .spb converters and Bible catalogues this window offers — extracted so the app can
    // use them without depending on this Compose application module.
    implementation(project(":bible-formats"))
    implementation(project(":theme"))
    implementation(project(":shared-ui"))
    implementation(project(":composables"))
    // The chord grammar songs are written in, shared with the app rather than repeated here.
    implementation(project(":song-chords"))
    // The song-file decode (UTF-8, else Windows-1251), shared with the app's song library.
    implementation(project(":core-models"))
    // Keynote text, for the Documents source. The IWA reader that answers it lives there already;
    // this module takes it rather than parsing the format a second time.
    implementation(project(":presentation-engine"))
    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.sqlite.jdbc)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.pdfbox)

    // Exactly one POI schema jar on the classpath — see :presentation-engine and :composeApp.
    implementation(libs.apache.poi.ooxml) {
        exclude(group = "org.apache.poi", module = "poi-ooxml-lite")
    }
    implementation(libs.apache.poi.ooxmlFull)
    // HSLF, for the legacy binary .ppt the Documents source reads alongside .pptx.
    implementation(libs.apache.poi.scratchpad)

    testImplementation(kotlin("test"))
    testImplementation(libs.compose.uiTestJunit4)
}

val THEME_TOKENS_TASK = "detektThemeTokens"

detekt {
    // Whole source set in, `ui/**` back out again below.
    //
    // This used to name `src/main/kotlin/converter` and carve `ui/**` out by simply not listing it.
    // That worked until the sources moved under `org/churchpresenter/`, at which point the path
    // matched **nothing** and main-source analysis switched itself off -- silently, because a
    // detekt run over no files is a passing detekt run. Naming what is excluded rather than what is
    // included is what stops that happening again: if `ui/**` ever stops matching, the gate
    // analyses too much and says so, instead of too little and saying nothing.
    source.setFrom("src/main/kotlin", "src/test/kotlin")
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
    jvmTarget = "21"
    // The one carve-out: `ui/**` is Compose desktop written before this gate existed, and it is the
    // same shape `:composeApp` keeps in a baseline rather than gating. This module has no baseline,
    // so it is excluded here instead. Everything that parses a file is analysed, and is clean.
    if (name != THEME_TOKENS_TASK) exclude("**/ui/**")
    reports {
        html.required.set(true)
        xml.required.set(false)
        sarif.required.set(false)
        txt.required.set(false)
        md.required.set(false)
    }
}

// The carve-out above is from the general gate, not from the theme: ui/** still has to take its
// looks from :theme, so it gets a pass of its own that runs that one rule.
val themeTokens = tasks.register<io.gitlab.arturbosch.detekt.Detekt>(THEME_TOKENS_TASK) {
    description = "Runs ThemeTokensOnly over ui/**."
    setSource(files("src/main/kotlin"))
    include("**/ui/**")
    config.setFrom(rootProject.file("config/detekt/theme-tokens-only.yml"))
    buildUponDefaultConfig = false
}

tasks.named("detekt") { dependsOn(themeTokens) }

// The converter ships inside the app, opened from its Help menu, and is not released on its own.
// This is what `./gradlew :converter:run` starts it alone with, and what packages it by hand.
compose.desktop {
    application {
        mainClass = "org.churchpresenter.converter.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "ChurchPresenter-Converter"
            packageVersion = "1.0.0"

            windows {
                menuGroup = "ChurchPresenter"
                upgradeUuid = "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
            }
        }
    }
}
