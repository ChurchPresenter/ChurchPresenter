package org.churchpresenter.diagnostics

import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * How long this computer keeps its logs: the one value every logger prunes by. The app sets it from
 * its settings before anything is logged or pruned.
 */
object LogRetention {

    const val DEFAULT_DAYS = 30L

    /** Days a log is kept; 0 or less keeps every one. */
    @Volatile var days = DEFAULT_DAYS

    private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000
    private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")

    /** A log last written before this time has expired; null when nothing expires. */
    fun cutoff(now: Long = System.currentTimeMillis()): Long? =
        days.takeIf { it > 0 }?.let { now - it * MILLIS_PER_DAY }

    /**
     * For a log that each run starts afresh, called before that happens. When logs are kept longer
     * than [DEFAULT_DAYS] the last run's file is moved aside under the time it was last written, and
     * true is returned; otherwise it is left to the caller. Either way, expired copies are deleted.
     */
    fun archive(log: File): Boolean {
        val prefix = "${log.nameWithoutExtension}-"
        cutoff()?.let { cutoff ->
            log.parentFile?.listFiles()
                ?.filter { it.isFile && it.name.startsWith(prefix) && it.extension == log.extension }
                ?.filter { it.lastModified() < cutoff }
                ?.forEach { it.delete() }
        }
        val keepsLonger = days <= 0 || days > DEFAULT_DAYS
        if (!keepsLonger || !log.isFile) return false
        val written = Instant.ofEpochMilli(log.lastModified()).atZone(ZoneId.systemDefault()).format(STAMP)
        return log.renameTo(File(log.parentFile, "$prefix$written.${log.extension}"))
    }
}
