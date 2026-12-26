package org.churchpresenter.diagnostics

import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The last breadcrumbs of this run, kept in [file]. A native crash takes the in-memory ones with it,
 * and is only reported by the next run, which [takePrevious] gives them to. Writes happen on a thread
 * of their own, so [add] costs its caller nothing and may be called from the event thread.
 */
internal class BreadcrumbTrail(private val file: File) {
    private val lines = ArrayDeque<String>()
    private val writer: ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "breadcrumb-trail").apply { isDaemon = true }
    }

    /** The run before's trail, oldest first, taken so that it is reported once. Blocking. */
    fun takePrevious(): String = try {
        if (file.isFile) file.readText().also { file.delete() } else ""
    } catch (_: IOException) {
        ""
    }

    /** Adds [message], already scrubbed, keeping the newest [KEPT]. */
    fun add(message: String) {
        val line = "${LocalDateTime.now().format(TIME)} ${message.take(MOST_CHARS)}"
        writer.execute {
            lines.addLast(line)
            while (lines.size > KEPT) lines.removeFirst()
            try {
                file.parentFile?.mkdirs()
                file.writeText(lines.joinToString("\n"))
            } catch (_: IOException) {
                // A trail that cannot be saved is only missing from a later report.
            }
        }
    }

    /** Waits for what was added to be on disk; for tests. */
    fun await() {
        writer.submit {}.get(AWAIT_SECONDS, TimeUnit.SECONDS)
    }

    companion object {
        const val KEPT = 40
        const val MOST_CHARS = 200
        private const val AWAIT_SECONDS = 5L
        private val TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
    }
}
