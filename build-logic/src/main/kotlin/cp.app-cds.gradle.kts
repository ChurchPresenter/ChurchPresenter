import org.churchpresenter.buildlogic.resolvedJdk21Home
import java.io.File
import java.util.concurrent.TimeUnit

// What the Windows installers carry so that the app can build its own class-data-sharing archive on
// the user's PC (the app's StartupArchive does the building; see AGENT.md, "Windows startup archive").
//
// Nothing is dumped at build time and no archive ships. On JDK 21 the JVM stats every jar an archive
// was dumped from at its dump-time absolute path (existence, size, modification time) before it
// compares classpaths, and the installer cannot reproduce those files: it writes fresh copies, and
// the MSI stores their times as DOS local time, read back in the installing PC's time zone. An
// archive dumped from the INSTALLED jars, at their installed paths, does map, so the app dumps one
// there. That needs two things in the package, and this plugin adds them:
//
//  1. `runtime\bin\java.exe`. jlink's --strip-native-commands (which Compose passes) removes it, and
//     `java -Xshare:dump` is the only way to write a static archive. The JDK's own java.exe (50 KB,
//     the same build the runtime was linked from) is copied into the runtime image after it is made.
//  2. `app\resources\app.classlist`: the classes the first window loads, the dump's input
//     (`-XX:SharedClassListFile`), copied from cds/app.classlist.
//
// `verifyStartupArchiveInputs` checks both in the runtime image and fails the package if either is
// missing or the shipped java.exe does not start as the runtime's own version.

val isWindowsBuild = System.getProperty("os.name").lowercase().contains("win")

if (isWindowsBuild) {
    val classList = layout.projectDirectory.file("cds/app.classlist")
    val runtimeDir = layout.buildDirectory.dir("compose/tmp/main/runtime")
    val jdkHome = resolvedJdk21Home()

    // java.exe into the runtime image, once jlink has written it.
    tasks.matching { it.name == "createRuntimeImage" || it.name == "createReleaseRuntimeImage" }.configureEach {
        doLast {
            val sourceJava = jdkHome?.let { File(it, "bin/java.exe") }
            check(sourceJava != null && sourceJava.exists()) { "Startup archive: no JDK 21 java.exe to ship in the runtime" }
            outputs.files.files.filter { File(it, "bin").isDirectory }.forEach { runtime ->
                sourceJava.copyTo(File(runtime, "bin/java.exe"), overwrite = true)
            }
        }
    }

    // The class list, with the rest of the app's resources (app/resources in the image and installers).
    tasks.matching { it.name == "prepareAppResources" }.configureEach {
        (this as? org.gradle.api.tasks.AbstractCopyTask)?.from(classList)
    }

    val verifyInputs = tasks.register("verifyStartupArchiveInputs") {
        description = "Checks the runtime image has java.exe, and that it starts as the runtime's own version."
        group = "verification"
        dependsOn("createRuntimeImage")
        inputs.files(classList).withPropertyName("cdsClassList")
        inputs.dir(runtimeDir).withPropertyName("runtimeImage")
        doLast {
            val runtime = runtimeDir.get().asFile
            check(classList.asFile.isFile && classList.asFile.length() > 0) {
                "Startup archive: ${classList.asFile.path} is missing or empty"
            }
            val java = File(runtime, "bin/java.exe")
            check(java.isFile) { "Startup archive: ${java.path} is not in the runtime image" }
            val wanted = File(runtime, "release").readLines()
                .firstOrNull { it.startsWith("JAVA_VERSION=") }?.substringAfter('=')?.trim('"')
            val process = ProcessBuilder(java.path, "-version").redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            check(process.waitFor(2, TimeUnit.MINUTES) && process.exitValue() == 0) {
                "Startup archive: the shipped java.exe does not start from the runtime image: $output"
            }
            check(wanted == null || "\"$wanted\"" in output) {
                "Startup archive: the shipped java.exe is not the runtime's $wanted: $output"
            }
            logger.lifecycle("Startup archive inputs ok: java.exe ${java.length()} bytes, runtime $wanted")
        }
    }

    tasks.matching { it.name in setOf("packageMsi", "packageExe", "packageReleaseMsi", "packageReleaseExe") }
        .configureEach { dependsOn(verifyInputs) }
}
