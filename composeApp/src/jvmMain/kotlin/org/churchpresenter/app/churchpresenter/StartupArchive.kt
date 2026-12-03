package org.churchpresenter.app.churchpresenter

import kotlinx.coroutines.CompletableDeferred
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.diagnostics.StartupTimeline
import org.churchpresenter.settings.utils.AppDataDir
import org.churchpresenter.updater.StorePackage
import java.io.File
import java.lang.management.ManagementFactory
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch

/*
 * The Windows class-data-sharing archive, built on the user's own PC.
 *
 * The launcher names `C:\ProgramData\ChurchPresenter\app-<version>.jsa` (`-XX:SharedArchiveFile`, a
 * literal path: the launcher's config expands no environment variable, and the JVM ignores a named
 * archive that is not there). Once the main window has drawn and the app has been up a minute, this
 * dumps that file from the INSTALLED jars with the runtime's own java.exe, so the next launch maps it.
 * The decisions are here and take their files and the process start as parameters; [StartupArchiveRunner]
 * is the wiring.
 */

/** Where the archive stands, as the startup report says it. */
internal enum class ArchiveState(val label: String) {
    ABSENT("absent"),
    BUILDING("building"),
    READY("ready"),
    FAILED("failed"),
}

/** The archive's state, and for a failed or absent one the reason. */
internal data class ArchiveInspection(val state: ArchiveState, val detail: String? = null) {
    /** The line the startup report carries. */
    val reportLine: String get() = detail?.let { "${state.label} ($it)" } ?: state.label
}

/** Why no dump was started. */
internal enum class DumpSkip(val folderDetail: String? = null) {
    NOT_ABSENT, NO_CLASS_LIST, NO_JAVA,
    FOLDER_NOT_WRITABLE(FOLDER_NOT_WRITABLE_DETAIL), FOLDER_NOT_TRUSTED(FOLDER_NOT_TRUSTED_DETAIL),
    LOCK_TAKEN, LAUNCH_FAILED
}

/** What the startup report says when the archive's folder is the reason, and that this is what [FAILED] says. */
internal const val FOLDER_NOT_TRUSTED_DETAIL = "archive folder not trusted"
internal const val FOLDER_NOT_WRITABLE_DETAIL = "archive folder not writable"

/** What [StartupArchive.start] did. */
internal sealed interface DumpOutcome {
    data object Started : DumpOutcome
    data class Skipped(val why: DumpSkip) : DumpOutcome
}

/** Everything one dump needs, for the script that runs it. */
internal data class DumpJob(
    val java: File,
    val classList: File,
    val argFile: File,
    val temp: File,
    val archive: File,
    val stamp: File,
    val stampSource: File,
    val lock: File,
    val failedMarker: File,
    val fingerprint: String,
)

private const val ARCHIVE_OPTION = "-XX:SharedArchiveFile="
private const val MS_PER_SECOND = 1000L
private val ARCHIVE_NAME = Regex("app-(.+)\\.jsa")

/** What an earlier build left in the shared `ChurchPresenter` folder, before the archive had a folder of its own. */
private val LEGACY_NAME = Regex("app-[0-9.]+\\.(jsa|stamp|lock|jsa\\.tmp)")
private val OWN_SUFFIXES = listOf(".jsa", ".stamp", ".lock", ".tmp")

/** A dump that has not finished in this long is taken for a dead one, whatever its pid says. */
internal const val DUMP_STALE_MS = 30L * 60L * 1000L

/** A lock with no pid yet (the app died between making it and starting the dump) is stale after this. */
internal const val LOCK_NO_PID_STALE_MS = 2L * 60L * 1000L

/** How long the app has to have been up before it starts a dump. */
internal const val DUMP_AFTER_UPTIME_MS = 60_000L

/** The archive the launch options name, if it is one of ours (`app-<version>.jsa`). */
internal fun namedArchive(options: List<String>): File? =
    options.lastOrNull { it.startsWith(ARCHIVE_OPTION) }
        ?.removePrefix(ARCHIVE_OPTION)?.substringBefore(File.pathSeparatorChar)
        ?.let(::File)?.takeIf { ARCHIVE_NAME.matches(it.name) }

/** The version in [archive]'s name. */
internal fun archiveVersion(archive: File): String? = ARCHIVE_NAME.matchEntire(archive.name)?.groupValues?.get(1)

/** How long to wait, from an uptime of [uptimeMs], before the dump may start. */
internal fun delayBeforeDumpMs(uptimeMs: Long, afterMs: Long = DUMP_AFTER_UPTIME_MS): Long =
    (afterMs - uptimeMs).coerceAtLeast(0)

/**
 * What the JVM checks of every jar an archive was dumped from (path, size, modification time in
 * seconds), and of the JVM itself, as one digest: an archive is good only for the same one.
 */
internal fun fingerprint(classpath: List<File>, vmVersion: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(vmVersion.toByteArray())
    classpath.forEach {
        val line = "\n${it.path}|${it.length()}|${it.lastModified() / MS_PER_SECOND}"
        digest.update(line.toByteArray())
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/** The text of the `java -cp` argument file: the JVM reads quoted entries, with `\` escaped. */
internal fun classpathArgFile(classpath: List<File>): String {
    val joined = classpath.joinToString(File.pathSeparator) { it.path }
    return "-cp\n\"${joined.replace("\\", "\\\\")}\"\n"
}

private fun String.batch(): String = replace("%", "%%")

private fun quoted(file: File) = "\"${file.path.batch()}\""

/** The line that runs the dump itself, at below-normal priority and waited for. */
internal fun dumpCommand(job: DumpJob): String =
    "start \"\" /B /WAIT /BELOWNORMAL ${quoted(job.java)} -Xshare:dump -XX:+UseG1GC " +
        "-XX:SharedClassListFile=${quoted(job.classList)} -XX:SharedArchiveFile=${quoted(job.temp)} " +
        "\"@${job.argFile.path.batch()}\""

/**
 * The batch file that runs one dump ([command], the dump itself) and finishes it, so that it completes
 * without the app: only on success the stamp and the rename, or on failure the marker that stops a
 * retry; the lock is released either way.
 */
internal fun dumpScript(job: DumpJob, command: String = dumpCommand(job)): String {
    fun q(file: File) = quoted(file)
    return listOf(
        "@echo off",
        "chcp 65001 >nul",
        command,
        "set RC=%ERRORLEVEL%",
        "if not \"%RC%\"==\"0\" goto failed",
        "if not exist ${q(job.temp)} set RC=no-file& goto failed",
        "copy /Y ${q(job.stampSource)} ${q(job.stamp)} >nul",
        "if errorlevel 1 set RC=stamp& goto failed",
        // The JVM writes its archive read-only; a move onto a read-only file is refused, so clear a stale one.
        "if exist ${q(job.archive)} del /F /Q ${q(job.archive)} >nul 2>&1",
        "move /Y ${q(job.temp)} ${q(job.archive)} >nul",
        "if errorlevel 1 set RC=rename& goto failed",
        "del ${q(job.lock)} >nul 2>&1",
        "exit /b 0",
        ":failed",
        "del /F /Q ${q(job.temp)} ${q(job.stamp)} >nul 2>&1",
        "(echo ${job.fingerprint}) > ${q(job.failedMarker)}",
        "(echo exit %RC%) >> ${q(job.failedMarker)}",
        "del ${q(job.lock)} >nul 2>&1",
        "exit /b 1",
    ).joinToString("\r\n", postfix = "\r\n")
}

/**
 * The decisions about the archive [archive] (`app-<version>.jsa`): whether it is good, whether a
 * dump may start, and the clean-up. [userDir] holds what belongs to this user (the script, its log,
 * the failed marker); the archive's own folder holds the archive, its stamp and the dump's lock and
 * temporary file. [isAlive] says whether a process id is a running process.
 */
internal class StartupArchive(
    private val archive: File,
    private val userDir: File,
    private val classpath: List<File>,
    private val vmVersion: String,
    private val java: File,
    private val classList: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val isAlive: (Long) -> Boolean = { pid -> ProcessHandle.of(pid).map { it.isAlive }.orElse(false) },
    private val command: (DumpJob) -> String = ::dumpCommand,
    trust: ArchiveTrust = WindowsArchiveTrust(),
) {
    private val version = archiveVersion(archive) ?: ""
    private val folder: File = archive.absoluteFile.parentFile
    private val place = ArchiveFolder(folder, trust)
    private val stamp = File(folder, "app-$version.stamp")
    private val lock = File(folder, "app-$version.lock")
    private val temp = File(folder, "app-$version.jsa.tmp")
    private val failedMarker = File(userDir, "startup-archive-$version.failed")
    private val stampSource = File(userDir, "startup-archive-$version.stamp")
    private val argFile = File(userDir, "startup-archive-$version.args")

    /** The script that runs a dump; the app starts it and does not wait for it. */
    val script = File(userDir, "startup-archive-$version.cmd")

    /** The process id of the dump the lock names, if one is recorded. */
    fun dumpPid(): Long? = readLines(lock).firstOrNull()?.substringBefore(' ')?.toLongOrNull()

    /** What a dump writes to, for a person reading the report. */
    val log = File(userDir, "startup-archive.log")

    private val current: String by lazy { fingerprint(classpath, vmVersion) }

    /** Where the archive stands now. */
    fun inspect(): ArchiveInspection {
        val stamped = stamp.isFile && readLines(stamp).firstOrNull() == current
        val untrusted = place.untrustedReason()
        return when {
            untrusted != null -> ArchiveInspection(ArchiveState.FAILED, FOLDER_NOT_TRUSTED_DETAIL)
            archive.isFile && stamped -> ArchiveInspection(ArchiveState.READY)
            lockHeld() -> ArchiveInspection(ArchiveState.BUILDING)
            else -> failure()?.let { ArchiveInspection(ArchiveState.FAILED, it) }
                ?: if (place.writable()) {
                    ArchiveInspection(ArchiveState.ABSENT)
                } else {
                    ArchiveInspection(ArchiveState.FAILED, FOLDER_NOT_WRITABLE_DETAIL)
                }
        }
    }

    /** The reason a dump of this very install already failed, from its marker; null if none did. */
    private fun failure(): String? {
        val marker = readLines(failedMarker)
        return if (marker.firstOrNull() == current) "dump ended with ${marker.getOrNull(1) ?: "an error"}" else null
    }

    /**
     * Starts a dump if the archive is [ArchiveState.ABSENT]; [launch] starts the script and returns its
     * process id, or null.
     */
    fun start(launch: (File) -> Long?): DumpOutcome {
        val skip = when {
            inspect().state != ArchiveState.ABSENT -> DumpSkip.NOT_ABSENT
            !classList.isFile -> DumpSkip.NO_CLASS_LIST
            !java.isFile -> DumpSkip.NO_JAVA
            !place.prepare() -> DumpSkip.FOLDER_NOT_WRITABLE
            place.untrustedReason() != null -> DumpSkip.FOLDER_NOT_TRUSTED
            !takeLock() -> DumpSkip.LOCK_TAKEN
            else -> null
        }
        if (skip != null) return DumpOutcome.Skipped(skip)
        val job = DumpJob(java, classList, argFile, temp, archive, stamp, stampSource, lock, failedMarker, current)
        val pid = runCatching {
            temp.delete()
            userDir.mkdirs()
            argFile.writeText(classpathArgFile(classpath))
            stampSource.writeText("$current\n")
            script.writeText(dumpScript(job, command(job)), Charsets.UTF_8)
            launch(script)
        }.getOrNull()
        if (pid == null) {
            lock.delete()
            return DumpOutcome.Skipped(DumpSkip.LAUNCH_FAILED)
        }
        runCatching { lock.writeText("$pid ${now()}\n") }
        return DumpOutcome.Started
    }

    /**
     * Removes what other versions left (archives, stamps, temporary files, locks, markers) and this
     * version's temporary file when no dump is running. Whatever cannot be deleted (an archive another
     * running copy has mapped) is left for the next launch.
     */
    fun cleanUp(): List<String> {
        val removed = mutableListOf<String>()
        fun remove(file: File) {
            file.setWritable(true)
            if (file.delete()) removed += file.name
        }
        folder.listFiles()?.filter { it.name.startsWith("app-") && it.name != "app-$version.jsa" && !isOurs(it.name) }
            ?.filter { file -> OWN_SUFFIXES.any { file.name.endsWith(it) } }
            ?.forEach(::remove)
        userDir.listFiles()
            ?.filter { it.name.startsWith("startup-archive-") && !it.name.startsWith("startup-archive-$version.") }
            ?.forEach(::remove)
        folder.parentFile?.listFiles()?.filter { LEGACY_NAME.matches(it.name) }?.forEach(::remove)
        if (!lockHeld()) {
            remove(temp)
            if (!archive.isFile) remove(stamp)
        }
        return removed
    }

    private fun isOurs(name: String) = name.startsWith("app-$version.")

    /** A dump is running: its lock names a live process, or is young enough that it may yet. */
    private fun lockHeld(): Boolean {
        if (!lock.isFile) return false
        val parts = readLines(lock).firstOrNull()?.split(' ')
        val pid = parts?.getOrNull(0)?.toLongOrNull()
        val at = parts?.getOrNull(1)?.toLongOrNull() ?: lock.lastModified()
        val age = now() - at
        val live = if (pid == null) age < LOCK_NO_PID_STALE_MS else age < DUMP_STALE_MS && isAlive(pid)
        if (!live) lock.delete()
        return live
    }

    private fun takeLock(): Boolean {
        if (runCatching { lock.createNewFile() }.getOrDefault(false)) return true
        return !lockHeld() && runCatching { lock.createNewFile() }.getOrDefault(false)
    }

    private fun readLines(file: File): List<String> =
        runCatching { file.readLines().map { it.trim() } }.getOrDefault(emptyList())
}

/** What the dump's run needs of the world, so that its order is testable without a process or a clock. */
internal interface DumpEnvironment {
    /** Returns once the main window has drawn its first frame. */
    fun awaitFirstFrame()

    /** Waits [ms]. */
    fun pause(ms: Long)

    /** How long the app has been up. */
    fun uptimeMs(): Long

    /** Starts [script] and returns its process id, or null. */
    fun launch(script: File): Long?

    /** Tells the startup report and the log where the archive stands. */
    fun report(inspection: ArchiveInspection)

    /** Runs [then] when process [pid] ends, if this app is still running. */
    fun onProcessEnd(pid: Long, then: () -> Unit)
}

/**
 * The run: clean up, say where the archive stands, wait for the first frame and the minute, start the
 * dump if there is none, and say so again when it ends. The dump itself does not depend on this
 * function returning, or on the app staying open: it is a script of its own.
 */
internal fun runDump(archive: StartupArchive, env: DumpEnvironment) {
    val removed = archive.cleanUp()
    if (removed.isNotEmpty()) {
        Log.info("StartupArchive", "removed ${removed.size} leftover files: ${removed.joinToString()}")
    }
    env.report(archive.inspect())
    env.awaitFirstFrame()
    env.pause(delayBeforeDumpMs(env.uptimeMs()))
    when (val outcome = archive.start(env::launch)) {
        DumpOutcome.Started -> {
            env.report(archive.inspect())
            archive.dumpPid()?.let { pid -> env.onProcessEnd(pid) { env.report(archive.inspect()) } }
        }
        is DumpOutcome.Skipped -> {
            Log.info("StartupArchive", "no dump started: ${outcome.why}")
            outcome.why.folderDetail?.let { env.report(ArchiveInspection(ArchiveState.FAILED, it)) }
        }
    }
}

/**
 * The wiring: reads the launch, tells the startup report where the archive stands, and runs [runDump]
 * on a thread of its own. Does nothing off Windows, in a Store package (a packaged app's write to
 * ProgramData is not verified), or when the launcher did not name an archive (a run from the IDE or
 * Gradle).
 */
internal object StartupArchiveRunner : DumpEnvironment {
    private const val REPORT_LABEL = "startup archive"
    private val firstFrame = CountDownLatch(1)
    private val firstFrameSignal = CompletableDeferred<Unit>()

    /** The main window drew its first frame. */
    fun firstFrameDrawn() {
        firstFrame.countDown()
        firstFrameSignal.complete(Unit)
    }

    /** Returns once the first frame is drawn, without holding a thread; cancellable. Not Windows-only. */
    suspend fun awaitFirstFrameDrawn() = firstFrameSignal.await()

    /** Whether to run for this launch; says so in the report when a Store package is why not. */
    internal fun shouldRun(
        options: List<String>,
        osName: String,
        storeInstalled: Boolean,
        say: (String) -> Unit = { StartupTimeline.fact(REPORT_LABEL, it) },
    ): Boolean {
        if (!osName.startsWith("Windows") || namedArchive(options) == null) return false
        if (storeInstalled) say("${ArchiveState.ABSENT.label} (Microsoft Store package: not built)")
        return !storeInstalled
    }

    /** Evaluates the archive now and arranges the dump; returns at once. */
    fun begin() {
        val options = ManagementFactory.getRuntimeMXBean().inputArguments
        val named = namedArchive(options)
        if (named == null || !shouldRun(options, System.getProperty("os.name", ""), StorePackage.isInstalled)) return
        Thread({
            runDump(
                StartupArchive(
                    archive = named,
                    userDir = AppDataDir.resolve(),
                    classpath = System.getProperty("java.class.path").orEmpty().split(File.pathSeparatorChar)
                        .filter { it.isNotBlank() }.map(::File),
                    vmVersion = System.getProperty("java.vm.version").orEmpty(),
                    java = File(System.getProperty("java.home"), "bin/java.exe"),
                    classList = File(
                        System.getProperty("compose.application.resources.dir").orEmpty(),
                        "app.classlist",
                    ),
                    trust = WindowsArchiveTrust(),
                ),
                this,
            )
        }, "startup-archive").apply { isDaemon = true }.start()
    }

    override fun awaitFirstFrame() = firstFrame.await()

    override fun pause(ms: Long) = Thread.sleep(ms)

    override fun uptimeMs(): Long = ManagementFactory.getRuntimeMXBean().uptime

    override fun report(inspection: ArchiveInspection) {
        StartupTimeline.fact(REPORT_LABEL, inspection.reportLine)
        Log.info("StartupArchive", "archive ${inspection.reportLine}")
    }

    override fun onProcessEnd(pid: Long, then: () -> Unit) {
        ProcessHandle.of(pid).ifPresent { it.onExit().thenRun(then) }
    }

    /** The one step that starts a process: the script, hidden, writing its output to the dump's log. */
    override fun launch(script: File): Long? {
        val process = ProcessBuilder("cmd.exe", "/d", "/c", script.path)
            .redirectErrorStream(true)
            .redirectOutput(File(script.parentFile, "startup-archive.log"))
            .start()
        process.outputStream.close()
        return process.pid()
    }
}
