import org.churchpresenter.buildlogic.resolvedJdk21Home
import java.io.File
import java.util.concurrent.TimeUnit

// :composeApp's class-data-sharing archive: the classes the app loads on the way to its first
// window, parsed and verified once at build time and mapped by the JVM at launch instead of being
// read out of ~190 jars. On a slow few-core machine that class loading is most of the wait.
//
// WINDOWS ONLY (the per-OS class list is a Windows capture, and the Windows installer is the one
// whose runtime ships no archive of its own). The archive is STATIC and built here, not created at
// run time, because the installer puts the app under Program Files, which the user cannot write.
//
// It is never required: the launcher names it with -XX:SharedArchiveFile and the JVM, started with
// the default -Xshare:auto, runs without it when the file is missing, unreadable or does not match
// the runtime. A failed dump here logs a warning and ships without one.

val isWindowsBuild = System.getProperty("os.name").lowercase().contains("win")

if (isWindowsBuild) {
    val classList = layout.projectDirectory.file("cds/app.classlist")
    val imageDir = layout.buildDirectory.dir("compose/binaries/main/app/ChurchPresenter")
    val archiveFile = layout.buildDirectory.file("cds/app.jsa")
    val jdkHome = resolvedJdk21Home()
    val installerRuntimeModules = layout.buildDirectory.file("compose/tmp/main/runtime/lib/modules").map { it.asFile }

    val generateCdsArchive = tasks.register("generateCdsArchive") {
        description = "Dumps the static CDS archive for the Windows app image (app.jsa)."
        group = "build"
        dependsOn("createDistributable")

        inputs.file(classList)
        inputs.files(imageDir.map { it.dir("app").asFileTree.matching { include("*.jar") } })
            .withPropertyName("appJars")
        inputs.files(imageDir.map { it.file("runtime/lib/modules") }).withPropertyName("runtimeModules")
        outputs.file(archiveFile)

        doLast {
            val image = imageDir.get().asFile
            val out = archiveFile.get().asFile
            out.parentFile.mkdirs()
            out.delete()
            val sourceJava = jdkHome?.let { File(it, "bin/java.exe") }
            if (sourceJava == null || !sourceJava.exists()) {
                logger.warn("CDS archive skipped: no JDK 21 java.exe to dump with")
                return@doLast
            }
            // The archive is only valid for the JVM that wrote it, and the packaged runtime has no
            // launcher of its own: borrow the JDK's java.exe for the dump, inside the image's
            // runtime so it loads that runtime's jvm.dll and modules, and take it away again.
            val borrowed = File(image, "runtime/bin/java.exe")
            // The JVM takes the archive only if the dump-time classpath is a PREFIX of the runtime
            // one, entry for entry. Compose writes a stub `skiko-awt-runtime-*` jar (a manifest and
            // a timestamp) under a hash of that timestamp, so its name differs between the app
            // image and the installer's input, and with it every entry after it. The archive
            // therefore covers the jars that sort before it and the rest load from their jars.
            val classpath = File(image, "app/ChurchPresenter.cfg").readLines()
                .filter { it.startsWith("app.classpath=") }
                .map { it.removePrefix("app.classpath=") }
                .takeWhile { !it.substringAfterLast('\\').startsWith("skiko-awt-runtime-") }
                .joinToString(File.pathSeparator) { it.replace("\$APPDIR", File(image, "app").path) }
            if (classpath.isEmpty()) {
                logger.warn("CDS archive skipped: no app.classpath in the app image's cfg")
                return@doLast
            }
            // The JVM also checks the mtime of the runtime's lib/modules, and the installer stores
            // times to two seconds, rounding the build's. Set it to a whole even second in the
            // image the dump runs in and in the runtime the installers copy, so both survive.
            listOf(File(image, "runtime/lib/modules"), installerRuntimeModules.get())
                .filter { it.exists() }
                .forEach { it.setLastModified(it.lastModified() / 2000 * 2000) }
            val log = File(out.parentFile, "dump.log")
            // The classpath is ~190 jars of long paths: past what CreateProcess takes as a command
            // line, so it goes in an argument file, which the java launcher reads.
            val argFile = File(out.parentFile, "dump.args")
            argFile.writeText("-cp\n\"${classpath.replace("\\", "\\\\")}\"\n")
            try {
                sourceJava.copyTo(borrowed, overwrite = true)
                val process = ProcessBuilder(
                    borrowed.path, "-Xshare:dump",
                    "-XX:SharedClassListFile=${classList.asFile.path}",
                    "-XX:SharedArchiveFile=${out.path}",
                    "@${argFile.path}",
                ).redirectErrorStream(true).redirectOutput(log).start()
                if (!process.waitFor(10, TimeUnit.MINUTES)) {
                    process.destroyForcibly()
                    logger.warn("CDS archive skipped: the dump ran past 10 minutes")
                    out.delete()
                } else if (process.exitValue() != 0 || !out.exists()) {
                    logger.warn("CDS archive skipped: the dump exited ${process.exitValue()} (see ${log.path})")
                    out.delete()
                } else {
                    logger.lifecycle("CDS archive written: ${out.length() / (1024 * 1024)} MB")
                }
            } catch (e: java.io.IOException) {
                logger.warn("CDS archive skipped: ${e.message}")
                out.delete()
            } finally {
                borrowed.delete()
            }
        }
    }

    // Puts app.jsa where the launcher looks, $APPDIR/resources, by adding it to the resources the
    // installers copy. Not part of prepareAppResources itself: the archive needs the app image, and
    // the image needs prepareAppResources. The app image is left alone, so createDistributable
    // stays up to date; it starts without the archive.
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
            // The installer copies the archive out of prepareAppResources without declaring it, so a
            // new archive alone would leave a finished installer up to date.
            inputs.files(archiveFile).withPropertyName("cdsArchive").optional()
        }
}
