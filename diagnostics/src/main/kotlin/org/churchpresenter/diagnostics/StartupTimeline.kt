package org.churchpresenter.diagnostics

import java.io.File
import java.lang.management.ManagementFactory
import java.util.Locale

private const val BYTES_PER_MB = 1024L * 1024L
private const val BYTES_PER_GB = 1024.0 * 1024.0 * 1024.0
private const val SAMPLE_EVERY_MS = 5_000L
private const val SAMPLE_FRAMES = 10
private const val MAX_SAMPLES = 40
private const val STOP_AFTER_MS = 300_000L

/** A point in one launch: what had just finished, and when, in milliseconds since the JVM started. */
data class StartupMark(val name: String, val atMs: Long)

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
)

/**
 * Writes what one launch did, and when, as plain text a person can send: [report] is the whole
 * text, and [TimelineFile] rewrites it each time something is added so a launch that never draws
 * its window still says where it got to.
 */
internal fun report(
    machine: StartupMachine,
    marks: List<StartupMark>,
    samples: List<StartupSample>,
): String = buildString {
    appendLine("ChurchPresenter startup report")
    appendLine("version: ${machine.version}")
    appendLine("os: ${machine.os}")
    appendLine("java: ${machine.java}")
    val ram = machine.ramGb?.let { String.format(Locale.ROOT, "%.1f GB", it) } ?: "unknown"
    appendLine("cpus: ${machine.cpus}, ram: $ram, max heap: ${machine.maxHeapMb} MB")
    appendLine("process start to JVM start: ${machine.launcherMs?.let { "$it ms" } ?: "unknown"}")
    appendLine()
    appendLine("ms since JVM start | ms since previous | what had finished")
    var previous = 0L
    marks.forEach {
        appendLine("%8d | %8d | %s".format(Locale.ROOT, it.atMs, it.atMs - previous, it.name))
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
) {
    private val marks = mutableListOf<StartupMark>()
    private val samples = mutableListOf<StartupSample>()
    private var file: File? = null
    private var machine: StartupMachine? = null
    private var drawn = false

    /** Milliseconds since the JVM started. */
    fun elapsed(): Long = now() - jvmStartMs()

    /** The launch has reached [name]. */
    fun mark(name: String): Unit = synchronized(this) {
        marks += StartupMark(name, elapsed())
        write()
    }

    /** From now on the report goes to [target], describing [machineInfo]; marks made before are kept. */
    fun start(target: File, machineInfo: StartupMachine): Unit = synchronized(this) {
        file = target
        machine = machineInfo
        write()
    }

    /** The main window has drawn: the sampler stops and the report is final. */
    fun finish(name: String): Unit = synchronized(this) {
        drawn = true
        marks += StartupMark(name, elapsed())
        write()
    }

    /** What is written now, or null before [start]. */
    fun text(): String? = synchronized(this) { machine?.let { report(it, marks.toList(), samples.toList()) } }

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
                    Thread.sleep(SAMPLE_EVERY_MS)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                sample()
            }
        }, "startup-timeline").apply { isDaemon = true }.start()
    }

    private fun write() {
        val target = file ?: return
        val info = machine ?: return
        runCatching {
            target.absoluteFile.parentFile?.mkdirs()
            target.writeText(report(info, marks.toList(), samples.toList()))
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

    /** From here the report is written to [file], and a sampler runs until the window has drawn. */
    fun start(file: File, version: String) {
        recorder.start(file, machine(version))
        recorder.startSampling()
    }

    internal fun machine(version: String): StartupMachine {
        val jvmStart = ManagementFactory.getRuntimeMXBean().startTime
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
        )
    }

    private fun physicalMemoryBytes(): Long? = runCatching {
        val bean = ManagementFactory.getOperatingSystemMXBean()
        (bean as com.sun.management.OperatingSystemMXBean).totalMemorySize
    }.getOrNull()
}
