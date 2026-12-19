package org.churchpresenter.diagnostics

import java.io.File
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.management.ObjectName

private const val BYTES_PER_MB = 1024L * 1024L
private const val BYTES_PER_GB = 1024.0 * 1024.0 * 1024.0
private const val SAMPLE_EVERY_MS = 5_000L
private const val SAMPLE_FRAMES = 10
private const val MAX_SAMPLES = 40
private const val STOP_AFTER_MS = 300_000L
private const val NANOS_PER_MS = 1_000_000L
private const val LAUNCHES_KEPT = 3
private const val SHARED_ARCHIVE_OPTION = "-XX:SharedArchiveFile="
private const val NOT_MAPPED_WARNING =
    "The class sharing archive named at launch is not in use, so startup loads every class itself"
private const val LAUNCH_STARTED = "launch started: "
private const val REPORT_TITLE = "ChurchPresenter startup report"

/** The line between one launch and the one before it in the report file. */
internal const val LAUNCH_SEPARATOR = "==== earlier launch ===="

/**
 * A point in one launch: what had just finished, and when, in milliseconds since the JVM started.
 * [cpuMs] is the process's CPU time so far and [classes] the classes loaded so far; a step whose CPU
 * time is far below its wall time was waiting (for a disk, a virus scan, another thread).
 */
data class StartupMark(val name: String, val atMs: Long, val cpuMs: Long? = null, val classes: Int? = null)

/** Where one thread was at [atMs], from the innermost frame out. */
data class StartupSample(val thread: String, val atMs: Long, val frames: List<String>)

private fun frame(element: StackTraceElement) =
    "${element.className}.${element.methodName}(${element.fileName}:${element.lineNumber})"

/** What the machine is, for the top of the report. */
data class StartupMachine(
    val version: String,
    val os: String,
    val java: String,
    val cpus: Int,
    val ramGb: Double?,
    val maxHeapMb: Long,
    /** Time from the OS starting the process to the JVM starting: the launcher, a virus scan, a cold disk. */
    val launcherMs: Long?,
    /** The JVM's launch options, with the user's home folder shown as `~`. */
    val jvmOptions: String = "",
    val archive: ArchiveStatus? = null,
)

/**
 * The class-data-sharing archive the launcher named, if any, and whether the JVM is using sharing.
 * [sizeBytes] is null when the file is not there; [sharingActive] is null when the JVM cannot say.
 */
data class ArchiveStatus(val path: String?, val sizeBytes: Long?, val sharingActive: Boolean?) {
    /** An archive was named and the JVM is not using it: missing, or refused when it was mapped. */
    val notMapped: Boolean get() = path != null && (sizeBytes == null || sharingActive == false)

    internal fun lines(): List<String> {
        val file = when {
            path == null -> "none named"
            sizeBytes == null -> "$path (named, file not found)"
            else -> "$path (present, ${String.format(Locale.ROOT, "%.1f", sizeBytes / BYTES_PER_MB.toDouble())} MB)"
        }
        val sharing = when (sharingActive) {
            true -> "yes"
            false -> "no"
            null -> "unknown"
        }
        return listOf("class sharing archive: $file", "class sharing active: $sharing")
    }
}

/** [text] with the user's [home] folder (either slash) shown as `~`. */
internal fun redactHome(text: String, home: String): String {
    if (home.isBlank()) return text
    var out = text
    listOf(home, home.replace('\\', '/')).distinct().forEach { out = out.replace(it, "~", ignoreCase = true) }
    return out
}

/** What the launch options say about the archive, and how it stands: [exists] gives a file's size. */
internal fun archiveStatus(
    options: List<String>,
    home: String,
    sharingActive: Boolean?,
    exists: (String) -> Long?,
): ArchiveStatus {
    val named = options.lastOrNull { it.startsWith(SHARED_ARCHIVE_OPTION) }
        ?.removePrefix(SHARED_ARCHIVE_OPTION)
        ?.substringBefore(File.pathSeparatorChar)
    return ArchiveStatus(named?.let { redactHome(it, home) }, named?.let(exists), sharingActive)
}

/**
 * Whether the JVM mapped a class-sharing archive, from the text of its `VM.info` report: true after a
 * mapped archive, false when it was named but missing, refused or never given. Null when the text says
 * neither. (`UseSharedSpaces` is not a VM option on JDK 21, so the flag cannot be read.)
 */
internal fun classSharingIn(vmInfo: String): Boolean? = when {
    vmInfo.contains("CDS archive(s) not mapped") || vmInfo.contains("CDS: off") -> false
    vmInfo.contains("CDS archive(s) mapped at") || vmInfo.contains("CDS: on") -> true
    else -> null
}

/**
 * What the JVM says about class sharing, through its diagnostic command. Takes 100 to 250 ms, most of it
 * the management interface starting, so it is read off the launch's own thread.
 */
internal fun classSharingActive(): Boolean? = runCatching {
    val name = ObjectName("com.sun.management:type=DiagnosticCommand")
    val text = ManagementFactory.getPlatformMBeanServer()
        .invoke(name, "vmInfo", arrayOf<Any?>(null), arrayOf(Array<String>::class.java.name))
    classSharingIn(text.toString())
}.getOrNull()

private fun processCpuMs(): Long? = runCatching {
    (ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean)
        .processCpuTime.takeIf { it >= 0 }?.div(NANOS_PER_MS)
}.getOrNull()

private fun loadedClasses(): Int? = runCatching {
    ManagementFactory.getClassLoadingMXBean().totalLoadedClassCount.toInt()
}.getOrNull()

/**
 * Writes what one launch did, and when, as plain text a person can send: [report] is the whole
 * text, and [TimelineFile] rewrites it each time something is added so a launch that never draws
 * its window still says where it got to.
 */
internal fun report(
    machine: StartupMachine,
    marks: List<StartupMark>,
    samples: List<StartupSample>,
    facts: Map<String, String> = emptyMap(),
    startedAt: String? = null,
): String = buildString {
    appendLine(REPORT_TITLE)
    startedAt?.let { appendLine("$LAUNCH_STARTED$it") }
    appendLine("version: ${machine.version}")
    appendLine("os: ${machine.os}")
    appendLine("java: ${machine.java}")
    val ram = machine.ramGb?.let { String.format(Locale.ROOT, "%.1f GB", it) } ?: "unknown"
    appendLine("cpus: ${machine.cpus}, ram: $ram, max heap: ${machine.maxHeapMb} MB")
    appendLine("process start to JVM start: ${machine.launcherMs?.let { "$it ms" } ?: "unknown"}")
    facts.forEach { (label, value) -> appendLine("$label: $value") }
    machine.archive?.lines()?.forEach { appendLine(it) }
    if (machine.jvmOptions.isNotBlank()) appendLine("jvm options: ${machine.jvmOptions}")
    appendLine()
    appendLine("ms since JVM start | ms since previous | cpu ms since previous | classes loaded | what had finished")
    var previous = 0L
    var previousCpu = 0L
    marks.forEach {
        val cpu = it.cpuMs?.let { total -> (total - previousCpu).also { previousCpu = total }.toString() } ?: "-"
        appendLine(
            "%8d | %8d | %8s | %8s | %s".format(
                Locale.ROOT,
                it.atMs,
                it.atMs - previous,
                cpu,
                it.classes?.toString() ?: "-",
                it.name,
            ),
        )
        previous = it.atMs
    }
    if (samples.isNotEmpty()) {
        appendLine()
        appendLine("Where the app was while it was still starting (innermost frame first):")
        samples.forEach { sample ->
            appendLine("at ${sample.atMs} ms, ${sample.thread}:")
            sample.frames.forEach { appendLine("    $it") }
        }
    }
}

/** The launches in [target] before this one, newest first: none when it is missing, unreadable or an older format. */
private fun readEarlierLaunches(target: File): List<String> = runCatching {
    if (!target.isFile) return@runCatching emptyList()
    target.readText().split("\n$LAUNCH_SEPARATOR\n")
        .filter { it.startsWith(REPORT_TITLE) && it.lines().getOrNull(1)?.startsWith(LAUNCH_STARTED) == true }
        .take(LAUNCHES_KEPT - 1)
}.getOrDefault(emptyList())

/**
 * Times a launch against its phases. [mark] says a phase has finished; with a [file] set by [start],
 * each mark rewrites the report there, and until the main window has drawn a sampler notes where the
 * `main` and event threads are every few seconds, so a long wait between two marks still says what
 * it was spent on.
 *
 * Always on: a few dozen lines on one launch, and what a report about slow startup needs.
 */
class StartupTimelineRecorder(
    private val jvmStartMs: () -> Long = { ManagementFactory.getRuntimeMXBean().startTime },
    private val now: () -> Long = System::currentTimeMillis,
    private val threads: () -> Map<Thread, Array<StackTraceElement>> = Thread::getAllStackTraces,
    private val cpuMs: () -> Long? = ::processCpuMs,
    private val classCount: () -> Int? = ::loadedClasses,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val sampleEveryMs: Long = SAMPLE_EVERY_MS,
) {
    private val marks = mutableListOf<StartupMark>()
    private val samples = mutableListOf<StartupSample>()
    private val facts = linkedMapOf<String, String>()
    private var earlierLaunches: List<String> = emptyList()
    private var file: File? = null
    private var machine: StartupMachine? = null
    private var drawn = false

    /** Milliseconds since the JVM started. */
    fun elapsed(): Long = now() - jvmStartMs()

    /** The launch has reached [name]. */
    fun mark(name: String): Unit = synchronized(this) {
        marks += StartupMark(name, elapsed(), cpuMs(), classCount())
        write()
    }

    /** One more thing to say about this launch in the report's header, such as the renderer. */
    fun fact(label: String, value: String): Unit = synchronized(this) {
        facts[label] = value
        write()
    }

    /**
     * From now on the report goes to [target], describing [machineInfo]; marks made before are kept.
     * What [target] already holds is read once: the two launches before this one stay below it.
     */
    fun start(target: File, machineInfo: StartupMachine): Unit = synchronized(this) {
        file = target
        machine = machineInfo
        earlierLaunches = readEarlierLaunches(target)
        write()
    }

    /** What the JVM said about class sharing ([classSharingActive]); returns the archive's standing now. */
    fun sharingKnown(active: Boolean?): ArchiveStatus? = synchronized(this) {
        machine = machine?.let { it.copy(archive = it.archive?.copy(sharingActive = active)) }
        write()
        machine?.archive
    }

    /** The main window has drawn: the sampler stops and the report is final. */
    fun finish(name: String): Unit = synchronized(this) {
        drawn = true
        marks += StartupMark(name, elapsed(), cpuMs(), classCount())
        write()
    }

    /** What this launch has written so far, or null before [start]. */
    fun text(): String? = synchronized(this) {
        machine?.let {
            val startedAt = Instant.ofEpochMilli(jvmStartMs()).atZone(zone)
            val started = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(startedAt)
            report(it, marks.toList(), samples.toList(), facts.toMap(), started)
        }
    }

    /** Notes where the `main` and event threads are, once. */
    internal fun sample(): Unit = synchronized(this) {
        if (drawn) return
        val at = elapsed()
        threads().forEach { (thread, stack) ->
            val watched = thread.name == "main" || thread.name.startsWith("AWT-EventQueue")
            // An event thread waiting for its next event is not what is slow.
            if (watched && samples.size < MAX_SAMPLES && !isIdle(stack.toList())) {
                samples += StartupSample(thread.name, at, stack.take(SAMPLE_FRAMES).map { frame(it) })
            }
        }
        write()
    }

    /** Samples every [SAMPLE_EVERY_MS] until the window has drawn, or [STOP_AFTER_MS] has passed. */
    fun startSampling() {
        Thread({
            while (!synchronized(this) { drawn } && elapsed() < STOP_AFTER_MS) {
                try {
                    Thread.sleep(sampleEveryMs)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                sample()
            }
        }, "startup-timeline").apply { isDaemon = true }.start()
    }

    private fun write() {
        val target = file ?: return
        val now = text() ?: return
        runCatching {
            target.absoluteFile.parentFile?.mkdirs()
            // Written beside the report and moved over it, so a reader never sees it half-written.
            val partial = File(target.absoluteFile.parentFile, "${target.name}.partial")
            partial.writeText((listOf(now) + earlierLaunches).joinToString("\n$LAUNCH_SEPARATOR\n"))
            Files.move(
                partial.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }
    }
}

/**
 * The launch's own timeline: `~/.churchpresenter/startup-report.txt`, a text file a person can send
 * when startup is slow. See [StartupTimelineRecorder].
 */
object StartupTimeline {

    private val recorder = StartupTimelineRecorder()

    /** The launch has reached [name]; the report, once started, is rewritten. */
    fun mark(name: String) {
        recorder.mark(name)
        Log.info("Startup", "$name at ${recorder.elapsed()} ms")
    }

    /** The main window drew its first frame: the report is complete. */
    fun finish() {
        recorder.finish("main window drew its first frame")
        Log.info("Startup", "main window drew its first frame at ${recorder.elapsed()} ms")
    }

    /** One more thing to say about this launch in the report's header, such as the renderer or the graphics card. */
    fun fact(label: String, value: String) = recorder.fact(label, value)

    /** From here the report is written to [file], and a sampler runs until the window has drawn. */
    fun start(file: File, version: String) {
        val info = machine(version)
        recorder.start(file, info)
        recorder.startSampling()
        Thread({
            warnIfNotMapped(recorder.sharingKnown(classSharingActive()))
        }, "startup-class-sharing").apply { isDaemon = true }.start()
    }

    /**
     * A named archive the JVM is not using is the operator's environment, not a defect: it is said as a
     * warning (a breadcrumb), and no more.
     */
    internal fun warnIfNotMapped(
        status: ArchiveStatus?,
        warn: (String) -> Unit = { Log.warn("Startup", it) },
    ) {
        if (status?.notMapped == true) warn(NOT_MAPPED_WARNING)
    }

    internal fun machine(version: String): StartupMachine {
        val jvmStart = ManagementFactory.getRuntimeMXBean().startTime
        val options = ManagementFactory.getRuntimeMXBean().inputArguments
        val home = System.getProperty("user.home").orEmpty()
        val processStart = runCatching {
            ProcessHandle.current().info().startInstant().orElse(null)?.toEpochMilli()
        }.getOrNull()
        return StartupMachine(
            version = version,
            os = listOf("os.name", "os.version", "os.arch").joinToString(" ") { System.getProperty(it).orEmpty() },
            java = "${System.getProperty("java.vendor")} ${System.getProperty("java.version")}",
            cpus = Runtime.getRuntime().availableProcessors(),
            ramGb = physicalMemoryBytes()?.div(BYTES_PER_GB),
            maxHeapMb = Runtime.getRuntime().maxMemory() / BYTES_PER_MB,
            launcherMs = processStart?.let { (jvmStart - it).coerceAtLeast(0) },
            jvmOptions = redactHome(options.joinToString(" "), home),
            archive = archiveStatus(options, home, null) { path ->
                File(path).takeIf { it.isFile }?.length()
            },
        )
    }

    private fun physicalMemoryBytes(): Long? = runCatching {
        val bean = ManagementFactory.getOperatingSystemMXBean()
        (bean as com.sun.management.OperatingSystemMXBean).totalMemorySize
    }.getOrNull()
}
