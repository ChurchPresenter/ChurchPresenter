plugins {
    id("cp.jvm-module")
    alias(libs.plugins.kotlinx.serialization)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(project(":diagnostics"))

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}
