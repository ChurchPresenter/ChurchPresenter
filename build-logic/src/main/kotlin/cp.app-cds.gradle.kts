import org.churchpresenter.buildlogic.resolvedJdk21Home
import java.io.File
import java.util.concurrent.TimeUnit

// :composeApp's STATIC class-data-sharing archive for the Windows installers, built at build time.
// OFF BY DEFAULT: pass -Pcds.static=true to build it. Nothing ships it otherwise, and the launcher does
// not name one.
//
// Why it is off. On JDK 21 the JVM checks every jar an archive was dumped against AT ITS DUMP-TIME PATH,
// for the exact size and time. The classpath comparison tolerates a different folder, but the check that
// follows does not: `Required classpath entry does not exist: <dump-time path>`. An archive dumped here
// therefore maps only on the machine that built it, and is ignored on a user's PC. The installer cannot
// make it match either: each package task writes its own copies of the jars and Windows Installer stores
// their times to two seconds, so no installed jar has the time of the jar it was dumped against.
//
// What -Pcds.static=true does. It dumps against the app image's own classpath (the `app.classpath` list of
// its launcher config, in order, up to the stub jar Compose renames on every run) and then proves the
// result: it moves the image's `app` folder aside and starts the JVM with `-Xshare:on` from the moved
// folder. If the JVM will not map the archive there, the build FAILS and says why, so an archive nothing
// can use is never shipped. On a JDK that validates the run-time paths this passes and the archive ships.
//
// A per-install archive built from the INSTALLED jars does work (measured); it is not part of the build.

val isWindowsBuild = System.getProperty("os.name").lowercase().contains("win")
val staticArchiveRequested = providers.gradleProperty("cds.static").orNull == "true"

if (isWindowsBuild && staticArchiveRequested) {
    val classList = layout.projectDirectory.file("cds/app.classlist")
    val imageDir = layout.buildDirectory.dir("compose/binaries/main/app/ChurchPresenter")
    val archiveFile = layout.buildDirectory.file("cds/app.jsa")
    val jdkHome = resolvedJdk21Home()

    val generateCdsArchive = tasks.register("generateCdsArchive") {
        description = "Dumps the static CDS archive for the Windows app image and proves it maps from a moved folder."
        group = "build"
        dependsOn("createDistributable")

        inputs.file(classList)
        inputs.files(imageDir.map { it.dir("app").asFileTree.matching { include("*.jar") } })
            .withPropertyName("appJars")
        inputs.files(imageDir.map { it.file("runtime/lib/modules") }).withPropertyName("runtimeModules")
        outputs.file(archiveFile)

        doLast {
            val image = imageDir.get().asFile
            val appDir = File(image, "app")
            val out = archiveFile.get().asFile
            out.parentFile.mkdirs()
            out.delete()
            val sourceJava = jdkHome?.let { File(it, "bin/java.exe") }
            check(sourceJava != null && sourceJava.exists()) { "CDS archive: no JDK 21 java.exe to dump with" }
            // The archive is only valid for the JVM that wrote it, and the packaged runtime has no
            // launcher of its own: borrow the JDK's java.exe, inside the image's runtime so it loads that
            // runtime's jvm.dll and modules, and take it away again.
            val borrowed = File(image, "runtime/bin/java.exe")
            // The JVM takes the archive only if the dump-time classpath is a PREFIX of the runtime one,
            // entry for entry. Compose writes a stub `skiko-awt-runtime-*` jar under a hash of its creation
            // time, so its name differs between the app image and the installer's input, and with it every
            // entry after it. The archive therefore covers the jars that sort before it.
            val names = File(appDir, "ChurchPresenter.cfg").readLines()
                .filter { it.startsWith("app.classpath=") }
                .map { it.removePrefix("app.classpath=").substringAfterLast('\\') }
                .takeWhile { !it.startsWith("skiko-awt-runtime-") }
            check(names.isNotEmpty()) { "CDS archive: no app.classpath in the app image's cfg" }

            // The classpath is ~190 jars of long paths: past what CreateProcess takes as a command line, so
            // it goes in an argument file, which the java launcher reads.
            fun argFile(name: String, folder: File): File = File(out.parentFile, name).also { file ->
                val classpath = names.joinToString(File.pathSeparator) { File(folder, it).path }
                file.writeText("-cp\n\"${classpath.replace("\\", "\\\\")}\"\n")
            }

            fun run(log: File, vararg args: String): Boolean {
                val process = ProcessBuilder(borrowed.path, *args).redirectErrorStream(true).redirectOutput(log).start()
                if (!process.waitFor(10, TimeUnit.MINUTES)) {
                    process.destroyForcibly()
                    error("CDS archive: ${args.first()} ran past 10 minutes (see ${log.path})")
                }
                return process.exitValue() == 0
            }

            val moved = File(image, "app.cds-selftest")
            try {
                sourceJava.copyTo(borrowed, overwrite = true)
                val dumpLog = File(out.parentFile, "dump.log")
                val dumped = run(
                    dumpLog, "-Xshare:dump", "-XX:SharedClassListFile=${classList.asFile.path}",
                    "-XX:SharedArchiveFile=${out.path}", "@${argFile("dump.args", appDir).path}",
                )
                check(dumped && out.exists()) { "CDS archive: the dump failed (see ${dumpLog.path})" }

                // The proof: the dump-time folder gone, the same jars in the same order elsewhere.
                check(!moved.exists()) { "CDS archive: ${moved.path} is left over from an interrupted build; delete it" }
                check(appDir.renameTo(moved)) { "CDS archive: could not move ${appDir.path} aside to test it" }
                val testLog = File(out.parentFile, "selftest.log")
                val maps = run(
                    testLog, "-Xshare:on", "-XX:SharedArchiveFile=${out.path}", "-Xlog:cds=warning",
                    "@${argFile("selftest.args", moved).path}", "-version",
                )
                if (!maps) {
                    val why = testLog.readLines().firstOrNull { "cds" in it && "warning" in it }?.trim()
                        ?: "the JVM would not start with it"
                    out.delete()
                    error(
                        "CDS archive NOT shipped: the JVM does not map it from a folder other than the one it was " +
                            "dumped against ($why). On JDK 21 a static archive is bound to its dump-time paths. " +
                            "See ${testLog.path} and the note at the top of cp.app-cds.gradle.kts.",
                    )
                }
                logger.lifecycle("CDS archive maps from a moved folder: ${out.length() / (1024 * 1024)} MB, shipped")
            } finally {
                if (moved.exists() && !appDir.exists()) moved.renameTo(appDir)
                borrowed.delete()
            }
        }
    }

    // Puts app.jsa where the launcher looks, $APPDIR/resources, by adding it to the resources the
    // installers copy. Not part of prepareAppResources itself: the archive needs the app image, and the
    // image needs prepareAppResources. The app image is left alone, so createDistributable stays up to
    // date; it starts without the archive.
    val installCdsArchive = tasks.register("installCdsArchive") {
        description = "Copies app.jsa into the app resources the installers package."
        group = "build"
        dependsOn(generateCdsArchive)
        val resourceDir = layout.buildDirectory.dir("compose/tmp/prepareAppResources").map { it.asFile }
        doLast {
            val archive = archiveFile.get().asFile
            val dir = resourceDir.get()
            val target = File(dir, "app.jsa")
            target.delete()
            if (archive.exists() && dir.isDirectory) archive.copyTo(target, overwrite = true)
        }
    }

    tasks.matching { it.name in setOf("packageMsi", "packageExe", "packageReleaseMsi", "packageReleaseExe") }
        .configureEach {
            dependsOn(installCdsArchive)
            // The installer copies the archive out of prepareAppResources without declaring it, so a new
            // archive alone would leave a finished installer up to date.
            inputs.files(archiveFile).withPropertyName("cdsArchive").optional()
        }
}
